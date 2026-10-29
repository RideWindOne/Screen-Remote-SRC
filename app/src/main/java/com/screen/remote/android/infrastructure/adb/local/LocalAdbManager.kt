package com.screen.remote.android.infrastructure.adb.local

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.provider.Settings
import com.screen.remote.android.core.common.LogTags
import com.screen.remote.android.core.common.manager.LogManager
import com.screen.remote.android.core.common.util.NetworkUtils
import com.screen.remote.android.core.data.repository.SessionRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

class LocalAdbManager private constructor(
    private val context: Context,
) {
    companion object {
        const val ADB_WIFI_ENABLED_SETTING = "adb_wifi_enabled"
        const val ADB_ALLOWED_CONNECTION_TIME_SETTING = "adb_allowed_connection_time"
        const val LOCAL_HOST = "127.0.0.1"
        const val DEFAULT_LOCAL_PORT = 5555

        @SuppressLint("StaticFieldLeak")
        @Volatile
        private var instance: LocalAdbManager? = null

        fun getInstance(context: Context): LocalAdbManager =
            instance ?: synchronized(this) {
                instance ?: LocalAdbManager(context.applicationContext).also { instance = it }
            }
    }

    private val managerScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val connectivityManager by lazy {
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    }

    private val operations by lazy { LocalAdbOperations(this, context) }
    private val autoConfigurator by lazy { LocalAdbAutoConfigurator(this, context, managerScope) }

    /**
     * 检查是否已拥有 WRITE_SECURE_SETTINGS 权限
     */
    fun hasWriteSecureSettingsPermission(): Boolean =
        context.checkCallingOrSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) ==
            PackageManager.PERMISSION_GRANTED

    /**
     * 检查当前系统是否拥有 Root (su) 权限
     */
    fun isRootAvailable(): Boolean =
        runCatching {
            val process = ProcessBuilder("su", "-c", "id").start()
            val reader = process.inputStream.bufferedReader()
            val output = reader.readLine().orEmpty()
            val exitCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (process.waitFor(2, java.util.concurrent.TimeUnit.SECONDS)) {
                    process.exitValue()
                } else {
                    process.destroyForcibly()
                    -1
                }
            } else {
                process.waitFor()
            }
            exitCode == 0 && output.contains("uid=0")
        }.getOrDefault(false)

    /**
     * 执行 Root Shell 指令
     */
    fun executeRootCommand(command: String): Result<String> =
        runCatching {
            val process =
                ProcessBuilder("su", "-c", command)
                    .redirectErrorStream(true)
                    .start()
            val output = process.inputStream.bufferedReader().use { it.readText() }
            val exitCode = process.waitFor()
            if (exitCode != 0) {
                throw IllegalStateException("Root command failed with exit code $exitCode: $output")
            }
            output
        }

    /**
     * 检查当前设备是否连接到有效的 WiFi 网络
     */
    fun isWifiConnected(): Boolean {
        val cm = connectivityManager ?: return false
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    /**
     * 获取当前连接的 WiFi 内网 IP
     */
    fun getLocalIpAddress(): String? = NetworkUtils.getLocalIpAddress(context)

    /**
     * 获取当前连接的 WiFi 名称 (SSID)
     */
    fun getConnectedWifiSsid(): String = NetworkUtils.getWifiSsid(context)

    /**
     * 开启本地无线调试 (TCP 5555 或指定端口)
     */
    suspend fun enableWirelessDebugging(
        targetFixedPort: Int = DEFAULT_LOCAL_PORT,
        useRoot: Boolean = false,
    ): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                LogManager.i(LogTags.SETTINGS_VM, "Enabling wireless debugging on port $targetFixedPort (useRoot=$useRoot)")
                var configured = false

                if (useRoot && isRootAvailable()) {
                    val rootCmd = "setprop service.adb.tcp.port $targetFixedPort && stop adbd && start adbd && settings put global adb_wifi_enabled 1 && settings put global adb_allowed_connection_time 0"
                    val rootRes = executeRootCommand(rootCmd)
                    if (rootRes.isSuccess) {
                        LogManager.i(LogTags.SETTINGS_VM, "adbd started via root on port $targetFixedPort")
                        configured = true
                    }
                }

                if (!configured && hasWriteSecureSettingsPermission()) {
                    ensureAdbWifiAndAuthTimeout().getOrThrow()
                    delay(1000L)
                    val active = detectActiveAdbPort(targetFixedPort = targetFixedPort)
                    if (active != null && active != targetFixedPort) {
                        fixAdbPort(activePort = active, targetFixedPort = targetFixedPort)
                    }
                    configured = LocalAdbPortDetector.isPortOpen(LOCAL_HOST, targetFixedPort, timeoutMs = 500)
                }

                delay(600L)
                val ready = LocalAdbPortDetector.isPortOpen(LOCAL_HOST, targetFixedPort, timeoutMs = 800)
                if (!ready && !configured) {
                    throw IllegalStateException("未能在端口 $targetFixedPort 开启无线调试，请确认 Root 权限或系统设置权限")
                }
            }
        }

    /**
     * 关闭无线调试
     */
    suspend fun disableWirelessDebugging(): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (isRootAvailable()) {
                    executeRootCommand("setprop service.adb.tcp.port -1 && stop adbd && settings put global adb_wifi_enabled 0")
                }
                if (hasWriteSecureSettingsPermission()) {
                    setAdbWifiEnabled(false)
                }
            }
        }

    /**
     * 读取全局 USB 调试开关状态
     */
    fun isAdbUsbEnabled(): Boolean =
        runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.ADB_ENABLED, 0) == 1
        }.getOrDefault(false)

    /**
     * 写入全局 USB 调试开关状态（需 WRITE_SECURE_SETTINGS 权限或 Root）
     */
    fun setAdbUsbEnabled(enabled: Boolean): Result<Unit> =
        runCatching {
            if (!hasWriteSecureSettingsPermission() && !isRootAvailable()) {
                throw SecurityException("未获得系统设置权限")
            }
            val value = if (enabled) 1 else 0
            if (isRootAvailable()) {
                executeRootCommand("settings put global ${Settings.Global.ADB_ENABLED} $value")
            }
            if (hasWriteSecureSettingsPermission()) {
                val success = Settings.Global.putInt(context.contentResolver, Settings.Global.ADB_ENABLED, value)
                if (!success) {
                    throw IllegalStateException("设置 ${Settings.Global.ADB_ENABLED} 失败")
                }
            }
            LogManager.i(LogTags.SETTINGS_VM, "Local ADB usb enabled set to $value")
        }

    /**
     * 读取全局无线调试开关状态
     */
    fun isAdbWifiEnabled(): Boolean =
        runCatching {
            Settings.Global.getInt(context.contentResolver, ADB_WIFI_ENABLED_SETTING, 0) == 1
        }.getOrDefault(false)

    /**
     * 写入全局无线调试开关状态（需 WRITE_SECURE_SETTINGS 权限）
     * 严禁隐式自动开启 USB 调试 (ADB_ENABLED)，保持两者完全独立受控
     */
    fun setAdbWifiEnabled(enabled: Boolean): Result<Unit> =
        runCatching {
            if (!hasWriteSecureSettingsPermission()) {
                throw SecurityException("未获得系统设置权限")
            }
            val value = if (enabled) 1 else 0
            val success = Settings.Global.putInt(context.contentResolver, ADB_WIFI_ENABLED_SETTING, value)
            if (!success) {
                throw IllegalStateException("设置 $ADB_WIFI_ENABLED_SETTING 失败")
            }
            LogManager.i(LogTags.SETTINGS_VM, "Local ADB wifi enabled set to $value")
        }

    /**
     * 读取全局 ADB 授权超时状态（是否已停用超时）
     */
    fun isAdbAuthTimeoutDisabled(): Boolean =
        runCatching {
            Settings.Global.getLong(context.contentResolver, ADB_ALLOWED_CONNECTION_TIME_SETTING, 604800000L) == 0L
        }.getOrDefault(false)

    /**
     * 写入全局 ADB 授权超时设置（需 WRITE_SECURE_SETTINGS 权限）
     */
    fun setAdbAuthTimeoutDisabled(disabled: Boolean): Result<Unit> =
        runCatching {
            if (!hasWriteSecureSettingsPermission()) {
                throw SecurityException("未获得系统设置权限")
            }
            val value = if (disabled) 0L else 604800000L
            val success = Settings.Global.putLong(context.contentResolver, ADB_ALLOWED_CONNECTION_TIME_SETTING, value)
            if (!success) {
                throw IllegalStateException("设置 $ADB_ALLOWED_CONNECTION_TIME_SETTING 失败")
            }
            LogManager.i(LogTags.SETTINGS_VM, "Local ADB auth timeout set to $value (disabled=$disabled)")
        }

    /**
     * 严格强制维持 adb_wifi_enabled = 1 与 adb_allowed_connection_time = 0L 的双重 AND 契约
     */
    fun ensureAdbWifiAndAuthTimeout(): Result<Unit> =
        runCatching {
            if (!hasWriteSecureSettingsPermission() && !isRootAvailable()) {
                throw SecurityException("未获得系统设置权限")
            }
            if (isRootAvailable()) {
                executeRootCommand("settings put global adb_wifi_enabled 1 && settings put global adb_allowed_connection_time 0").getOrThrow()
            } else {
                setAdbWifiEnabled(true).getOrThrow()
                setAdbAuthTimeoutDisabled(true).getOrThrow()
            }
            val wifiOk = isAdbWifiEnabled()
            val timeoutOk = isAdbAuthTimeoutDisabled()
            if (!wifiOk || !timeoutOk) {
                throw IllegalStateException("未能成功确保无线调试与授权超时设置 (wifi: $wifiOk, timeout: $timeoutOk)")
            }
        }

    /**
     * 检查是否已被加入电池优化白名单
     */
    fun isIgnoringBatteryOptimizations(): Boolean =
        LocalAdbSettingsNavigator.isIgnoringBatteryOptimizations(context)

    /**
     * 申请加入忽略电池优化白名单
     */
    fun requestIgnoreBatteryOptimizations() {
        LocalAdbSettingsNavigator.requestIgnoreBatteryOptimizations(context)
    }

    /**
     * 撤销电池优化白名单（退出忽略优化状态，还原优化限制）
     */
    suspend fun revokeBatteryOptimization(targetPort: Int? = null): Result<Boolean> =
        operations.revokeBatteryOptimization(targetPort)

    /**
     * 打开系统电池优化设置页面（用于查看或关闭白名单，优先尝试厂商后台高耗电设置页面）
     */
    fun openBatteryOptimizationSettings(context: Context = this.context) {
        LocalAdbSettingsNavigator.openBatteryOptimizationSettings(context)
    }

    /**
     * 跳转至系统无线调试设置页面
     */
    fun openWirelessDebuggingSettings(context: Context = this.context) {
        LocalAdbSettingsNavigator.openWirelessDebuggingSettings(context)
    }

    /**
     * 检查系统开发者选项是否已启用
     */
    fun isDevelopmentSettingsEnabled(): Boolean =
        runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1
        }.getOrDefault(false)

    /**
     * 写入开发者选项启用状态（需 WRITE_SECURE_SETTINGS 权限或 Root）
     */
    fun setDevelopmentSettingsEnabled(enabled: Boolean): Result<Unit> =
        runCatching {
            if (!hasWriteSecureSettingsPermission() && !isRootAvailable()) {
                throw SecurityException("未获得系统设置权限")
            }
            val value = if (enabled) 1 else 0
            if (isRootAvailable()) {
                executeRootCommand("settings put global ${Settings.Global.DEVELOPMENT_SETTINGS_ENABLED} $value")
            }
            if (hasWriteSecureSettingsPermission()) {
                val success = Settings.Global.putInt(context.contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, value)
                if (!success) {
                    throw IllegalStateException("设置 ${Settings.Global.DEVELOPMENT_SETTINGS_ENABLED} 失败")
                }
            }
            LogManager.i(LogTags.SETTINGS_VM, "Development settings enabled set to $value")
        }

    /**
     * 跳转至系统无障碍设置页面
     */
    fun openAccessibilitySettings(context: Context = this.context) {
        LocalAdbSettingsNavigator.openAccessibilitySettings(context)
    }

    /**
     * 一键激活无障碍服务（优先通过 Root，备选通过 ADB 回环连接执行 settings put secure）
     */
    suspend fun grantAccessibilityPermission(activePort: Int? = null): Result<Unit> =
        operations.grantAccessibilityPermission(activePort)

    /**
     * 跳转至系统开发者选项页面
     */
    fun openDevelopmentSettings(context: Context = this.context) {
        LocalAdbSettingsNavigator.openDevelopmentSettings(context)
    }

    /**
     * 跳转至厂商系统自启动管理页面，若失败则降级跳转到应用详情页
     */
    fun openSystemAutoStartSettings(context: Context = this.context) {
        LocalAdbSettingsNavigator.openSystemAutoStartSettings(context)
    }

    /**
     * 自动探测当前活跃的本地无线调试端口
     */
    suspend fun detectActiveAdbPort(targetFixedPort: Int = DEFAULT_LOCAL_PORT): Int? =
        LocalAdbPortDetector.detectActiveAdbPort(context, targetFixedPort)

    /**
     * 通过本地回环 ADB 执行 pm grant 授权 WRITE_SECURE_SETTINGS，并协同配置无障碍与永久授权
     */
    suspend fun grantSecureSettingsPermission(
        activePort: Int,
        enableAccessibility: Boolean = false,
    ): Result<String> =
        operations.grantSecureSettingsPermission(activePort, enableAccessibility)

    /**
     * 固定本地 ADB 调试端口（优先走 Root，无 Root 则通过 adb tcpip 协议服务）
     */
    suspend fun fixAdbPort(
        activePort: Int? = null,
        targetFixedPort: Int = DEFAULT_LOCAL_PORT,
        useRoot: Boolean = false,
    ): Result<String> =
        operations.fixAdbPort(activePort, targetFixedPort, useRoot)

    fun armWifiListenerIfNeeded(
        targetFixedPort: Int = DEFAULT_LOCAL_PORT,
        sessionRepository: SessionRepository? = null,
    ) {
        autoConfigurator.armWifiListenerIfNeeded(targetFixedPort, sessionRepository)
    }

    fun disarmWifiListener() {
        autoConfigurator.disarmWifiListener()
    }

    enum class AutoConfigureOutcome {
        SUCCESS,
        ALREADY_IN_PROGRESS,
        FAILED,
    }

    suspend fun executeAutoConfigureFlow(
        targetFixedPort: Int = DEFAULT_LOCAL_PORT,
        sessionRepository: SessionRepository? = null,
        isBootStart: Boolean = false,
    ): AutoConfigureOutcome =
        autoConfigurator.executeAutoConfigureFlow(targetFixedPort, sessionRepository, isBootStart)

    /**
     * 自动配置流程（冷启动或开机自启）
     */
    suspend fun autoConfigure(
        fixedPort: Int = DEFAULT_LOCAL_PORT,
        sessionRepository: SessionRepository? = null,
        isBootStart: Boolean = false,
    ): Result<Unit> =
        autoConfigurator.autoConfigure(fixedPort, sessionRepository, isBootStart)
}

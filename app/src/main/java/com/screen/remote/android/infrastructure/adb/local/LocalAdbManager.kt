package com.screen.remote.android.infrastructure.adb.local

import android.Manifest
import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.service.quicksettings.TileService
import com.screen.remote.android.core.common.LogTags
import com.screen.remote.android.core.common.manager.LogManager
import com.screen.remote.android.core.common.util.NetworkUtils
import com.screen.remote.android.core.data.datastore.PreferencesManager
import com.screen.remote.android.core.data.repository.SessionRepository
import com.screen.remote.android.core.domain.model.ConnectionCandidate
import com.screen.remote.android.core.domain.model.ConnectionTransport
import com.screen.remote.android.infrastructure.accessibility.AdbAuthAccessibilityService
import com.screen.remote.android.infrastructure.adb.connection.AdbConnectionManager
import dadb.android.wireless.AdbMdnsDiscoverer
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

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

        private val AUTO_START_INTENTS =
            listOf(
                // Xiaomi / Redmi / POCO
                listOf("xiaomi", "redmi", "blackshark") to
                    listOf(
                        "com.miui.securitycenter/com.miui.permcenter.autostart.AutoStartManagementActivity",
                        "com.miui.securitycenter",
                    ),
                // Huawei / Honor
                listOf("huawei", "honor") to
                    listOf(
                        "com.huawei.systemmanager/.startupmgr.ui.StartupNormalAppListActivity",
                        "com.huawei.systemmanager/.appcontrol.activity.StartupAppControlActivity",
                        "com.huawei.systemmanager/.optimize.process.ProtectActivity",
                        "com.huawei.systemmanager/.optimize.bootstart.BootStartActivity",
                        "com.hihonor.systemmanager/.startupmgr.ui.StartupNormalAppListActivity",
                        "com.hihonor.systemmanager",
                        "com.huawei.systemmanager",
                    ),
                // vivo / iQOO
                listOf("vivo", "iqoo") to
                    listOf(
                        "com.iqoo.secure/.ui.phoneoptimize.BgStartUpManager",
                        "com.iqoo.secure/.safeguard.PurviewTabActivity",
                        "com.vivo.permissionmanager/.activity.BgStartUpManagerActivity",
                        "com.iqoo.secure",
                        "com.vivo.permissionmanager",
                    ),
                // OPPO / Realme / OnePlus
                listOf("oppo", "realme", "oneplus") to
                    listOf(
                        "com.coloros.safecenter/.startupapp.StartupAppListActivity",
                        "com.coloros.safecenter/.permission.startup.StartupAppListActivity",
                        "com.oppo.safe/.permission.startup.StartupAppListActivity",
                        "com.oneplus.security/.chainlaunch.view.ChainLaunchAppListActivity",
                        "com.coloros.oppoguardelf/com.coloros.powermanager.fuelgaue.PowerUsageModelActivity",
                        "com.coloros.safecenter/com.coloros.privacypermissionsentry.PermissionTopActivity",
                        "com.coloros.safecenter",
                        "com.oppo.safe",
                        "com.oneplus.security",
                        "com.coloros.oppoguardelf",
                    ),
                // Samsung
                listOf("samsung") to
                    listOf(
                        "com.samsung.android.sm_cn/com.samsung.android.sm.ui.ram.AutoRunActivity",
                        "com.samsung.android.sm_cn/com.samsung.android.sm.ui.appmanagement.AppManagementActivity",
                        "com.samsung.android.sm_cn/com.samsung.android.sm.ui.cstyleboard.SmartManagerDashBoardActivity",
                        "com.samsung.android.sm_cn/.ui.ram.RamActivity",
                        "com.samsung.android.sm_cn/.app.dashboard.SmartManagerDashBoardActivity",
                        "com.samsung.android.sm/com.samsung.android.sm.ui.ram.AutoRunActivity",
                        "com.samsung.android.sm/com.samsung.android.sm.ui.appmanagement.AppManagementActivity",
                        "com.samsung.android.sm/com.samsung.android.sm.ui.cstyleboard.SmartManagerDashBoardActivity",
                        "com.samsung.android.sm/.ui.ram.RamActivity",
                        "com.samsung.android.sm/.app.dashboard.SmartManagerDashBoardActivity",
                        "com.samsung.android.lool/com.samsung.android.sm.ui.battery.BatteryActivity",
                        "com.samsung.android.sm_cn",
                        "com.samsung.android.sm",
                    ),
                // Meizu
                listOf("meizu") to
                    listOf(
                        "com.meizu.safe/.permission.SmartBGActivity",
                        "com.meizu.safe/.permission.PermissionMainActivity",
                        "com.meizu.safe",
                    ),
            )

        private val BATTERY_OPTIMIZATION_INTENTS =
            listOf(
                // vivo / iQOO
                listOf("vivo", "iqoo") to
                    listOf(
                        "com.iqoo.powersaving/.BackgroundHighUsageActivity",
                        "com.iqoo.powersaving/.PowerUsageModelActivity",
                        "com.vivo.abe/.feature.mone.activity.BatterySavingStrategyActivity",
                        "com.iqoo.powersaving",
                    ),
                // Xiaomi / MIUI / HyperOS
                listOf("xiaomi", "redmi", "blackshark") to
                    listOf(
                        "com.miui.powerkeeper/.ui.HiddenAppsConfigActivity",
                        "com.miui.powerkeeper",
                    ),
                // Huawei / Honor
                listOf("huawei", "honor") to
                    listOf(
                        "com.huawei.systemmanager/.power.ui.HwPowerManagerActivity",
                        "com.huawei.systemmanager",
                    ),
                // OPPO / Realme / OnePlus
                listOf("oppo", "realme", "oneplus") to
                    listOf(
                        "com.coloros.oppoguardelf/com.coloros.powermanager.fuelgaue.PowerUsageModelActivity",
                        "com.coloros.oppoguardelf",
                    ),
            )

        fun getInstance(context: Context): LocalAdbManager =
            instance ?: synchronized(this) {
                instance ?: LocalAdbManager(context.applicationContext).also { instance = it }
            }
    }

    private val managerScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val connectivityManager by lazy {
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    }
    private var wifiNetworkCallback: ConnectivityManager.NetworkCallback? = null
    private val wifiCallbackLock = Any()

    private val isAutoConfiguringInProgress = AtomicBoolean(false)

    /**
     * 检查是否已获得 WRITE_SECURE_SETTINGS 权限
     */
    fun hasWriteSecureSettingsPermission(): Boolean =
        context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    /**
     * 检查设备是否具备 Root 权限
     */
    fun isRootAvailable(): Boolean =
        runCatching {
            val process = ProcessBuilder("su", "-c", "id").start()
            val reader = process.inputStream.bufferedReader()
            val output = reader.readLine().orEmpty()
            val exitCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (process.waitFor(5, java.util.concurrent.TimeUnit.SECONDS)) process.exitValue() else -1
            } else {
                process.waitFor()
            }
            exitCode == 0 && output.contains("uid=0")
        }.getOrDefault(false)

    /**
     * 执行 Root 命令行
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
                throw java.io.IOException("Root command failed ($exitCode): $output")
            }
            output
        }

    /**
     * 检查当前 WiFi 是否连接
     */
    fun isWifiConnected(): Boolean {
        val cm = connectivityManager ?: return false
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    /**
     * 获取设备当前的局域网 IPv4 地址
     */
    fun getLocalIpAddress(): String? = NetworkUtils.getLocalIpAddress(context)

    /**
     * 获取设备当前连接的 WiFi 名称
     */
    fun getConnectedWifiSsid(): String = NetworkUtils.getWifiSsid(context)

    /**
     * 开启无线调试并在固定端口监听。
     *
     * 1. 优先 Root (若用户在设置中开启且有 Root 权限): setprop service.adb.tcp.port <port>; stop adbd; start adbd
     * 2. 若未启用 Root 则尝试 Secure Settings 与本地端口固定流程。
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
                    configured = isPortOpen(LOCAL_HOST, targetFixedPort, timeoutMs = 500)
                }

                delay(600L)
                val ready = isPortOpen(LOCAL_HOST, targetFixedPort, timeoutMs = 800)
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
     * Android 11+ 默认 adb_allowed_connection_time 为 7 天（604800000 毫秒），值为 0L 表示永久有效（已停用超时）
     */
    fun isAdbAuthTimeoutDisabled(): Boolean =
        runCatching {
            Settings.Global.getLong(context.contentResolver, ADB_ALLOWED_CONNECTION_TIME_SETTING, 604800000L) == 0L
        }.getOrDefault(false)

    /**
     * 写入全局 ADB 授权超时设置（需 WRITE_SECURE_SETTINGS 权限）
     * disabled = true 写入 0L（永久有效），disabled = false 写入 604800000L（7天系统默认）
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
        runCatching {
            val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            powerManager?.isIgnoringBatteryOptimizations(context.packageName) ?: false
        }.getOrDefault(false)

    /**
     * 请求忽略电池优化
     */
    @SuppressLint("BatteryLife")
    fun requestIgnoreBatteryOptimizations() {
        runCatching {
            val intent =
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:${context.packageName}")
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
            context.startActivity(intent)
        }.onFailure { e ->
            LogManager.e(LogTags.SETTINGS_VM, "Failed to request ignore battery optimizations: ${e.message}", e)
        }
    }

    /**
     * 撤销应用的电池优化白名单（恢复电池优化受限状态）。
     *
     * 1. 优先尝试 Root 执行: dumpsys deviceidle whitelist -<packageName>
     * 2. 若无 Root 或执行失败，尝试本地 ADB 回环执行该 dumpsys 指令
     * 3. 验证 !isIgnoringBatteryOptimizations() 是否生效
     *
     * @param targetPort 期望连接的无线调试端口（默认探测或固定端口）
     * @return Result<Boolean> true 表示已成功撤销白名单，false 表示权限不足或无法自动撤销
     */
    suspend fun revokeBatteryOptimization(targetPort: Int? = null): Result<Boolean> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (!isIgnoringBatteryOptimizations()) {
                    LogManager.i(LogTags.SETTINGS_VM, "Battery optimization is already revoked")
                    return@runCatching true
                }

                // 1. Root 路径
                if (isRootAvailable()) {
                    LogManager.i(LogTags.SETTINGS_VM, "Attempting to revoke battery optimization via Root")
                    val rootRes = executeRootCommand("dumpsys deviceidle whitelist -${context.packageName}")
                    LogManager.i(LogTags.SETTINGS_VM, "Revoke battery optimization root result: $rootRes")
                    if (!isIgnoringBatteryOptimizations()) {
                        LogManager.i(LogTags.SETTINGS_VM, "Battery optimization revoked via Root successfully")
                        return@runCatching true
                    }
                }

                // 2. 本地 ADB 回环路径
                val activePort = detectActiveAdbPort(targetFixedPort = targetPort ?: DEFAULT_LOCAL_PORT)
                if (activePort != null) {
                    val connectionManager = AdbConnectionManager.getInstance(context)
                    val candidate =
                        ConnectionCandidate(
                            transport = ConnectionTransport.TCP,
                            host = LOCAL_HOST,
                            port = activePort,
                        )
                    LogManager.i(
                        LogTags.ADB_CONNECTION,
                        "Attempting local ADB loopback to $LOCAL_HOST:$activePort to revoke battery optimization",
                    )
                    val connectionResult =
                        runCatching {
                            connectionManager.connectCandidate(
                                candidate = candidate,
                                forceReconnect = true,
                            )
                        }.getOrNull()

                    if (connectionResult != null && connectionResult.isSuccess) {
                        val connection = connectionResult.getOrThrow()
                        try {
                            val shellResult = connection.executeShell("dumpsys deviceidle whitelist -${context.packageName}")
                            LogManager.i(
                                LogTags.ADB_CONNECTION,
                                "Revoke battery optimization shell output: ${shellResult.getOrNull()}",
                            )
                            if (!isIgnoringBatteryOptimizations()) {
                                LogManager.i(LogTags.SETTINGS_VM, "Battery optimization revoked via ADB loopback successfully")
                                return@runCatching true
                            }
                        } catch (e: Exception) {
                            LogManager.w(LogTags.ADB_CONNECTION, "Failed executing revoke battery command over ADB: ${e.message}")
                        } finally {
                            runCatching {
                                connectionManager.disconnectDevice(candidate.deviceIdentifier())
                            }
                        }
                    }
                }

                LogManager.w(LogTags.SETTINGS_VM, "Unable to automatically revoke battery optimization; ADB/Root unavailable or failed")
                false
            }.fold(
                onSuccess = { Result.success(it) },
                onFailure = { e ->
                    LogManager.e(LogTags.SETTINGS_VM, "Exception in revokeBatteryOptimization: ${e.message}", e)
                    Result.success(false)
                },
            )
        }

    /**
     * 打开系统电池优化设置页面（用于查看或关闭白名单，优先尝试厂商后台高耗电设置页面）
     */
    fun openBatteryOptimizationSettings(context: Context = this.context) {
        val manufacturer = Build.MANUFACTURER.orEmpty().lowercase()
        LogManager.i(LogTags.SETTINGS_VM, "Opening battery optimization settings for manufacturer: $manufacturer")

        val targetList =
            BATTERY_OPTIMIZATION_INTENTS.firstOrNull { (brands, _) ->
                brands.any { manufacturer.contains(it) }
            }?.second.orEmpty()

        for (target in targetList) {
            val launched =
                runCatching {
                    val intent =
                        if (target.contains("/")) {
                            val comp = ComponentName.unflattenFromString(target) ?: return@runCatching false
                            Intent().apply {
                                component = comp
                                putExtra("package_name", context.packageName)
                                putExtra("package", context.packageName)
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                            }
                        } else {
                            context.packageManager.getLaunchIntentForPackage(target)?.apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                            }
                        }
                    if (intent != null) {
                        context.startActivity(intent)
                        true
                    } else {
                        false
                    }
                }.getOrDefault(false)

            if (launched) {
                LogManager.i(LogTags.SETTINGS_VM, "Successfully launched OEM battery optimization settings: $target")
                return
            }
        }

        // 兜底方案 1：系统标准忽略电池优化白名单页面
        val standardLaunched =
            runCatching {
                val intent =
                    Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                context.startActivity(intent)
                true
            }.getOrDefault(false)

        if (standardLaunched) {
            LogManager.i(LogTags.SETTINGS_VM, "Successfully launched standard battery optimization settings")
            return
        }

        // 兜底方案 2：跳转至应用详情设置
        runCatching {
            val fallbackIntent =
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.parse("package:${context.packageName}")
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
            context.startActivity(fallbackIntent)
            LogManager.i(LogTags.SETTINGS_VM, "Successfully launched application details settings as fallback")
        }.onFailure { e ->
            LogManager.e(LogTags.SETTINGS_VM, "Failed to open any battery optimization settings: ${e.message}", e)
        }
    }

    /**
     * 跳转至系统无线调试设置页面（首选 Android 12+ QS Tile 对应组件，失败后降级至开发者选项）
     */
    fun openWirelessDebuggingSettings(context: Context = this.context) {
        runCatching {
            val directIntent =
                Intent(TileService.ACTION_QS_TILE_PREFERENCES).apply {
                    putExtra(
                        Intent.EXTRA_COMPONENT_NAME,
                        ComponentName(
                            "com.android.settings",
                            "com.android.settings.development.qstile.DevelopmentTiles\$WirelessDebugging",
                        ),
                    )
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
            context.startActivity(directIntent)
            LogManager.i(LogTags.SETTINGS_VM, "Opened wireless debugging settings via QS tile component")
        }.recoverCatching { directError ->
            LogManager.w(
                LogTags.SETTINGS_VM,
                "Failed to open wireless debugging direct page, fallback to dev settings: ${directError.message}",
            )
            val fallbackIntent =
                Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
            context.startActivity(fallbackIntent)
            LogManager.i(LogTags.SETTINGS_VM, "Opened development settings fallback")
        }.onFailure { e ->
            LogManager.e(LogTags.SETTINGS_VM, "Failed to open wireless debugging or development settings: ${e.message}", e)
        }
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
        runCatching {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
            LogManager.i(LogTags.SETTINGS_VM, "Opened accessibility settings")
        }.onFailure { e ->
            LogManager.e(LogTags.SETTINGS_VM, "Failed to open accessibility settings: ${e.message}", e)
        }
    }

    /**
     * 一键激活无障碍服务（优先通过 Root，备选通过 ADB 回环连接执行 settings put secure）
     */
    suspend fun grantAccessibilityPermission(activePort: Int? = null): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val serviceComponent = ComponentName(context, AdbAuthAccessibilityService::class.java).flattenToString()
                val currentServices = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
                val newServices = if (!currentServices.contains(serviceComponent)) {
                    if (currentServices.isBlank()) serviceComponent else "$currentServices:$serviceComponent"
                } else {
                    currentServices
                }

                // 1. 优先尝试 Root 执行
                if (isRootAvailable()) {
                    val cmd = "settings put secure enabled_accessibility_services \"$newServices\" && settings put secure accessibility_enabled 1"
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        executeRootCommand("appops set ${context.packageName} ACCESS_RESTRICTED_SETTINGS allow")
                    }
                    val rootRes = executeRootCommand(cmd)
                    if (rootRes.isSuccess && AdbAuthAccessibilityService.isServiceEnabled(context)) {
                        LogManager.i(LogTags.ADB_CONNECTION, "Accessibility service enabled via Root")
                        return@runCatching
                    }
                }

                // 2. 尝试通过 ADB 回环连接执行
                val port = activePort ?: detectActiveAdbPort()
                if (port != null) {
                    val connectionManager = AdbConnectionManager.getInstance(context)
                    val candidate = ConnectionCandidate(
                        transport = ConnectionTransport.TCP,
                        host = LOCAL_HOST,
                        port = port,
                    )
                    val connectionResult = connectionManager.connectCandidate(candidate, forceReconnect = true)
                    if (connectionResult.isSuccess) {
                        val connection = connectionResult.getOrThrow()
                        try {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                connection.executeShell("appops set ${context.packageName} ACCESS_RESTRICTED_SETTINGS allow")
                            }
                            connection.executeShell("settings put secure enabled_accessibility_services \"$newServices\"")
                            connection.executeShell("settings put secure accessibility_enabled 1")
                            if (AdbAuthAccessibilityService.isServiceEnabled(context)) {
                                LogManager.i(LogTags.ADB_CONNECTION, "Accessibility service enabled via ADB loopback")
                                return@runCatching
                            }
                        } finally {
                            connectionManager.disconnectDevice(candidate.deviceIdentifier())
                        }
                    }
                }

                // 若无法自动激活，直接跳转系统无障碍设置让用户手动开启
                withContext(Dispatchers.Main) {
                    openAccessibilitySettings(context)
                }
                throw IllegalStateException("未检测到 Root 或 ADB 权限，已为您打开系统无障碍设置")
            }
        }

    /**
     * 跳转至系统开发者选项页面
     */
    fun openDevelopmentSettings(context: Context = this.context) {
        runCatching {
            val intent =
                Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
            context.startActivity(intent)
            LogManager.i(LogTags.SETTINGS_VM, "Opened development settings")
        }.onFailure { e ->
            LogManager.e(LogTags.SETTINGS_VM, "Failed to open development settings: ${e.message}", e)
        }
    }

    /**
     * 跳转至厂商系统自启动管理页面，若失败则降级跳转到应用详情页
     */
    fun openSystemAutoStartSettings(context: Context = this.context) {
        val manufacturer = Build.MANUFACTURER.orEmpty().lowercase()
        LogManager.i(LogTags.SETTINGS_VM, "Opening system autostart settings for manufacturer: $manufacturer")

        val targetList =
            AUTO_START_INTENTS.firstOrNull { (brands, _) ->
                brands.any { manufacturer.contains(it) }
            }?.second.orEmpty()

        for (target in targetList) {
            val launched =
                runCatching {
                    val intent =
                        if (target.contains("/")) {
                            val comp = ComponentName.unflattenFromString(target) ?: return@runCatching false
                            Intent().apply {
                                component = comp
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                            }
                        } else {
                            context.packageManager.getLaunchIntentForPackage(target)?.apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                            }
                        }
                    if (intent != null) {
                        context.startActivity(intent)
                        true
                    } else {
                        false
                    }
                }.getOrDefault(false)

            if (launched) {
                LogManager.i(LogTags.SETTINGS_VM, "Successfully launched system autostart with: $target")
                return
            }
        }

        // 兜底方案：跳转至应用详情设置
        runCatching {
            val intent =
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
            context.startActivity(intent)
            LogManager.i(LogTags.SETTINGS_VM, "Fallback to application details settings for autostart")
        }.recoverCatching {
            val intent =
                Intent(Settings.ACTION_SETTINGS).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
            context.startActivity(intent)
            LogManager.i(LogTags.SETTINGS_VM, "Fallback to general settings for autostart")
        }.onFailure { e ->
            LogManager.e(LogTags.SETTINGS_VM, "Failed to open any autostart or settings page: ${e.message}", e)
        }
    }

    private fun isPortOpen(host: String, port: Int, timeoutMs: Int = 150): Boolean {
        if (port !in 1..65535) return false
        return runCatching {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), timeoutMs)
                true
            }
        }.getOrDefault(false)
    }

    /**
     * 自动探测当前活跃的本地无线调试端口
     *
     * 1. 优先极速探测目标固定端口 (如 5555) 是否可连通
     * 2. 若不通，检查系统属性 service.adb.tcp.port
     * 3. 若仍不通，通过 mDNS / NSD 服务发现获取系统广播的无线调试连接端口 (_adb-tls-connect._tcp)
     *
     * @param targetFixedPort 目标固定端口，默认为 5555
     * @return 探测到的活跃端口号，若均未探测到则返回 null
     */
    @Suppress("DEPRECATION")
    suspend fun detectActiveAdbPort(targetFixedPort: Int = DEFAULT_LOCAL_PORT): Int? =
        withContext(Dispatchers.IO) {
            // 1. 优先快速探测目标固定端口
            if (isPortOpen(LOCAL_HOST, targetFixedPort, timeoutMs = 150)) {
                LogManager.i(LogTags.SETTINGS_VM, "Detected active ADB on target fixed port $targetFixedPort")
                return@withContext targetFixedPort
            }

            // 若目标端口不是默认端口 5555，快速探测 5555
            if (targetFixedPort != DEFAULT_LOCAL_PORT && isPortOpen(LOCAL_HOST, DEFAULT_LOCAL_PORT, timeoutMs = 150)) {
                LogManager.i(LogTags.SETTINGS_VM, "Detected active ADB on default port $DEFAULT_LOCAL_PORT")
                return@withContext DEFAULT_LOCAL_PORT
            }

            // 2. 检查系统属性 service.adb.tcp.port
            val sysPropPort =
                runCatching {
                    val clazz = Class.forName("android.os.SystemProperties")
                    val getMethod = clazz.getMethod("get", String::class.java)
                    val value = getMethod.invoke(null, "service.adb.tcp.port") as? String
                    value?.toIntOrNull()?.takeIf { it in 1..65535 }
                }.getOrNull()

            if (sysPropPort != null && sysPropPort != targetFixedPort && sysPropPort != DEFAULT_LOCAL_PORT) {
                if (isPortOpen(LOCAL_HOST, sysPropPort, timeoutMs = 150)) {
                    LogManager.i(LogTags.SETTINGS_VM, "Detected active ADB on sysprop port $sysPropPort")
                    return@withContext sysPropPort
                }
            }

            // 2.5 检查 Android 11+ 系统动态 TLS 端口属性 service.adb.tls.port
            val tlsPropPort =
                runCatching {
                    val clazz = Class.forName("android.os.SystemProperties")
                    val getMethod = clazz.getMethod("get", String::class.java)
                    val value = getMethod.invoke(null, "service.adb.tls.port") as? String
                    value?.toIntOrNull()?.takeIf { it in 1..65535 }
                }.getOrNull()

            if (tlsPropPort != null && tlsPropPort != targetFixedPort && tlsPropPort != DEFAULT_LOCAL_PORT) {
                if (isPortOpen(LOCAL_HOST, tlsPropPort, timeoutMs = 150)) {
                    LogManager.i(LogTags.SETTINGS_VM, "Detected active ADB on TLS prop port $tlsPropPort")
                    return@withContext tlsPropPort
                }
            }

            // 3. 通过 mDNS / NSD 发现 _adb-tls-connect._tcp
            val mdnsPort =
                runCatching {
                    val endpoint =
                        AdbMdnsDiscoverer.discoverConnectService(
                            context = context,
                            timeoutMs = 2000L,
                            includeLanDevices = false,
                        ) ?: AdbMdnsDiscoverer.discoverConnectService(
                            context = context,
                            timeoutMs = 1000L,
                            includeLanDevices = true,
                        )
                    endpoint?.port?.takeIf { it in 1..65535 }
                }.getOrNull()

            if (mdnsPort != null) {
                LogManager.i(LogTags.SETTINGS_VM, "Detected active ADB on mDNS discovered port $mdnsPort")
                return@withContext mdnsPort
            }

            LogManager.d(LogTags.SETTINGS_VM, "No active ADB port detected")
            null
        }

    /**
     * 通过本地回环 ADB 执行 pm grant 授权 WRITE_SECURE_SETTINGS，并协同配置无障碍与永久授权
     *
     * @param activePort 当前正在监听的无线调试端口
     * @param enableAccessibility 是否同时静默激活无障碍授权助手服务
     */
    suspend fun grantSecureSettingsPermission(
        activePort: Int,
        enableAccessibility: Boolean = false,
    ): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                // 赋予无障碍自动确认限时凭证 (20秒)
                AdbAuthAccessibilityService.grantAuthPermit(20000L)

                val connectionManager = AdbConnectionManager.getInstance(context)
                val candidate =
                    ConnectionCandidate(
                        transport = ConnectionTransport.TCP,
                        host = LOCAL_HOST,
                        port = activePort,
                    )
                LogManager.i(LogTags.ADB_CONNECTION, "Attempting local ADB loopback connection to $LOCAL_HOST:$activePort for grant")
                val connectionResult =
                    connectionManager.connectCandidate(
                        candidate = candidate,
                        forceReconnect = true,
                    )
                if (connectionResult.isFailure) {
                    throw connectionResult.exceptionOrNull()
                        ?: Exception("无法连接到 $LOCAL_HOST:$activePort")
                }
                val connection = connectionResult.getOrThrow()
                try {
                    val pkg = context.packageName
                    // 1. 授权 WRITE_SECURE_SETTINGS
                    val cmd = "pm grant $pkg android.permission.WRITE_SECURE_SETTINGS"
                    val output = connection.executeShell(cmd).getOrThrow()

                    // 2. 解除 Android 13+ 受限设置拦截
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        connection.executeShell("appops set $pkg ACCESS_RESTRICTED_SETTINGS allow")
                        LogManager.i(LogTags.ADB_CONNECTION, "Allowed ACCESS_RESTRICTED_SETTINGS for $pkg")
                    }

                    // 3. 静默激活本应用的无障碍授权助手服务
                    if (enableAccessibility) {
                        runCatching {
                            val serviceComponent = ComponentName(context, AdbAuthAccessibilityService::class.java).flattenToString()
                            val currentServices = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
                            if (!currentServices.contains(serviceComponent)) {
                                val newServices = if (currentServices.isBlank()) serviceComponent else "$currentServices:$serviceComponent"
                                connection.executeShell("settings put secure enabled_accessibility_services \"$newServices\"")
                                connection.executeShell("settings put secure accessibility_enabled 1")
                                LogManager.i(LogTags.ADB_CONNECTION, "AdbAuthAccessibilityService silently enabled via ADB")
                            }
                        }
                    }

                    // 4. 永久关闭 7 天无连接自动撤销限制
                    connection.executeShell("settings put global adb_allowed_connection_time 0")

                    if (hasWriteSecureSettingsPermission()) {
                        LogManager.i(LogTags.ADB_CONNECTION, "WRITE_SECURE_SETTINGS permission granted successfully")
                        output.ifBlank { "授权成功" }
                    } else {
                        throw IllegalStateException("授权命令执行完毕，但权限未生效: $output")
                    }
                } finally {
                    AdbAuthAccessibilityService.consumeAuthPermit()
                    connectionManager.disconnectDevice(candidate.deviceIdentifier())
                }
            }
        }

    /**
     * 固定本地 ADB 调试端口（优先走 Root，无 Root 则通过 adb tcpip 协议服务）
     *
     * @param activePort 当前可连通的无线调试端口（若为空或失效则现场重新探测）
     * @param targetFixedPort 期望固定的目标端口（通常为 5555）
     * @param useRoot 是否允许使用 Root 辅助快速固定
     */
    suspend fun fixAdbPort(
        activePort: Int? = null,
        targetFixedPort: Int = DEFAULT_LOCAL_PORT,
        useRoot: Boolean = false,
    ): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(targetFixedPort in 1024..65535) {
                    "目标端口无效: $targetFixedPort (必须在 1024..65535 范围内)"
                }

                // 1. 若用户在设置中显式勾选了 Root 辅助且设备有 Root 权限，优先原子化 Root 执行
                if (useRoot && isRootAvailable()) {
                    LogManager.i(LogTags.ADB_CONNECTION, "Fixing ADB port to $targetFixedPort via Root command")
                    val rootCmd = "setprop service.adb.tcp.port $targetFixedPort && stop adbd && start adbd"
                    val rootRes = executeRootCommand(rootCmd)
                    if (rootRes.isSuccess) {
                        for (i in 0 until 6) {
                            delay(500L)
                            if (isPortOpen(LOCAL_HOST, targetFixedPort, timeoutMs = 800)) {
                                LogManager.i(LogTags.ADB_CONNECTION, "ADB port fixed to $targetFixedPort via Root successfully")
                                return@runCatching "已通过 Root 固定端口为 $targetFixedPort"
                            }
                        }
                    }
                    LogManager.w(LogTags.ADB_CONNECTION, "Root fix port attempt failed or timed out; falling back to ADB loopback")
                }

                // 2. 现场执行最新端口探测，优先使用实时可连接的端口
                val resolvedPort = detectActiveAdbPort(targetFixedPort = targetFixedPort)
                    ?: activePort
                    ?: throw IllegalStateException("未检测到活跃的无线调试端口，请先开启无线调试")

                // 发起连接前赋予无障碍确认凭证
                AdbAuthAccessibilityService.grantAuthPermit(15000L)

                val connectionManager = AdbConnectionManager.getInstance(context)
                val candidate =
                    ConnectionCandidate(
                        transport = ConnectionTransport.TCP,
                        host = LOCAL_HOST,
                        port = resolvedPort,
                    )
                val connectionResult =
                    connectionManager.connectCandidate(
                        candidate = candidate,
                        forceReconnect = true,
                    )
                if (connectionResult.isFailure) {
                    throw connectionResult.exceptionOrNull()
                        ?: Exception("无法连接到当前调试端口 $LOCAL_HOST:$resolvedPort")
                }
                val connection = connectionResult.getOrThrow()
                val output =
                    try {
                        val serviceResult = connection.executeService("tcpip:$targetFixedPort")
                        serviceResult.getOrElse { error ->
                            LogManager.d(
                                LogTags.ADB_CONNECTION,
                                "executeService tcpip returned (expected adbd restart disconnect): ${error.message}",
                            )
                            "restarting in TCP mode port: $targetFixedPort"
                        }
                    } finally {
                        AdbAuthAccessibilityService.consumeAuthPermit()
                        connectionManager.disconnectDevice(candidate.deviceIdentifier())
                    }

                // 3. 等待 adbd 重启并监听 targetFixedPort（首次等待 1000ms）
                delay(1000L)
                var portReady = isPortOpen(LOCAL_HOST, targetFixedPort, timeoutMs = 1000)
                if (!portReady) {
                    delay(1000L)
                    portReady = isPortOpen(LOCAL_HOST, targetFixedPort, timeoutMs = 1000)
                }

                if (!portReady) {
                    throw IllegalStateException("已发送固定端口指令，但在 $targetFixedPort 端口未检测到 ADB 监听，请重试")
                }

                LogManager.i(
                    LogTags.ADB_CONNECTION,
                    "Fixed ADB port to $targetFixedPort (from $resolvedPort), verified ready: $portReady, output: $output",
                )
                output.ifBlank { "已固定端口为 $targetFixedPort" }
            }
        }

    fun armWifiListenerIfNeeded(
        targetFixedPort: Int = DEFAULT_LOCAL_PORT,
        sessionRepository: SessionRepository? = null,
    ) {
        synchronized(wifiCallbackLock) {
            if (wifiNetworkCallback != null) return // Already armed
            val cm = connectivityManager ?: return

            val callback =
                object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) {
                        LogManager.i(LogTags.SETTINGS_VM, "WiFi network available, verifying adbd on port $targetFixedPort")
                        managerScope.launch {
                            checkAndEnableAdbd(targetFixedPort, sessionRepository)
                        }
                    }

                    override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                        if (networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                            LogManager.i(LogTags.SETTINGS_VM, "WiFi capabilities changed, verifying adbd on port $targetFixedPort")
                            managerScope.launch {
                                checkAndEnableAdbd(targetFixedPort, sessionRepository)
                            }
                        }
                    }
                }

            runCatching {
                val request =
                    NetworkRequest.Builder()
                        .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                        .build()
                cm.registerNetworkCallback(request, callback)
                wifiNetworkCallback = callback
                LogManager.i(LogTags.SETTINGS_VM, "WiFi network listener armed for local ADB auto-configuration")
            }.onFailure { e ->
                LogManager.e(LogTags.SETTINGS_VM, "Failed to register WiFi network callback: ${e.message}", e)
            }
        }
    }

    private suspend fun checkAndEnableAdbd(
        targetFixedPort: Int,
        sessionRepository: SessionRepository?,
    ) {
        executeAutoConfigureFlow(targetFixedPort, sessionRepository, isBootStart = false)
    }

    fun disarmWifiListener() {
        synchronized(wifiCallbackLock) {
            val callback = wifiNetworkCallback ?: return
            runCatching {
                connectivityManager?.unregisterNetworkCallback(callback)
                LogManager.i(LogTags.SETTINGS_VM, "WiFi network listener disarmed (local ADB is ready or disabled)")
            }.onFailure { e ->
                LogManager.w(LogTags.SETTINGS_VM, "Failed to unregister WiFi network callback: ${e.message}")
            }
            wifiNetworkCallback = null
        }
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
        withContext(Dispatchers.IO) {
            if (!isAutoConfiguringInProgress.compareAndSet(false, true)) {
                LogManager.d(LogTags.SETTINGS_VM, "executeAutoConfigureFlow skipped: auto-configuration already in progress")
                return@withContext AutoConfigureOutcome.ALREADY_IN_PROGRESS
            }
            try {
                val preferencesManager = PreferencesManager(context)
                val settings = runCatching { preferencesManager.settingsFlow.first() }.getOrNull()
                val effectiveFixedPort = settings?.localAdbFixedPort ?: targetFixedPort
                val shouldKeepWifiListener = settings?.localAdbListenWifiState ?: false
                val effectiveUseRoot = settings?.localAdbUseRoot ?: false

                if (hasWriteSecureSettingsPermission() || isRootAvailable()) {
                    // 1. 根据用户在 App 中保存的期望配置，自动对齐开发者选项
                    if (settings?.localAdbDevSettingsEnabled == true && !isDevelopmentSettingsEnabled()) {
                        setDevelopmentSettingsEnabled(true)
                    }

                    // 2. 根据用户在 App 中保存的期望配置，自动对齐 USB 调试
                    if (settings?.localAdbUsbDebugEnabled == true && !isAdbUsbEnabled()) {
                        setAdbUsbEnabled(true)
                    }

                    if (isBootStart && !isAdbWifiEnabled()) {
                        LogManager.i(LogTags.SETTINGS_VM, "Auto-configure skipped turning on wireless debugging on boot")
                        if (!isAdbAuthTimeoutDisabled()) {
                            setAdbAuthTimeoutDisabled(true)
                        }
                    } else {
                        val wasWifiEnabled = isAdbWifiEnabled()
                        ensureAdbWifiAndAuthTimeout().getOrThrow()
                        if (!wasWifiEnabled) {
                            delay(1200L) // 等待系统 adbd 启动
                        }
                    }
                }

                // 1. 若 effectiveFixedPort 已经就绪
                if (isPortOpen(LOCAL_HOST, effectiveFixedPort, timeoutMs = 200)) {
                    LogManager.i(LogTags.SETTINGS_VM, "Local ADB port $effectiveFixedPort already listening and ready")
                    sessionRepository?.updateLocalSessionPort(effectiveFixedPort)
                    if (!shouldKeepWifiListener) {
                        disarmWifiListener()
                    }
                    return@withContext AutoConfigureOutcome.SUCCESS
                }

                if (!hasWriteSecureSettingsPermission() && !isRootAvailable()) {
                    LogManager.w(LogTags.SETTINGS_VM, "Auto-configure skipped: missing WRITE_SECURE_SETTINGS or root")
                    return@withContext AutoConfigureOutcome.FAILED
                }

                if (isBootStart && !isAdbWifiEnabled()) {
                    return@withContext AutoConfigureOutcome.FAILED
                }

                // 2. 探测当前无线调试端口
                val activePort = detectActiveAdbPort(targetFixedPort = effectiveFixedPort)
                if (activePort == null) {
                    LogManager.w(LogTags.SETTINGS_VM, "Auto-configure: active wireless debugging port not detected yet")
                    return@withContext AutoConfigureOutcome.FAILED
                }

                // 3. 若探测到的端口就是目标固定端口并且已连通，直接同步
                if (activePort == effectiveFixedPort && isPortOpen(LOCAL_HOST, effectiveFixedPort, timeoutMs = 200)) {
                    sessionRepository?.updateLocalSessionPort(effectiveFixedPort)
                    if (!shouldKeepWifiListener) {
                        disarmWifiListener()
                    }
                    return@withContext AutoConfigureOutcome.SUCCESS
                }

                // 4. 执行端口固定 (tcpip effectiveFixedPort)，传递用户 Root 选项
                val fixResult = fixAdbPort(
                    activePort = activePort,
                    targetFixedPort = effectiveFixedPort,
                    useRoot = effectiveUseRoot,
                )
                if (fixResult.isSuccess && isPortOpen(LOCAL_HOST, effectiveFixedPort, timeoutMs = 500)) {
                    LogManager.i(LogTags.SETTINGS_VM, "Auto-configure successfully fixed port to $effectiveFixedPort")
                    sessionRepository?.updateLocalSessionPort(effectiveFixedPort)
                    if (!shouldKeepWifiListener) {
                        disarmWifiListener()
                    }
                    return@withContext AutoConfigureOutcome.SUCCESS
                } else {
                    LogManager.w(LogTags.SETTINGS_VM, "Auto-configure fix port attempt failed: ${fixResult.exceptionOrNull()?.message}")
                    return@withContext AutoConfigureOutcome.FAILED
                }
            } catch (e: Exception) {
                LogManager.e(LogTags.SETTINGS_VM, "Auto-configure flow failed: ${e.message}", e)
                AutoConfigureOutcome.FAILED
            } finally {
                isAutoConfiguringInProgress.set(false)
            }
        }

    /**
     * 自动配置流程（冷启动或开机自启）
     */
    suspend fun autoConfigure(
        fixedPort: Int = DEFAULT_LOCAL_PORT,
        sessionRepository: SessionRepository? = null,
        isBootStart: Boolean = false,
    ): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (!hasWriteSecureSettingsPermission() && !isRootAvailable()) {
                    LogManager.w(LogTags.SETTINGS_VM, "Auto-configure skipped: missing WRITE_SECURE_SETTINGS or root")
                    return@runCatching
                }

                // 优先尝试直接执行配置流程
                val outcome = executeAutoConfigureFlow(fixedPort, sessionRepository, isBootStart = isBootStart)
                if (outcome == AutoConfigureOutcome.FAILED && !isBootStart) {
                    // 若尚未成功（例如刚开机 WiFi 尚未连接就绪），动态挂载 WiFi 监听器，待 WiFi 可用时自动重试
                    armWifiListenerIfNeeded(fixedPort, sessionRepository)
                }
            }
        }
}

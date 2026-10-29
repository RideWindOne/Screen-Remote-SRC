package com.screen.remote.android.infrastructure.adb.local

import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.provider.Settings
import com.screen.remote.android.core.common.LogTags
import com.screen.remote.android.core.common.manager.LogManager
import com.screen.remote.android.core.domain.model.ConnectionCandidate
import com.screen.remote.android.core.domain.model.ConnectionTransport
import com.screen.remote.android.infrastructure.accessibility.AdbAuthAccessibilityService
import com.screen.remote.android.infrastructure.adb.connection.AdbConnectionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

internal class LocalAdbOperations(
    private val manager: LocalAdbManager,
    private val context: Context,
) {

    suspend fun revokeBatteryOptimization(targetPort: Int? = null): Result<Boolean> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (!manager.isIgnoringBatteryOptimizations()) {
                    LogManager.i(LogTags.SETTINGS_VM, "Battery optimization is already revoked")
                    return@runCatching true
                }

                // 1. Root 路径
                if (manager.isRootAvailable()) {
                    LogManager.i(LogTags.SETTINGS_VM, "Attempting to revoke battery optimization via Root")
                    val rootRes = manager.executeRootCommand("dumpsys deviceidle whitelist -${context.packageName}")
                    LogManager.i(LogTags.SETTINGS_VM, "Revoke battery optimization root result: $rootRes")
                    if (!manager.isIgnoringBatteryOptimizations()) {
                        LogManager.i(LogTags.SETTINGS_VM, "Battery optimization revoked via Root successfully")
                        return@runCatching true
                    }
                }

                // 2. 本地 ADB 回环路径
                val activePort = manager.detectActiveAdbPort(targetFixedPort = targetPort ?: LocalAdbManager.DEFAULT_LOCAL_PORT)
                if (activePort != null) {
                    val connectionManager = AdbConnectionManager.getInstance(context)
                    val candidate =
                        ConnectionCandidate(
                            transport = ConnectionTransport.TCP,
                            host = LocalAdbManager.LOCAL_HOST,
                            port = activePort,
                        )
                    LogManager.i(
                        LogTags.ADB_CONNECTION,
                        "Attempting local ADB loopback to ${LocalAdbManager.LOCAL_HOST}:$activePort to revoke battery optimization",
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
                            if (!manager.isIgnoringBatteryOptimizations()) {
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
                if (manager.isRootAvailable()) {
                    val cmd = "settings put secure enabled_accessibility_services \"$newServices\" && settings put secure accessibility_enabled 1"
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        manager.executeRootCommand("appops set ${context.packageName} ACCESS_RESTRICTED_SETTINGS allow")
                    }
                    val rootRes = manager.executeRootCommand(cmd)
                    if (rootRes.isSuccess && AdbAuthAccessibilityService.isServiceEnabled(context)) {
                        LogManager.i(LogTags.ADB_CONNECTION, "Accessibility service enabled via Root")
                        return@runCatching
                    }
                }

                // 2. 尝试通过 ADB 回环连接执行
                val port = activePort ?: manager.detectActiveAdbPort()
                if (port != null) {
                    val connectionManager = AdbConnectionManager.getInstance(context)
                    val candidate = ConnectionCandidate(
                        transport = ConnectionTransport.TCP,
                        host = LocalAdbManager.LOCAL_HOST,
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
                    manager.openAccessibilitySettings(context)
                }
                throw IllegalStateException("未检测到 Root 或 ADB 权限，已为您打开系统无障碍设置")
            }
        }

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
                        host = LocalAdbManager.LOCAL_HOST,
                        port = activePort,
                    )
                LogManager.i(LogTags.ADB_CONNECTION, "Attempting local ADB loopback connection to ${LocalAdbManager.LOCAL_HOST}:$activePort for grant")
                val connectionResult =
                    connectionManager.connectCandidate(
                        candidate = candidate,
                        forceReconnect = true,
                    )
                if (connectionResult.isFailure) {
                    throw connectionResult.exceptionOrNull()
                        ?: Exception("无法连接到 ${LocalAdbManager.LOCAL_HOST}:$activePort")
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

                    if (manager.hasWriteSecureSettingsPermission()) {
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

    suspend fun fixAdbPort(
        activePort: Int? = null,
        targetFixedPort: Int = LocalAdbManager.DEFAULT_LOCAL_PORT,
        useRoot: Boolean = false,
    ): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(targetFixedPort in 1024..65535) {
                    "目标端口无效: $targetFixedPort (必须在 1024..65535 范围内)"
                }

                // 1. 若用户在设置中显式勾选了 Root 辅助且设备有 Root 权限，优先原子化 Root 执行
                if (useRoot && manager.isRootAvailable()) {
                    LogManager.i(LogTags.ADB_CONNECTION, "Fixing ADB port to $targetFixedPort via Root command")
                    val rootCmd = "setprop service.adb.tcp.port $targetFixedPort && stop adbd && start adbd"
                    val rootRes = manager.executeRootCommand(rootCmd)
                    if (rootRes.isSuccess) {
                        for (i in 0 until 6) {
                            delay(500L)
                            if (LocalAdbPortDetector.isPortOpen(LocalAdbManager.LOCAL_HOST, targetFixedPort, timeoutMs = 800)) {
                                LogManager.i(LogTags.ADB_CONNECTION, "ADB port fixed to $targetFixedPort via Root successfully")
                                return@runCatching "已通过 Root 固定端口为 $targetFixedPort"
                            }
                        }
                    }
                    LogManager.w(LogTags.ADB_CONNECTION, "Root fix port attempt failed or timed out; falling back to ADB loopback")
                }

                // 2. 现场执行最新端口探测，优先使用实时可连接的端口
                val resolvedPort = manager.detectActiveAdbPort(targetFixedPort = targetFixedPort)
                    ?: activePort
                    ?: throw IllegalStateException("未检测到活跃的无线调试端口，请先开启无线调试")

                // 发起连接前赋予无障碍确认凭证
                AdbAuthAccessibilityService.grantAuthPermit(15000L)

                val connectionManager = AdbConnectionManager.getInstance(context)
                val candidate =
                    ConnectionCandidate(
                        transport = ConnectionTransport.TCP,
                        host = LocalAdbManager.LOCAL_HOST,
                        port = resolvedPort,
                    )
                val connectionResult =
                    connectionManager.connectCandidate(
                        candidate = candidate,
                        forceReconnect = true,
                    )
                if (connectionResult.isFailure) {
                    throw connectionResult.exceptionOrNull()
                        ?: Exception("无法连接到当前调试端口 ${LocalAdbManager.LOCAL_HOST}:$resolvedPort")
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
                var portReady = LocalAdbPortDetector.isPortOpen(LocalAdbManager.LOCAL_HOST, targetFixedPort, timeoutMs = 1000)
                if (!portReady) {
                    delay(1000L)
                    portReady = LocalAdbPortDetector.isPortOpen(LocalAdbManager.LOCAL_HOST, targetFixedPort, timeoutMs = 1000)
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
}

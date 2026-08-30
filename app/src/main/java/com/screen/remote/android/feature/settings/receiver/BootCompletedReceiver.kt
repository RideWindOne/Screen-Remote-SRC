package com.screen.remote.android.feature.settings.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.screen.remote.android.core.common.LogTags
import com.screen.remote.android.core.common.manager.LogManager
import com.screen.remote.android.core.data.datastore.PreferencesManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * 开机自启动广播接收器
 *
 * 核心逻辑与约束：
 * 1. 监听 Intent.ACTION_BOOT_COMPLETED 广播。
 * 2. 检查配置项是否开启开机自启 (localAdbBootStart)。
 * 3. 校验网络：开机后的自启动必须连接 WiFi (NetworkCapabilities.TRANSPORT_WIFI)。未连接 WiFi 时不启动。
 * 4. 严格遵守约束：不支持重启手机自动开启无线调试。重启手机绝不自动启动 adbd 或开启无线调试，仅在满足 WiFi 条件下启动应用自身。
 */
class BootCompletedReceiver : BroadcastReceiver() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onReceive(
        context: Context,
        intent: Intent?,
    ) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED) {
            return
        }

        LogManager.i(LogTags.SETTINGS_VM, "BootCompletedReceiver triggered with action: $action")
        val pendingResult = goAsync()

        scope.launch {
            try {
                withTimeoutOrNull(10_000L) {
                    val preferencesManager = PreferencesManager(context.applicationContext)
                    val settings = preferencesManager.settingsFlow.first()

                    if (!settings.localAdbBootStart) {
                        LogManager.i(LogTags.SETTINGS_VM, "Boot auto-start is disabled in settings")
                        return@withTimeoutOrNull
                    }

                    // 检查 WiFi 连接状态
                    val connectivityManager =
                        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                    val activeNetwork = connectivityManager?.activeNetwork
                    val capabilities = connectivityManager?.getNetworkCapabilities(activeNetwork)
                    val isWifiConnected = capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true

                    if (!isWifiConnected) {
                        LogManager.i(LogTags.SETTINGS_VM, "Boot auto-start aborted: Device is not connected to WiFi")
                        return@withTimeoutOrNull
                    }

                    LogManager.i(LogTags.SETTINGS_VM, "Boot auto-start condition met (WiFi connected). Launching application...")
                    // 注意：按照需求规则，不支持重启手机自动开启无线调试，因此不调用 localAdbManager 开启调试
                    val launchIntent =
                        context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                        }

                    if (launchIntent != null) {
                        context.startActivity(launchIntent)
                        LogManager.i(LogTags.SETTINGS_VM, "Application launched successfully on boot")
                    } else {
                        LogManager.w(LogTags.SETTINGS_VM, "Could not obtain launch intent for package ${context.packageName}")
                    }
                }
            } catch (e: Exception) {
                LogManager.e(LogTags.SETTINGS_VM, "BootCompletedReceiver processing failed: ${e.message}", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

typealias BootReceiver = BootCompletedReceiver

package com.screen.remote.android.infrastructure.adb.local

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.screen.remote.android.core.common.LogTags
import com.screen.remote.android.core.common.manager.LogManager
import com.screen.remote.android.core.data.datastore.PreferencesManager
import com.screen.remote.android.core.data.repository.SessionRepository
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class LocalAdbAutoConfigurator(
    private val manager: LocalAdbManager,
    private val context: Context,
    private val managerScope: CoroutineScope,
) {

    private val connectivityManager by lazy {
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    }
    private var wifiNetworkCallback: ConnectivityManager.NetworkCallback? = null
    private val wifiCallbackLock = Any()
    private val isAutoConfiguringInProgress = AtomicBoolean(false)

    fun armWifiListenerIfNeeded(
        targetFixedPort: Int = LocalAdbManager.DEFAULT_LOCAL_PORT,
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

    suspend fun executeAutoConfigureFlow(
        targetFixedPort: Int = LocalAdbManager.DEFAULT_LOCAL_PORT,
        sessionRepository: SessionRepository? = null,
        isBootStart: Boolean = false,
    ): LocalAdbManager.AutoConfigureOutcome =
        withContext(Dispatchers.IO) {
            if (!isAutoConfiguringInProgress.compareAndSet(false, true)) {
                LogManager.d(LogTags.SETTINGS_VM, "executeAutoConfigureFlow skipped: auto-configuration already in progress")
                return@withContext LocalAdbManager.AutoConfigureOutcome.ALREADY_IN_PROGRESS
            }
            try {
                val preferencesManager = PreferencesManager(context)
                val settings = runCatching { preferencesManager.settingsFlow.first() }.getOrNull()
                val effectiveFixedPort = settings?.localAdbFixedPort ?: targetFixedPort
                val shouldKeepWifiListener = settings?.localAdbListenWifiState ?: false
                val effectiveUseRoot = settings?.localAdbUseRoot ?: false

                if (manager.hasWriteSecureSettingsPermission() || manager.isRootAvailable()) {
                    // 1. 根据用户在 App 中保存的期望配置，自动对齐开发者选项
                    if (settings?.localAdbDevSettingsEnabled == true && !manager.isDevelopmentSettingsEnabled()) {
                        manager.setDevelopmentSettingsEnabled(true)
                    }

                    // 2. 根据用户在 App 中保存的期望配置，自动对齐 USB 调试
                    if (settings?.localAdbUsbDebugEnabled == true && !manager.isAdbUsbEnabled()) {
                        manager.setAdbUsbEnabled(true)
                    }

                    if (isBootStart && !manager.isAdbWifiEnabled()) {
                        LogManager.i(LogTags.SETTINGS_VM, "Auto-configure skipped turning on wireless debugging on boot")
                        if (!manager.isAdbAuthTimeoutDisabled()) {
                            manager.setAdbAuthTimeoutDisabled(true)
                        }
                    } else {
                        val wasWifiEnabled = manager.isAdbWifiEnabled()
                        manager.ensureAdbWifiAndAuthTimeout().getOrThrow()
                        if (!wasWifiEnabled) {
                            delay(1200L) // 等待系统 adbd 启动
                        }
                    }
                }

                // 1. 若 effectiveFixedPort 已经就绪
                if (LocalAdbPortDetector.isPortOpen(LocalAdbManager.LOCAL_HOST, effectiveFixedPort, timeoutMs = 200)) {
                    LogManager.i(LogTags.SETTINGS_VM, "Local ADB port $effectiveFixedPort already listening and ready")
                    sessionRepository?.updateLocalSessionPort(effectiveFixedPort)
                    if (!shouldKeepWifiListener) {
                        disarmWifiListener()
                    }
                    return@withContext LocalAdbManager.AutoConfigureOutcome.SUCCESS
                }

                if (!manager.hasWriteSecureSettingsPermission() && !manager.isRootAvailable()) {
                    LogManager.w(LogTags.SETTINGS_VM, "Auto-configure skipped: missing WRITE_SECURE_SETTINGS or root")
                    return@withContext LocalAdbManager.AutoConfigureOutcome.FAILED
                }

                if (isBootStart && !manager.isAdbWifiEnabled()) {
                    return@withContext LocalAdbManager.AutoConfigureOutcome.FAILED
                }

                // 2. 探测当前无线调试端口
                val activePort = manager.detectActiveAdbPort(targetFixedPort = effectiveFixedPort)
                if (activePort == null) {
                    LogManager.w(LogTags.SETTINGS_VM, "Auto-configure: active wireless debugging port not detected yet")
                    return@withContext LocalAdbManager.AutoConfigureOutcome.FAILED
                }

                // 3. 若探测到的端口就是目标固定端口并且已连通，直接同步
                if (activePort == effectiveFixedPort && LocalAdbPortDetector.isPortOpen(LocalAdbManager.LOCAL_HOST, effectiveFixedPort, timeoutMs = 200)) {
                    sessionRepository?.updateLocalSessionPort(effectiveFixedPort)
                    if (!shouldKeepWifiListener) {
                        disarmWifiListener()
                    }
                    return@withContext LocalAdbManager.AutoConfigureOutcome.SUCCESS
                }

                // 4. 执行端口固定 (tcpip effectiveFixedPort)，传递用户 Root 选项
                val fixResult = manager.fixAdbPort(
                    activePort = activePort,
                    targetFixedPort = effectiveFixedPort,
                    useRoot = effectiveUseRoot,
                )
                if (fixResult.isSuccess && LocalAdbPortDetector.isPortOpen(LocalAdbManager.LOCAL_HOST, effectiveFixedPort, timeoutMs = 500)) {
                    LogManager.i(LogTags.SETTINGS_VM, "Auto-configure successfully fixed port to $effectiveFixedPort")
                    sessionRepository?.updateLocalSessionPort(effectiveFixedPort)
                    if (!shouldKeepWifiListener) {
                        disarmWifiListener()
                    }
                    return@withContext LocalAdbManager.AutoConfigureOutcome.SUCCESS
                } else {
                    LogManager.w(LogTags.SETTINGS_VM, "Auto-configure fix port attempt failed: ${fixResult.exceptionOrNull()?.message}")
                    return@withContext LocalAdbManager.AutoConfigureOutcome.FAILED
                }
            } catch (e: Exception) {
                LogManager.e(LogTags.SETTINGS_VM, "Auto-configure flow failed: ${e.message}", e)
                LocalAdbManager.AutoConfigureOutcome.FAILED
            } finally {
                isAutoConfiguringInProgress.set(false)
            }
        }

    suspend fun autoConfigure(
        fixedPort: Int = LocalAdbManager.DEFAULT_LOCAL_PORT,
        sessionRepository: SessionRepository? = null,
        isBootStart: Boolean = false,
    ): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (!manager.hasWriteSecureSettingsPermission() && !manager.isRootAvailable()) {
                    LogManager.w(LogTags.SETTINGS_VM, "Auto-configure skipped: missing WRITE_SECURE_SETTINGS or root")
                    return@runCatching
                }

                // 优先尝试直接执行配置流程
                val outcome = executeAutoConfigureFlow(fixedPort, sessionRepository, isBootStart = isBootStart)
                if (outcome == LocalAdbManager.AutoConfigureOutcome.FAILED && !isBootStart) {
                    // 若尚未成功（例如刚开机 WiFi 尚未连接就绪），动态挂载 WiFi 监听器，待 WiFi 可用时自动重试
                    armWifiListenerIfNeeded(fixedPort, sessionRepository)
                }
            }
        }
}

package com.screen.remote.android.infrastructure.adb.local

import android.content.Context
import com.screen.remote.android.core.common.LogTags
import com.screen.remote.android.core.common.manager.LogManager
import dadb.android.wireless.AdbMdnsDiscoverer
import java.net.InetSocketAddress
import java.net.Socket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal object LocalAdbPortDetector {

    fun isPortOpen(host: String, port: Int, timeoutMs: Int = 150): Boolean {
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
     * @param context Context 实例
     * @param targetFixedPort 目标固定端口，默认为 5555
     * @return 探测到的活跃端口号，若均未探测到则返回 null
     */
    @Suppress("DEPRECATION")
    suspend fun detectActiveAdbPort(
        context: Context,
        targetFixedPort: Int = LocalAdbManager.DEFAULT_LOCAL_PORT,
    ): Int? =
        withContext(Dispatchers.IO) {
            // 1. 优先快速探测目标固定端口
            if (isPortOpen(LocalAdbManager.LOCAL_HOST, targetFixedPort, timeoutMs = 150)) {
                LogManager.i(LogTags.SETTINGS_VM, "Detected active ADB on target fixed port $targetFixedPort")
                return@withContext targetFixedPort
            }

            // 若目标端口不是默认端口 5555，快速探测 5555
            if (targetFixedPort != LocalAdbManager.DEFAULT_LOCAL_PORT &&
                isPortOpen(LocalAdbManager.LOCAL_HOST, LocalAdbManager.DEFAULT_LOCAL_PORT, timeoutMs = 150)
            ) {
                LogManager.i(LogTags.SETTINGS_VM, "Detected active ADB on default port ${LocalAdbManager.DEFAULT_LOCAL_PORT}")
                return@withContext LocalAdbManager.DEFAULT_LOCAL_PORT
            }

            // 2. 检查系统属性 service.adb.tcp.port
            val sysPropPort =
                runCatching {
                    val clazz = Class.forName("android.os.SystemProperties")
                    val getMethod = clazz.getMethod("get", String::class.java)
                    val value = getMethod.invoke(null, "service.adb.tcp.port") as? String
                    value?.toIntOrNull()?.takeIf { it in 1..65535 }
                }.getOrNull()

            if (sysPropPort != null && sysPropPort != targetFixedPort && sysPropPort != LocalAdbManager.DEFAULT_LOCAL_PORT) {
                if (isPortOpen(LocalAdbManager.LOCAL_HOST, sysPropPort, timeoutMs = 150)) {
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

            if (tlsPropPort != null && tlsPropPort != targetFixedPort && tlsPropPort != LocalAdbManager.DEFAULT_LOCAL_PORT) {
                if (isPortOpen(LocalAdbManager.LOCAL_HOST, tlsPropPort, timeoutMs = 150)) {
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
}

package com.screen.remote.android.core.common.util

import android.content.Context
import android.net.wifi.WifiManager
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.Collections
import java.util.Locale

object NetworkUtils {

    /**
     * 获取设备当前的局域网 IPv4 地址。
     * 优先通过 NetworkInterface 枚举物理网卡（如 wlan0、eth0），备选通过 WifiManager.connectionInfo.ipAddress 解析。
     */
    @Suppress("DEPRECATION")
    fun getLocalIpAddress(context: Context): String? {
        try {
            val interfaces = Collections.list(NetworkInterface.getNetworkInterfaces())
            val preferredInterfaces = interfaces.filter { iface ->
                val name = iface.name.lowercase(Locale.US)
                name.startsWith("wlan") || name.startsWith("ap") || name.startsWith("eth")
            }
            val otherInterfaces = interfaces.filterNot { preferredInterfaces.contains(it) }
            for (iface in preferredInterfaces + otherInterfaces) {
                if (iface.isLoopback || !iface.isUp) continue
                val addrs = Collections.list(iface.inetAddresses)
                for (addr in addrs) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val hostAddress = addr.hostAddress
                        if (!hostAddress.isNullOrBlank() && hostAddress != "127.0.0.1") {
                            return hostAddress
                        }
                    }
                }
            }
        } catch (_: Throwable) {
            // Ignore and fallback
        }

        return try {
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            val ipInt = wifiManager?.connectionInfo?.ipAddress ?: 0
            if (ipInt != 0) {
                String.format(
                    Locale.US,
                    "%d.%d.%d.%d",
                    ipInt and 0xff,
                    ipInt shr 8 and 0xff,
                    ipInt shr 16 and 0xff,
                    ipInt shr 24 and 0xff
                )
            } else {
                null
            }
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * 获取当前连接的 WiFi 名称 (SSID)。
     */
    @Suppress("DEPRECATION")
    fun getWifiSsid(context: Context): String {
        return try {
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            val info = wifiManager?.connectionInfo
            val ssid = info?.ssid ?: ""
            val cleanSsid = if (ssid.startsWith("\"") && ssid.endsWith("\"") && ssid.length >= 2) {
                ssid.substring(1, ssid.length - 1)
            } else {
                ssid
            }
            if (cleanSsid.isBlank() || cleanSsid == "<unknown ssid>") {
                ""
            } else {
                cleanSsid
            }
        } catch (_: Throwable) {
            ""
        }
    }
}

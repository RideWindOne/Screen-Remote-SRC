package com.screen.remote.android.feature.session.ui

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.screen.remote.android.core.common.LogTags
import com.screen.remote.android.core.common.manager.LogManager
import com.screen.remote.android.core.data.repository.SessionData
import com.screen.remote.android.core.designsystem.component.AppDivider
import com.screen.remote.android.core.designsystem.component.SectionCard
import com.screen.remote.android.core.i18n.ManagementTexts
import dadb.helper.RemoteDeviceField
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import java.util.Locale

internal fun formatNetworkPropertyList(raw: String): String =
    raw
        .split(",")
        .map { it.trim() }
        .filter { value ->
            value.isNotBlank() &&
                value != "Unknown" &&
                value != "unknown" &&
                value != "N/A"
        }.distinct()
        .joinToString(separator = ", ")
internal fun parseSignalMetrics(raw: String): SignalMetrics {
    if (raw.isBlank()) {
        return SignalMetrics("", "", "")
    }

    fun extract(pattern: String): String =
        Regex(pattern, RegexOption.IGNORE_CASE)
            .find(raw)
            ?.groupValues
            ?.getOrNull(1)
            ?.takeUnless { it == "2147483647" }
            .orEmpty()

    val nrRsrp = extract("""ssRsrp\s*=\s*(-?\d+)""")
    val nrRsrq = extract("""ssRsrq\s*=\s*(-?\d+)""")
    val nrSinr = extract("""ssSinr\s*=\s*(-?\d+)""")
    if (nrRsrp.isNotBlank() || nrRsrq.isNotBlank() || nrSinr.isNotBlank()) {
        return SignalMetrics(
            rsrp = formatSignalMetric(nrRsrp, "dBm"),
            rsrq = formatSignalMetric(nrRsrq, "dB"),
            sinr = formatSinrMetric(nrSinr),
        )
    }

    return SignalMetrics(
        rsrp = formatSignalMetric(extract("""rsrp\s*=\s*(-?\d+)"""), "dBm"),
        rsrq = formatSignalMetric(extract("""rsrq\s*=\s*(-?\d+)"""), "dB"),
        sinr = formatSinrMetric(extract("""rssnr\s*=\s*(-?\d+)""")),
    )
}
internal fun parseCellularIdentityMetrics(raw: String): CellularIdentityMetrics {
    if (raw.isBlank()) {
        return CellularIdentityMetrics("", "", "")
    }

    fun extract(pattern: String): String =
        Regex(pattern, RegexOption.IGNORE_CASE)
            .find(raw)
            ?.groupValues
            ?.getOrNull(1)
            ?.trim()
            .orEmpty()

    return CellularIdentityMetrics(
        band =
            extract("""mBands\s*=\s*\[([^\]]+)\]""")
                .split(",")
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .joinToString(", "),
        pci = extract("""mPci\s*=\s*([*\d]+)"""),
        earfcn =
            extract("""mNrArfcn\s*=\s*([*\d]+)""")
                .ifBlank {
                    extract("""mEarfcn\s*=\s*([*\d]+)""")
                },
    )
}
internal fun parseWifiMetrics(raw: String): WifiMetrics {
    if (raw.isBlank()) {
        return WifiMetrics("", "", "", "")
    }

    fun extract(pattern: String): String =
        Regex(pattern, RegexOption.IGNORE_CASE)
            .find(raw)
            ?.groupValues
            ?.getOrNull(1)
            ?.trim()
            .orEmpty()

    val ssid =
        Regex("""SSID:\s*"?(.*?)(?:"?\s*,|\s+BSSID:|$)""", RegexOption.IGNORE_CASE)
            .find(raw)
            ?.groupValues
            ?.getOrNull(1)
            ?.trim()
            .orEmpty()

    return WifiMetrics(
        ssid =
            when {
                ssid.equals("<unknown ssid>", ignoreCase = true) -> ""
                ssid.equals("<none>", ignoreCase = true) -> ""
                ssid.equals("null", ignoreCase = true) -> ""
                else -> ssid
            },
        bssid = extract("""BSSID:\s*([^,]+)"""),
        frequency = extract("""Frequency:\s*([0-9]+)\s*MHz""").let { if (it.isNotBlank()) "$it MHz" else "" },
        linkSpeed = extract("""Link speed:\s*([0-9]+)\s*Mbps""").let { if (it.isNotBlank()) "$it Mbps" else "" },
    )
}
internal fun formatCarrierNames(raw: String): String =
    raw
        .split(",")
        .map { it.trim() }
        .filter { value ->
            value.isNotBlank() &&
                value != "unknown" &&
                value != "Unknown" &&
                value != "(unknown)"
        }.distinct()
        .joinToString(separator = ", ")
internal fun formatMobileBandSummary(
    networkType: String,
    band: String,
): String =
    when {
        band.isBlank() -> {
            ""
        }

        networkType.contains("NR", ignoreCase = true) -> {
            val normalized =
                band
                    .split(",")
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .joinToString(", ") { "n$it" }
            "$networkType $normalized"
        }

        band.startsWith("B", ignoreCase = true) -> {
            "$networkType $band".trim()
        }

        networkType.isBlank() -> {
            band
        }

        else -> {
            val normalized =
                band
                    .split(",")
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .joinToString(", ") { "B$it" }
            "$networkType $normalized"
        }
    }
internal fun formatWifiSummary(
    frequency: String,
    linkSpeed: String,
): String =
    listOf(frequency, linkSpeed)
        .filter { it.isNotBlank() }
        .joinToString(" / ")
internal fun parseIpv4Interfaces(raw: String): List<DeviceIpv4Interface> {
    val addresses = linkedSetOf<DeviceIpv4Interface>()
    val ipLinePattern =
        Regex("""^\d+:\s+([^:@\s]+)(?:@[^:\s]+)?\s+.*\binet\s+([0-9.]+)(?:\/\d+)?\b""")
    val ifconfigIpv4Pattern =
        Regex("""\binet(?:\s+addr:|\s+)([0-9.]+)\b""", RegexOption.IGNORE_CASE)
    var ifconfigInterface = ""

    raw.lineSequence().forEach { sourceLine ->
        val line = sourceLine.trimEnd()
        ipLinePattern.find(line.trim())?.let { match ->
            addresses += DeviceIpv4Interface(match.groupValues[1], match.groupValues[2])
            return@forEach
        }

        if (line.isNotBlank() && !sourceLine.first().isWhitespace()) {
            ifconfigInterface = line.substringBefore(':').substringBefore(' ').trim()
        }
        val address = ifconfigIpv4Pattern.find(line)?.groupValues?.getOrNull(1)
        if (ifconfigInterface.isNotBlank() && address != null) {
            addresses += DeviceIpv4Interface(ifconfigInterface, address)
        }
    }

    return addresses
        .asSequence()
        .filterNot { it.name == "lo" || it.address.startsWith("127.") }
        .sortedWith(
            compareBy<DeviceIpv4Interface> { networkInterfaceOrder(it.name) }
                .thenBy(DeviceIpv4Interface::name)
                .thenBy(DeviceIpv4Interface::address),
        ).toList()
}
internal fun parseDefaultGateway(raw: String): String {
    val route = raw.lineSequence().firstOrNull { it.trimStart().startsWith("default") }.orEmpty()
    val gateway = Regex("""\bvia\s+(\S+)""").find(route)?.groupValues?.getOrNull(1).orEmpty()
    val interfaceName = Regex("""\bdev\s+(\S+)""").find(route)?.groupValues?.getOrNull(1).orEmpty()
    val ipRouteValue =
        when {
            gateway.isNotBlank() && interfaceName.isNotBlank() -> "$gateway ($interfaceName)"
            gateway.isNotBlank() -> gateway
            interfaceName.isNotBlank() -> interfaceName
            else -> ""
        }
    if (ipRouteValue.isNotBlank()) return ipRouteValue

    val procRoute =
        raw.lineSequence()
            .map { it.trim().split(Regex("""\s+""")) }
            .firstOrNull { columns ->
                columns.size >= 4 &&
                    columns[1] == "00000000" &&
                    (columns[3].toIntOrNull(16)?.and(0x2) ?: 0) != 0
            } ?: return ""
    val procGateway = decodeLittleEndianIpv4(procRoute[2])
    return if (procGateway.isBlank()) procRoute[0] else "$procGateway (${procRoute[0]})"
}
internal fun decodeLittleEndianIpv4(hex: String): String {
    if (hex.length != 8) return ""
    val bytes = hex.chunked(2).map { it.toIntOrNull(16) ?: return "" }
    return bytes.asReversed().joinToString(".")
}
internal fun networkInterfaceOrder(name: String): Int =
    when {
        name.matches(Regex("""(?:wlan|wifi)\d+""", RegexOption.IGNORE_CASE)) -> 0
        name.matches(Regex("""(?:ap|softap|swlan)\d*""", RegexOption.IGNORE_CASE)) -> 1
        name.matches(Regex("""(?:rndis|usb)\d*""", RegexOption.IGNORE_CASE)) -> 2
        else -> 3
    }
internal fun formatSignalMetric(
    value: String,
    unit: String,
): String = value.takeIf { it.isNotBlank() }?.let { "$it $unit" }.orEmpty()
internal fun formatSinrMetric(value: String): String {
    val raw = value.toIntOrNull() ?: return ""
    val display =
        if (kotlin.math.abs(raw) >= 100) {
            String.format(Locale.US, "%.1f", raw / 10.0)
        } else {
            raw.toString()
        }
    return "$display dB"
}
internal fun parseAdbTcpPort(raw: String): Int? {
    val port = raw.trim().toIntOrNull() ?: return null
    return port.takeIf { it > 0 }
}

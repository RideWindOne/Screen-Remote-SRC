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

internal fun parseKeyValueBlock(text: String): Map<String, String> =
    text
        .lineSequence()
        .mapNotNull { line ->
            val parts = line.split(":", limit = 2)
            if (parts.size == 2) {
                parts[0].trim() to parts[1].trim()
            } else {
                null
            }
        }.toMap()
internal fun formatWmValue(
    raw: String,
    prefix: String,
): String =
    raw
        .removePrefix(prefix)
        .substringAfter(": ", missingDelimiterValue = raw.removePrefix(prefix))
        .trim()
internal fun parseResolution(resolution: String): Pair<Int, Int>? {
    val cleaned = resolution.substringAfterLast(": ", resolution).trim()
    val width = cleaned.substringBefore("x").trim().toIntOrNull() ?: return null
    val height = cleaned.substringAfter("x", "").trim().toIntOrNull() ?: return null
    return width to height
}
internal fun parseDensityDpi(dpi: String): Int? = dpi.substringAfterLast(": ", dpi).trim().toIntOrNull()
internal fun parsePhysicalDpiPair(raw: String): Pair<Double, Double>? {
    val equalsPattern = Regex("""xDpi\s*=\s*([0-9]+(?:\.[0-9]+)?)\D+yDpi\s*=\s*([0-9]+(?:\.[0-9]+)?)""")
    equalsPattern.find(raw)?.let { match ->
        val x = match.groupValues[1].toDoubleOrNull()
        val y = match.groupValues[2].toDoubleOrNull()
        if (x != null && y != null) return x to y
    }

    val tuplePattern = Regex("""\(([0-9]+(?:\.[0-9]+)?) x ([0-9]+(?:\.[0-9]+)?)\)\s*dpi""")
    tuplePattern.find(raw)?.let { match ->
        val x = match.groupValues[1].toDoubleOrNull()
        val y = match.groupValues[2].toDoubleOrNull()
        if (x != null && y != null) return x to y
    }

    return null
}
internal fun formatPpi(physicalDpiPair: Pair<Double, Double>?): String {
    val (xDpi, yDpi) = physicalDpiPair ?: return ""
    val average = (xDpi + yDpi) / 2.0
    return String.format(Locale.US, "%.0f PPI", average)
}
internal fun formatScreenSize(
    resolution: String,
    physicalDpiPair: Pair<Double, Double>?,
): String {
    val (width, height) = parseResolution(resolution) ?: return ""
    val (xDpi, yDpi) = physicalDpiPair ?: return ""
    if (xDpi <= 0.0 || yDpi <= 0.0) return ""
    val widthInches = width / xDpi
    val heightInches = height / yDpi
    val diagonalInches = kotlin.math.sqrt((widthInches * widthInches) + (heightInches * heightInches))
    return ManagementTexts.DeviceInfo.SCREEN_INCHES.format(diagonalInches)
}
internal fun formatRefreshRate(raw: String): String {
    val rate =
        Regex("""renderFrameRate\s*([0-9]+(?:\.[0-9]+)?)""", RegexOption.IGNORE_CASE)
            .find(raw)
            ?.groupValues
            ?.getOrNull(1)
            ?.toDoubleOrNull()
            ?: return ""

    return String.format(Locale.US, "%.0f Hz", rate)
}
internal fun formatSupportedRefreshRates(raw: String): String {
    val directRates =
        Regex("""supportedRefreshRates\s*\[([^\]]+)\]""", RegexOption.IGNORE_CASE)
            .find(raw)
            ?.groupValues
            ?.getOrNull(1)
            ?.split(",")
            ?.mapNotNull { it.trim().toDoubleOrNull() }
            ?.map { String.format(Locale.US, "%.0f", it) }
            ?.distinct()
            .orEmpty()

    if (directRates.isNotEmpty()) {
        return directRates.joinToString("/") + " Hz"
    }

    val modeRates =
        Regex("""fps=([0-9]+(?:\.[0-9]+)?)""", RegexOption.IGNORE_CASE)
            .findAll(raw)
            .mapNotNull { it.groupValues.getOrNull(1)?.toDoubleOrNull() }
            .map { String.format(Locale.US, "%.0f", it) }
            .distinct()
            .toList()

    return if (modeRates.isEmpty()) "" else modeRates.joinToString("/") + " Hz"
}
internal fun formatDisplaySummary(
    resolution: String,
    refreshRate: String,
): String =
    listOf(resolution, refreshRate)
        .filter { it.isNotBlank() }
        .joinToString(" / ")
internal fun formatScreenMetricsSummary(
    dpi: String,
    ppi: String,
    screenSize: String,
): String =
    listOf(formatDpiLabel(dpi), ppi, screenSize)
        .filter { it.isNotBlank() }
        .joinToString("/")
internal fun formatDpiLabel(raw: String): String =
    when {
        raw.isBlank() -> ""
        raw.contains("dpi", ignoreCase = true) -> raw
        else -> "$raw DPI"
    }
internal fun formatBatterySummary(
    health: String,
    voltage: String,
    current: String,
): String =
    listOf(voltage, current, health)
        .filter { it.isNotBlank() }
        .joinToString(" / ")
internal fun formatBatteryStatusSummary(
    status: String,
    level: String,
    temperature: String,
): String =
    listOf(level, status, temperature)
        .filter { it.isNotBlank() }
        .joinToString(" / ")
internal fun formatSocModel(
    socModel: String,
    board: String,
): String =
    socModel
        .ifBlank { board }
        .trim()
internal fun formatBasebandVersion(raw: String): String =
    raw
        .split(",")
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .distinct()
        .joinToString(" / ")
internal fun formatBatteryCycleCount(raw: String): String = raw.trim().takeIf { it.isNotBlank() && it != "0" } ?: ""
internal fun formatStorageSummary(dfLine: String): String {
    val parts = dfLine.trim().split(Regex("\\s+"))
    if (parts.size < 4) return ""
    val totalKb = parts.getOrNull(1)?.toLongOrNull() ?: return ""
    val availableKb = parts.getOrNull(3)?.toLongOrNull() ?: return ""
    val availableBytes = availableKb * 1024
    val totalBytes = totalKb * 1024
    return "${
        formatBytes(
            availableBytes,
        )
    } / ${formatBytes(totalBytes)}${formatAvailablePercent(availableBytes, totalBytes)}"
}
internal fun formatMemorySummary(
    available: String,
    total: String,
): String =
    when {
        available.isNotBlank() && total.isNotBlank() -> {
            val availableBytes = parseDisplayBytes(available)
            val totalBytes = parseDisplayBytes(total)
            "$available / $total${formatAvailablePercent(availableBytes, totalBytes)}"
        }

        available.isNotBlank() -> {
            available
        }

        else -> {
            total
        }
    }
internal fun formatAvailablePercent(
    availableBytes: Long?,
    totalBytes: Long?,
): String {
    if (availableBytes == null || totalBytes == null || totalBytes <= 0L) {
        return ""
    }

    val percent = (availableBytes.toDouble() / totalBytes.toDouble()) * 100.0
    return String.format(Locale.US, " (%.0f%%)", percent)
}
internal fun formatUptime(raw: String): String {
    val seconds = parseProcUptimeSeconds(raw) ?: return ""
    val days = seconds / 86_400
    val hours = (seconds % 86_400) / 3_600
    val minutes = (seconds % 3_600) / 60

    return when {
        days > 0 -> ManagementTexts.DeviceInfo.UPTIME_DAYS_HOURS.format(days, hours)
        hours > 0 -> ManagementTexts.DeviceInfo.UPTIME_HOURS_MINUTES.format(hours, minutes)
        else -> ManagementTexts.DeviceInfo.UPTIME_MINUTES.format(minutes)
    }
}
internal fun parseProcUptimeSeconds(raw: String): Long? =
    raw
        .substringBefore(" ")
        .trim()
        .toDoubleOrNull()
        ?.toLong()
internal fun formatMemValue(raw: String?): String {
    val kb = raw?.split(Regex("\\s+"))?.firstOrNull()?.toLongOrNull() ?: return ""
    return formatBytes(kb * 1024)
}
internal fun formatFileSize(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return String.format(Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024) return String.format(Locale.US, "%.2f MB", mb)
    val gb = mb / 1024.0
    return String.format(Locale.US, "%.2f G", gb)
}
internal fun mapBatteryStatus(raw: String?): String =
    when (raw) {
        "2" -> ManagementTexts.DeviceInfo.BATTERY_CHARGING.get()
        "3" -> ManagementTexts.DeviceInfo.BATTERY_DISCHARGING.get()
        "4" -> ManagementTexts.DeviceInfo.BATTERY_NOT_CHARGING.get()
        "5" -> ManagementTexts.DeviceInfo.BATTERY_FULL.get()
        else -> raw.orEmpty()
    }
internal fun mapBatteryHealth(raw: String?): String =
    when (raw) {
        "2" -> ManagementTexts.DeviceInfo.BATTERY_GOOD.get()
        "3" -> ManagementTexts.DeviceInfo.BATTERY_OVERHEAT.get()
        "4" -> ManagementTexts.DeviceInfo.BATTERY_DEAD.get()
        "5" -> ManagementTexts.DeviceInfo.BATTERY_OVER_VOLTAGE.get()
        "7" -> ManagementTexts.DeviceInfo.BATTERY_COLD.get()
        else -> raw.orEmpty()
    }
internal fun formatBatteryTemperature(raw: String): String {
    val temp = raw.toFloatOrNull() ?: return raw
    return String.format(Locale.US, "%.1f °C", temp / 10f)
}
internal fun formatCurrentNow(raw: String): String {
    val value = raw.toLongOrNull() ?: return raw
    val absolute = kotlin.math.abs(value).toDouble()
    val ma =
        when {
            absolute >= 1_000_000_000.0 -> absolute / 1_000_000.0
            absolute >= 10_000.0 -> absolute / 1000.0
            else -> absolute
        }
    return String.format(Locale.US, "%.0f mA", ma)
}
internal fun formatBatteryCurrent(
    dumpsysCurrentNow: String?,
    dumpsysCurrentAverage: String?,
    batteryCurrentNow: String,
    batteryCurrentAverage: String,
    sysfsCurrent: String,
): String {
    val dumpsysNowValue = dumpsysCurrentNow?.trim()?.toLongOrNull()
    if (dumpsysNowValue != null && dumpsysNowValue != 0L) {
        return formatCurrentNow(dumpsysNowValue.toString())
    }

    val dumpsysAverageValue = dumpsysCurrentAverage?.trim()?.toLongOrNull()
    if (dumpsysAverageValue != null && dumpsysAverageValue != 0L) {
        return formatCurrentNow(dumpsysAverageValue.toString())
    }

    val nowValue = batteryCurrentNow.trim().toLongOrNull()
    if (nowValue != null && nowValue != 0L) {
        return formatCurrentNow(nowValue.toString())
    }

    val averageValue = batteryCurrentAverage.trim().toLongOrNull()
    if (averageValue != null && averageValue != 0L) {
        return formatCurrentNow(averageValue.toString())
    }

    return formatCurrentNow(sysfsCurrent)
}
internal fun formatBatteryVoltage(
    dumpsysVoltage: String?,
    sysfsVoltageNow: String,
): String {
    val dumpsysValue = dumpsysVoltage?.toLongOrNull()
    if (dumpsysValue != null && dumpsysValue > 0) {
        return "$dumpsysValue mV"
    }

    val sysfsValue = sysfsVoltageNow.trim().toLongOrNull() ?: return dumpsysVoltage.orEmpty()
    if (sysfsValue <= 0) return dumpsysVoltage.orEmpty()

    val mv =
        if (sysfsValue >= 100_000) {
            sysfsValue / 1000.0
        } else {
            sysfsValue.toDouble()
        }
    return String.format(Locale.US, "%.0f mV", mv)
}
internal fun formatCpuSummary(
    cpuCountRaw: String,
    cpuFreqRaw: String,
): String {
    val count = cpuCountRaw.toIntOrNull()
    val freqKhz = cpuFreqRaw.toLongOrNull()
    val freqText =
        if (freqKhz != null && freqKhz > 0) {
            String.format(Locale.US, "%.2f GHz", freqKhz / 1_000_000.0)
        } else {
            ""
        }
    return when {
        count != null && freqText.isNotBlank() -> ManagementTexts.DeviceInfo.CPU_CORES_WITH_FREQUENCY.format(
            count,
            freqText
        )

        count != null -> ManagementTexts.DeviceInfo.CPU_CORES.format(count)
        else -> freqText
    }
}

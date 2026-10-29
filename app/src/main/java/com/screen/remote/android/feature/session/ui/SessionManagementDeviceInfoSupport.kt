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

internal data class SignalMetrics(
    val rsrp: String,
    val rsrq: String,
    val sinr: String,
)

internal data class CellularIdentityMetrics(
    val band: String,
    val pci: String,
    val earfcn: String,
)

internal data class WifiMetrics(
    val ssid: String,
    val bssid: String,
    val frequency: String,
    val linkSpeed: String,
)

internal suspend fun loadDeviceDashboardSnapshot(
    context: Context,
    sessionData: SessionData,
    preferCachedConnectionInfo: Boolean = false,
): DeviceDashboardSnapshot {
    val connection =
        SessionManagementAdbConnection.current() ?: return DeviceDashboardSnapshot.loading(sessionData).copy(
            isLoading = false,
            errorMessage = ManagementTexts.DeviceInfo.NO_CONNECTION_FOR_OVERVIEW.get(),
        )

    val helperResult =
        runCatching {
            val helperJar = ensureLocalDadbHelperJar(context)
            connection
                .loadDeviceSnapshotWithHelper(localHelperJar = helperJar)
                .getOrThrow()
        }.getOrElse { error ->
            return DeviceDashboardSnapshot.loading(sessionData).copy(
                isLoading = false,
                errorMessage = error.message ?: ManagementTexts.DeviceInfo.OVERVIEW_LOAD_FAILED.get(),
            )
        }
    val failedFields =
        buildMap {
            helperResult.fields.forEach { (field, result) ->
                if (result.error.isNotBlank()) put(field.wireName, result.error)
            }
            (RemoteDeviceField.entries - helperResult.fields.keys).forEach { field ->
                put(field.wireName, "Missing helper response")
            }
        }
    if (failedFields.isNotEmpty()) {
        LogManager.w(
            LogTags.ADB_CONNECTION,
            "Dashboard helper completed with ${failedFields.size} failed fields: ${
                failedFields.toSortedMap().entries.joinToString("; ") { (key, error) -> "$key=$error" }
            }",
        )
    }

    fun field(field: RemoteDeviceField): String = helperResult.fields[field]?.value?.trim().orEmpty()

    val cachedDeviceInfo = connection.deviceInfo
    val cachedPreflight = connection.getCachedCandidatePreflight().takeIf { preferCachedConnectionInfo }
    val cachedDisplayInfo = cachedPreflight?.displayInfo

    fun cachedValue(value: String): String? =
        value.takeIf { preferCachedConnectionInfo && it.isNotBlank() && !it.equals("Unknown", ignoreCase = true) }

    return runCatching {
        coroutineScope {
            val modelDeferred = async { cachedValue(cachedDeviceInfo.model) ?: field(RemoteDeviceField.Model) }
            val manufacturerDeferred =
                async { cachedValue(cachedDeviceInfo.manufacturer) ?: field(RemoteDeviceField.Manufacturer) }
            val socModelDeferred = async { field(RemoteDeviceField.SocModel) }
            val androidVersionDeferred =
                async { cachedValue(cachedDeviceInfo.androidVersion) ?: field(RemoteDeviceField.AndroidVersion) }
            val uptimeDeferred = async { field(RemoteDeviceField.Uptime) }
            val basebandDeferred = async { field(RemoteDeviceField.Baseband) }
            val productCodeNameDeferred = async { field(RemoteDeviceField.ProductCodeName) }
            val securityPatchDeferred = async { field(RemoteDeviceField.SecurityPatch) }
            val serialDeferred =
                async { cachedValue(cachedDeviceInfo.serialNumber) ?: field(RemoteDeviceField.Serial) }
            val resolutionDeferred =
                async {
                    cachedDisplayInfo?.let { "${it.currentWidth}x${it.currentHeight}" }
                        ?: field(RemoteDeviceField.Resolution)
                }
            val dpiDeferred =
                async {
                    cachedDisplayInfo?.currentDensityDpi?.toString()
                        ?: field(RemoteDeviceField.Density)
                }
            val displayMetricsDeferred = async { field(RemoteDeviceField.DisplayMetrics) }
            val displayRefreshDeferred = async { field(RemoteDeviceField.DisplayInfo) }
            val networkInterfacesDeferred = async { field(RemoteDeviceField.NetworkInterfaces) }
            val defaultRouteDeferred = async { field(RemoteDeviceField.DefaultRoute) }
            val mobileNetworkTypeDeferred = async { field(RemoteDeviceField.MobileNetworkType) }
            val carrierNamesDeferred = async { field(RemoteDeviceField.CarrierNames) }
            val signalStrengthDeferred = async { field(RemoteDeviceField.SignalStrength) }
            val cellIdentityDeferred = async { field(RemoteDeviceField.CellIdentity) }
            val wifiInfoDeferred = async { field(RemoteDeviceField.WifiInfo) }
            val memoryDeferred = async { field(RemoteDeviceField.Memory) }
            val dataDfDeferred = async { field(RemoteDeviceField.DataFilesystem) }
            val batteryCycleDeferred = async { field(RemoteDeviceField.BatteryCycle) }
            val batteryDeferred = async { field(RemoteDeviceField.Battery) }
            val voltageNowDeferred = async { field(RemoteDeviceField.VoltageNow) }
            val batteryCurrentNowDeferred = async { field(RemoteDeviceField.BatteryCurrentNow) }
            val batteryCurrentAverageDeferred = async { field(RemoteDeviceField.BatteryCurrentAverage) }
            val currentNowDeferred = async { field(RemoteDeviceField.SysfsCurrent) }
            val abiDeferred = async { field(RemoteDeviceField.Abi) }
            val boardDeferred = async { field(RemoteDeviceField.Board) }
            val fingerprintDeferred =
                async {
                    cachedPreflight?.buildFingerprint?.takeIf { it.isNotBlank() }
                        ?: field(RemoteDeviceField.Fingerprint)
                }
            val wirelessPortDeferred = async { field(RemoteDeviceField.WirelessPort) }
            val cpuCountDeferred = async { field(RemoteDeviceField.CpuCount) }
            val cpuFreqDeferred = async { field(RemoteDeviceField.CpuMaxFrequency) }

            val memoryMap = parseKeyValueBlock(memoryDeferred.await())
            val batteryMap = parseKeyValueBlock(batteryDeferred.await())
            val cpuCount = cpuCountDeferred.await()
            val cpuFreqKhz = cpuFreqDeferred.await()
            val resolutionValue = formatWmValue(resolutionDeferred.await(), "Physical size:")
            val dpiValue = formatWmValue(dpiDeferred.await(), "Physical density:")
            val densityDpi = parseDensityDpi(dpiValue)
            val physicalDpiPair =
                parsePhysicalDpiPair(displayMetricsDeferred.await())
                    ?: densityDpi?.let { it.toDouble() to it.toDouble() }
            val signalMetrics = parseSignalMetrics(signalStrengthDeferred.await())
            val cellIdentityMetrics = parseCellularIdentityMetrics(cellIdentityDeferred.await())
            val wifiMetrics = parseWifiMetrics(wifiInfoDeferred.await())

            DeviceDashboardSnapshot(
                isLoading = false,
                model = modelDeferred.await()
                    .ifBlank { sessionData.name.ifBlank { ManagementTexts.General.UNKNOWN_DEVICE.get() } },
                manufacturer = manufacturerDeferred.await(),
                socModel = formatSocModel(socModelDeferred.await(), boardDeferred.await()),
                androidVersion = androidVersionDeferred.await().ifBlank { "Android" },
                uptime = formatUptime(uptimeDeferred.await()),
                basebandVersion = formatBasebandVersion(basebandDeferred.await()),
                productCodeName = productCodeNameDeferred.await(),
                securityPatch = securityPatchDeferred.await(),
                serialNumber = serialDeferred.await(),
                connectionTypeLabel = if (sessionData.isUsbConnection()) "USB / OTG" else "WiFi / TCP",
                resolution = resolutionValue,
                dpi = dpiValue,
                ppi = formatPpi(physicalDpiPair),
                screenSize = formatScreenSize(resolutionValue, physicalDpiPair),
                refreshRate = formatRefreshRate(displayRefreshDeferred.await()),
                storageSummary = formatStorageSummary(dataDfDeferred.await()),
                memoryTotal = formatMemValue(memoryMap["MemTotal"]),
                memoryAvailable = formatMemValue(memoryMap["MemAvailable"]),
                batteryLevel = batteryMap["level"]?.let { "$it %" }.orEmpty(),
                batteryStatus = mapBatteryStatus(batteryMap["status"]),
                batteryHealth = mapBatteryHealth(batteryMap["health"]),
                voltage = formatBatteryVoltage(batteryMap["voltage"], voltageNowDeferred.await()),
                currentNow =
                    formatBatteryCurrent(
                        dumpsysCurrentNow = batteryMap["current now"],
                        dumpsysCurrentAverage = batteryMap["current average"],
                        batteryCurrentNow = batteryCurrentNowDeferred.await(),
                        batteryCurrentAverage = batteryCurrentAverageDeferred.await(),
                        sysfsCurrent = currentNowDeferred.await(),
                    ),
                temperature = batteryMap["temperature"]?.let { formatBatteryTemperature(it) }.orEmpty(),
                cpuSummary = formatCpuSummary(cpuCount, cpuFreqKhz),
                abi = abiDeferred.await(),
                board = boardDeferred.await(),
                fingerprint = fingerprintDeferred.await(),
                mobileNetworkType = formatNetworkPropertyList(mobileNetworkTypeDeferred.await()),
                carrierNames = formatCarrierNames(carrierNamesDeferred.await()),
                mobileBand = cellIdentityMetrics.band,
                mobilePci = cellIdentityMetrics.pci,
                mobileEarfcn = cellIdentityMetrics.earfcn,
                rsrp = signalMetrics.rsrp,
                rsrq = signalMetrics.rsrq,
                sinr = signalMetrics.sinr,
                wifiSsid = wifiMetrics.ssid,
                wifiBssid = wifiMetrics.bssid,
                ipv4Interfaces = parseIpv4Interfaces(networkInterfacesDeferred.await()),
                defaultGateway = parseDefaultGateway(defaultRouteDeferred.await()),
                wifiFrequency = wifiMetrics.frequency,
                wifiLinkSpeed = wifiMetrics.linkSpeed,
                supportedRefreshRates = formatSupportedRefreshRates(displayRefreshDeferred.await()),
                batteryCycleCount = formatBatteryCycleCount(batteryCycleDeferred.await()),
                wirelessDebugPort = parseAdbTcpPort(wirelessPortDeferred.await()),
            )
        }
    }.getOrElse { error ->
        DeviceDashboardSnapshot.loading(sessionData).copy(
            isLoading = false,
            errorMessage = error.message ?: ManagementTexts.DeviceInfo.OVERVIEW_LOAD_FAILED.get(),
        )
    }
}

@Composable
internal fun SessionManagementHomeSnapshot(snapshot: DeviceDashboardSnapshot) {
    if (snapshot.errorMessage != null) {
        SessionManagementNoteCard(
            title = ManagementTexts.DeviceInfo.COULDN_T_LOAD_DEVICE_INFO.get(),
            text = snapshot.errorMessage,
        )
        return
    }

    if (snapshot.isLoading) {
        SessionManagementHomeLoadingSkeleton()
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SessionManagementInfoGroup(
            title = ManagementTexts.DeviceInfo.SYSTEM_HARDWARE.get(),
            items =
                listOf(
                    ManagementTexts.DeviceInfo.BRAND_MODEL.get() to snapshot.brandModelLabel,
                    "SOC" to snapshot.socModel,
                    ManagementTexts.DeviceInfo.ANDROID_VERSION.get() to snapshot.androidVersionLabel,
                    ManagementTexts.DeviceInfo.UPTIME.get() to snapshot.uptime,
                    ManagementTexts.DeviceInfo.BASEBAND.get() to snapshot.basebandVersion,
                    ManagementTexts.DeviceInfo.PRODUCT_CODENAME.get() to snapshot.productCodeName,
                    ManagementTexts.DeviceInfo.SECURITY_PATCH.get() to snapshot.securityPatch,
                    ManagementTexts.DeviceInfo.SERIAL_NUMBER.get() to snapshot.serialNumber,
                    ManagementTexts.DeviceInfo.CPU.get() to snapshot.cpuSummary,
                    "ABI" to snapshot.abi,
                    ManagementTexts.DeviceInfo.BOARD.get() to snapshot.board,
                ),
        )

        SessionManagementInfoGroup(
            title = ManagementTexts.DeviceInfo.DISPLAY_POWER.get(),
            items =
                listOf(
                    ManagementTexts.DeviceInfo.DISPLAY.get() to formatDisplaySummary(
                        snapshot.resolution,
                        snapshot.refreshRate
                    ),
                    ManagementTexts.DeviceInfo.SCREEN.get() to formatScreenMetricsSummary(
                        snapshot.dpi,
                        snapshot.ppi,
                        snapshot.screenSize
                    ),
                    ManagementTexts.DeviceInfo.REFRESH_RATES.get() to snapshot.supportedRefreshRates,
                    ManagementTexts.DeviceInfo.BATTERY.get() to formatBatterySummary(
                        snapshot.batteryHealth,
                        snapshot.voltage,
                        snapshot.currentNow
                    ),
                    ManagementTexts.DeviceInfo.STATUS.get() to
                        formatBatteryStatusSummary(snapshot.batteryStatus, snapshot.batteryLevel, snapshot.temperature),
                    ManagementTexts.DeviceInfo.CYCLE_COUNT.get() to snapshot.batteryCycleCount,
                ),
        )

        SessionManagementInfoGroup(
            title = ManagementTexts.DeviceInfo.STORAGE_MEMORY.get(),
            items =
                listOf(
                    ManagementTexts.DeviceInfo.STORAGE.get() to snapshot.storageSummary,
                    ManagementTexts.DeviceInfo.MEMORY.get() to formatMemorySummary(
                        snapshot.memoryAvailable,
                        snapshot.memoryTotal
                    ),
                ),
        )

        SessionManagementInfoGroup(
            title = ManagementTexts.DeviceInfo.NETWORK.get(),
            items =
                listOf(
                    ManagementTexts.DeviceInfo.CELLULAR.get() to formatMobileBandSummary(
                        snapshot.mobileNetworkType,
                        snapshot.mobileBand
                    ),
                    ManagementTexts.DeviceInfo.CARRIER.get() to snapshot.carrierNames,
                    "PCI" to snapshot.mobilePci,
                    "EARFCN" to snapshot.mobileEarfcn,
                    "RSRP" to snapshot.rsrp,
                    "RSRQ" to snapshot.rsrq,
                    "SINR" to snapshot.sinr,
                    ManagementTexts.DeviceInfo.WI_FI_SSID.get() to snapshot.wifiSsid,
                    ManagementTexts.DeviceInfo.WI_FI_INFO.get() to formatWifiSummary(
                        snapshot.wifiFrequency,
                        snapshot.wifiLinkSpeed
                    ),
                    "BSSID" to snapshot.wifiBssid,
                ) +
                    snapshot.ipv4Interfaces.map { networkInterfaceLabel(it.name) to it.address } +
                    listOf(ManagementTexts.DeviceInfo.DEFAULT_GATEWAY.get() to snapshot.defaultGateway),
        )

        if (snapshot.fingerprint.isNotBlank()) {
            SessionManagementInfoGroup(
                title = ManagementTexts.DeviceInfo.SYSTEM_IDENTITY.get(),
                items = listOf("Fingerprint" to snapshot.fingerprint),
            )
        }
    }
}

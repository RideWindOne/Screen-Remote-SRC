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

internal fun networkInterfaceLabel(name: String): String =
    when {
        name.matches(Regex("""(?:wlan|wifi)\d+""", RegexOption.IGNORE_CASE)) ->
            ManagementTexts.DeviceInfo.WI_FI_IP.get()

        name.matches(Regex("""(?:ap|softap|swlan)\d*""", RegexOption.IGNORE_CASE)) ->
            ManagementTexts.DeviceInfo.HOTSPOT_IP.get()

        name.matches(Regex("""(?:rndis|usb)\d*""", RegexOption.IGNORE_CASE)) ->
            ManagementTexts.DeviceInfo.USB_TETHERING_IP.get()

        else -> ManagementTexts.DeviceInfo.INTERFACE_IP.get()
    }

@Composable
internal fun SessionManagementHomeLoadingSkeleton() {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SessionManagementInfoLoadingGroup(
            title = ManagementTexts.DeviceInfo.SYSTEM_HARDWARE.get(),
            labels =
                listOf(
                    ManagementTexts.DeviceInfo.BRAND_MODEL.get(),
                    "SOC",
                    ManagementTexts.DeviceInfo.ANDROID_VERSION.get(),
                    ManagementTexts.DeviceInfo.UPTIME.get(),
                    ManagementTexts.DeviceInfo.BASEBAND.get(),
                    ManagementTexts.DeviceInfo.PRODUCT_CODENAME.get(),
                    ManagementTexts.DeviceInfo.SECURITY_PATCH.get(),
                    ManagementTexts.DeviceInfo.SERIAL_NUMBER.get(),
                    ManagementTexts.DeviceInfo.CPU.get(),
                    "ABI",
                    ManagementTexts.DeviceInfo.BOARD.get(),
                ),
        )
        SessionManagementInfoLoadingGroup(
            title = ManagementTexts.DeviceInfo.DISPLAY_POWER.get(),
            labels = listOf(
                ManagementTexts.DeviceInfo.DISPLAY.get(),
                ManagementTexts.DeviceInfo.SCREEN.get(),
                ManagementTexts.DeviceInfo.REFRESH_RATES.get(),
                ManagementTexts.DeviceInfo.BATTERY.get(),
                ManagementTexts.DeviceInfo.STATUS.get(),
                ManagementTexts.DeviceInfo.CYCLE_COUNT.get(),
            ),
        )
        SessionManagementInfoLoadingGroup(
            title = ManagementTexts.DeviceInfo.STORAGE_MEMORY.get(),
            labels = listOf(ManagementTexts.DeviceInfo.STORAGE.get(), ManagementTexts.DeviceInfo.MEMORY.get()),
        )
        SessionManagementInfoLoadingGroup(
            title = ManagementTexts.DeviceInfo.NETWORK.get(),
            labels =
                listOf(
                    ManagementTexts.DeviceInfo.CELLULAR.get(),
                    ManagementTexts.DeviceInfo.CARRIER.get(),
                    "PCI",
                    "EARFCN",
                    "RSRP",
                    "RSRQ",
                    "SINR",
                    ManagementTexts.DeviceInfo.WI_FI_SSID.get(),
                    ManagementTexts.DeviceInfo.WIFI_INFO_SECTION.get(),
                    "BSSID",
                    ManagementTexts.DeviceInfo.NETWORK_INTERFACE_IP.get(),
                    ManagementTexts.DeviceInfo.DEFAULT_GATEWAY.get(),
                ),
        )
    }
}

@Composable
internal fun SessionManagementInfoLoadingGroup(
    title: String,
    labels: List<String>,
) {
    SectionCard(
        title = title,
        elevation = 0.dp,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            labels.forEachIndexed { index, label ->
                SessionManagementInfoPlaceholderRow(label = label)
                if (index != labels.lastIndex) {
                    AppDivider(modifier = Modifier.padding(start = 104.dp))
                }
            }
        }
    }
}

@Composable
internal fun SessionManagementInfoGroup(
    title: String,
    items: List<Pair<String, String>>,
) {
    val visibleItems = items.filter { it.second.isNotBlank() }
    if (visibleItems.isEmpty()) {
        return
    }

    SectionCard(
        title = title,
        elevation = 0.dp,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            visibleItems.forEachIndexed { index, (label, value) ->
                SessionManagementInfoRow(
                    label = label,
                    value = value,
                    valueMaxLines = 1,
                )
                if (index != visibleItems.lastIndex) {
                    AppDivider(modifier = Modifier.padding(start = 104.dp))
                }
            }
        }
    }
}

package com.screen.remote.android.feature.session.ui.component

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.screen.remote.android.core.common.AppColors
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.screen.remote.android.app.deeplink.NewSessionPrefill
import com.screen.remote.android.core.common.AppDimens
import com.screen.remote.android.core.common.AppTextSizes
import com.screen.remote.android.core.common.PlaceholderTexts
import com.screen.remote.android.core.common.constants.IosDesignTokens
import com.screen.remote.android.core.common.constants.NetworkConstants
import com.screen.remote.android.core.common.constants.ScrcpyConstants
import com.screen.remote.android.core.common.util.DeviceTransportSerial
import com.screen.remote.android.core.common.util.formatHostPort
import com.screen.remote.android.core.common.util.resolveLocalDisplaySpec
import com.screen.remote.android.core.data.repository.SessionData
import com.screen.remote.android.core.designsystem.component.AppDivider
import com.screen.remote.android.core.designsystem.component.DialogContainer
import com.screen.remote.android.core.designsystem.component.DialogHeader
import com.screen.remote.android.core.designsystem.component.DialogHeaderSpacer
import com.screen.remote.android.core.designsystem.component.DialogPage
import com.screen.remote.android.core.designsystem.component.GroupSelectorDialog
import com.screen.remote.android.core.designsystem.component.HelpIcon
import com.screen.remote.android.core.designsystem.component.IOSStyledDropdownMenu
import com.screen.remote.android.core.designsystem.component.IOSStyledDropdownMenuItem
import com.screen.remote.android.core.designsystem.component.SectionTitle
import com.screen.remote.android.core.domain.model.CodecMediaType
import com.screen.remote.android.core.domain.model.ConnectionCandidate
import com.screen.remote.android.core.domain.model.ConnectionTransport
import com.screen.remote.android.core.domain.model.DeviceGroup
import com.screen.remote.android.core.domain.model.ScrcpyTunnelMode
import com.screen.remote.android.core.domain.model.ScreenRotationPolicy
import com.screen.remote.android.core.domain.model.parseSessionAddressCandidate
import com.screen.remote.android.core.domain.model.parseTcpHostPort
import com.screen.remote.android.core.domain.model.toAddressEndpoint
import com.screen.remote.android.core.i18n.AdbTexts
import com.screen.remote.android.core.i18n.CodecTexts
import com.screen.remote.android.core.i18n.CommonTexts
import com.screen.remote.android.core.i18n.SessionTexts
import com.screen.remote.android.feature.codec.component.EncoderSelectionDialog
import com.screen.remote.android.feature.codec.component.EncoderType
import com.screen.remote.android.feature.codec.ui.AudioCodecSelectorScreen
import com.screen.remote.android.feature.codec.ui.VideoCodecSelectorScreen
import com.screen.remote.android.feature.codec.util.CodecUtils
import com.screen.remote.android.feature.device.ui.component.UsbDeviceSelectionDialog
import com.screen.remote.android.feature.session.ui.ConnectionLatencyTestPage
import com.screen.remote.android.feature.session.ui.SessionManagementCenteredDialog
import com.screen.remote.android.feature.session.ui.SessionManagementControlHeight
import com.screen.remote.android.feature.session.ui.SessionManagementSearchField
import com.screen.remote.android.feature.session.ui.quoteShellArg
import com.screen.remote.android.infrastructure.adb.connection.AdbConnectionManager
import com.screen.remote.android.infrastructure.adb.mdns.MdnsDiscoveredConnectService
import com.screen.remote.android.infrastructure.adb.mdns.MdnsDiscoveredTcpService
import com.screen.remote.android.infrastructure.adb.mdns.MdnsSessionDiscoveryManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt



@Composable
internal fun PrimarySessionAddressCard(
    state: SessionAddressDialogState,
    mdnsConnectServices: List<MdnsDiscoveredConnectService>,
    mdnsConnectLoading: Boolean,
    onUsbDeviceClick: () -> Unit,
    mdnsTcpServices: List<MdnsDiscoveredTcpService>,
    mdnsTcpLoading: Boolean,
    onTcpDevicesClick: () -> Unit,
) {
    MiuixCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = AppDimens.cardCornerRadius,
    ) {
        SessionAddressCardHeader(title = SessionTexts.LABEL_PRIMARY_ENDPOINT.get())
        AppDivider()
        PrimarySessionAddressEditor(
            state = state,
            mdnsConnectServices = mdnsConnectServices,
            mdnsConnectLoading = mdnsConnectLoading,
            onUsbDeviceClick = onUsbDeviceClick,
            mdnsTcpServices = mdnsTcpServices,
            mdnsTcpLoading = mdnsTcpLoading,
            onTcpDevicesClick = onTcpDevicesClick,
        )
    }
}

@Composable
internal fun SessionAddressDeviceTypeDropdownRow(state: SessionAddressDialogState) {
    LabeledDropdownRow(
        label = SessionTexts.LABEL_DEVICE_TYPE.get(), trailingText = state.deviceType.displayText(),
        onClick = {
            if (!state.isLocalDevice) {
                state.showDeviceTypeMenu = true
            }
        },
        helpText = SessionTexts.HELP_DEVICE_TYPE.get(),
    ) {
        IOSStyledDropdownMenu(
            expanded = state.showDeviceTypeMenu,
            onDismissRequest = {
                state.showDeviceTypeMenu = false
            },
            offset = DpOffset(0.dp, AppDimens.listItemHeight), alignment = Alignment.TopEnd,
        ) {
            SessionDeviceType.entries.forEach { type ->
                IOSStyledDropdownMenuItem(
                    text = type.displayText(),
                    onClick = {
                        state.showDeviceTypeMenu = false
                        state.selectDeviceType(type)
                    },
                )
            }
        }
    }
}
@Composable
internal fun PrimarySessionAddressEditor(
    state: SessionAddressDialogState,
    mdnsConnectServices: List<MdnsDiscoveredConnectService>,
    mdnsConnectLoading: Boolean,
    onUsbDeviceClick: () -> Unit,
    mdnsTcpServices: List<MdnsDiscoveredTcpService>,
    mdnsTcpLoading: Boolean,
    onTcpDevicesClick: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SessionAddressDeviceTypeDropdownRow(state)
        AppDivider()
        when (state.deviceType) {
            SessionDeviceType.USB -> {
                LabeledTextField(
                    label = AdbTexts.USB_SERIAL_NUMBER.get(), value = state.usbSerialNumber,
                    onValueChange = {
                        state.usbSerialNumber = normalizeUsbAddress(it)
                    },
                    placeholder = "10AEAG2YZS0020P", helpText = SessionTexts.HELP_USB_SERIAL.get(),
                )
                AppDivider()
                CompactClickableRow(
                    text = AdbTexts.USB_SELECT_DEVICE.get(),
                    trailingText = state.usbSerialNumber.ifBlank {
                        AdbTexts.USB_NO_DEVICE_SELECTED.get()
                    },
                    onClick = onUsbDeviceClick, showArrow = true, helpText = SessionTexts.HELP_USB_SERIAL.get(),
                )
            }

            SessionDeviceType.MDNS -> {
                LabeledTextField(
                    label = SessionTexts.LABEL_MDNS_SERVICE.get(), value = state.host,
                    onValueChange = {
                        state.host = normalizeMdnsAddress(it)
                        state.port = "0"
                    },
                    placeholder = "R5CW730QLKB", helpText = SessionTexts.HELP_MDNS_SERVICE.get(),
                )
                AppDivider()
                CompactClickableRow(
                    text = SessionTexts.MDNS_CONNECT_SERVICES.get(),
                    trailingText = when {
                        mdnsConnectServices.isNotEmpty() -> "${mdnsConnectServices.size}"
                        mdnsConnectLoading -> SessionTexts.MDNS_CONNECT_SCANNING.get()
                        else -> SessionTexts.MDNS_CONNECT_EMPTY.get()
                    },
                    onClick = {
                        state.showMdnsServiceDialog = true
                    },
                    showArrow = true, helpText = SessionTexts.HELP_MDNS_SERVICE.get(),
                )
            }

            SessionDeviceType.TCP -> {
                LabeledTextField(
                    label = SessionTexts.LABEL_HOST.get(),
                    value = if (state.isLocalDevice) "127.0.0.1" else state.host,
                    onValueChange = {
                        if (!state.isLocalDevice) {
                            state.host = it
                        }
                    },
                    placeholder = PlaceholderTexts.HOST,
                    helpText = SessionTexts.HELP_HOST.get(),
                )
                AppDivider()
                LabeledTextField(
                    label = SessionTexts.LABEL_PORT.get(),
                    value = state.port,
                    onValueChange = {
                        state.port = it
                    },
                    placeholder = PlaceholderTexts.PORT,
                    keyboardType = KeyboardType.Number,
                    helpText = SessionTexts.HELP_PORT.get(),
                )
                AppDivider()
                CompactClickableRow(
                    text = SessionTexts.MDNS_CONNECT_SERVICES.get(),
                    trailingText = when {
                        mdnsTcpServices.isNotEmpty() -> "${mdnsTcpServices.size}"
                        mdnsTcpLoading -> SessionTexts.MDNS_CONNECT_SCANNING.get()
                        else -> SessionTexts.MDNS_CONNECT_EMPTY.get()
                    },
                    onClick = onTcpDevicesClick, showArrow = true, helpText = SessionTexts.HELP_TCP_DISCOVERY.get(),
                )
            }
        }
    }
}

@Composable
internal fun BackupEndpointsEditor(
    state: SessionAddressDialogState,
    mdnsConnectServices: List<MdnsDiscoveredConnectService>,
    mdnsConnectLoading: Boolean,
    mdnsTcpServices: List<MdnsDiscoveredTcpService>,
    mdnsTcpLoading: Boolean,
    onTcpDevicesClick: (Int) -> Unit,
) {
    if (state.backupAddresses.isEmpty()) {
        Text(
            text = SessionTexts.HELP_CONNECTION_ENDPOINTS.get(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
        )
        return
    }
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        state.backupAddresses.forEachIndexed { index, address ->
            SessionAddressItemEditor(
                address = address,
                mdnsConnectServices = mdnsConnectServices,
                mdnsConnectLoading = mdnsConnectLoading,
                mdnsTcpServices = mdnsTcpServices,
                mdnsTcpLoading = mdnsTcpLoading,
                onRemove = {
                    state.removeBackupEndpoint(index)
                },
                onUsbDeviceClick = {
                    state.selectedBackupUsbAddressIndex = index
                },
                onMdnsServicesClick = {
                    state.selectedBackupMdnsAddressIndex = index
                },
                onTcpDevicesClick = {
                    onTcpDevicesClick(index)
                },
            )
        }
    }
}

@Composable
internal fun SessionAddressItemEditor(
    address: EditableSessionAddress,
    mdnsConnectServices: List<MdnsDiscoveredConnectService>,
    mdnsConnectLoading: Boolean,
    mdnsTcpServices: List<MdnsDiscoveredTcpService>,
    mdnsTcpLoading: Boolean,
    onRemove: () -> Unit,
    onUsbDeviceClick: () -> Unit,
    onMdnsServicesClick: () -> Unit,
    onTcpDevicesClick: () -> Unit,
) {
    MiuixCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = AppDimens.cardCornerRadius,
    ) {
        SessionAddressCardHeader(title = SessionTexts.LABEL_BACKUP_ENDPOINT.get()) {
            IconButton(onClick = onRemove) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = SessionTexts.ACTION_REMOVE_ENDPOINT.get(),
                    tint = AppColors.warning,
                )
            }
        }
        AppDivider()
        EditableAddressTypeDropdownRow(address)
        AppDivider()
        when (address.type) {
            SessionDeviceType.TCP -> {
                LabeledTextField(
                    label = SessionTexts.LABEL_HOST.get(), value = address.host,
                    onValueChange = {
                        address.host = it
                    },
                    placeholder = PlaceholderTexts.HOST, helpText = SessionTexts.HELP_HOST.get(),
                )
                AppDivider()
                LabeledTextField(
                    label = SessionTexts.LABEL_PORT.get(),
                    value = address.port,
                    onValueChange = {
                        address.port = it
                    },
                    placeholder = PlaceholderTexts.PORT,
                    keyboardType = KeyboardType.Number,
                    helpText = SessionTexts.HELP_PORT.get(),
                )
                AppDivider()
                CompactClickableRow(
                    text = SessionTexts.MDNS_CONNECT_SERVICES.get(),
                    trailingText = when {
                        mdnsTcpServices.isNotEmpty() -> "${mdnsTcpServices.size}"
                        mdnsTcpLoading -> SessionTexts.MDNS_CONNECT_SCANNING.get()
                        else -> SessionTexts.MDNS_CONNECT_EMPTY.get()
                    },
                    onClick = onTcpDevicesClick, showArrow = true, helpText = SessionTexts.HELP_TCP_DISCOVERY.get(),
                )
            }

            SessionDeviceType.USB -> {
                LabeledTextField(
                    label = AdbTexts.USB_SERIAL_NUMBER.get(), value = address.host,
                    onValueChange = {
                        address.host = normalizeUsbAddress(it)
                    },
                    placeholder = "10AEAG2YZS0020P", helpText = SessionTexts.HELP_USB_SERIAL.get(),
                )
                AppDivider()
                CompactClickableRow(
                    text = AdbTexts.USB_SELECT_DEVICE.get(),
                    trailingText = address.host.ifBlank {
                        AdbTexts.USB_NO_DEVICE_SELECTED.get()
                    },
                    onClick = onUsbDeviceClick, showArrow = true, helpText = SessionTexts.HELP_USB_SERIAL.get(),
                )
            }

            SessionDeviceType.MDNS -> {
                LabeledTextField(
                    label = SessionTexts.LABEL_MDNS_SERVICE.get(), value = address.host,
                    onValueChange = {
                        address.host = normalizeMdnsAddress(it)
                    },
                    placeholder = "R5CW730QLKB", helpText = SessionTexts.HELP_MDNS_SERVICE.get(),
                )
                AppDivider()
                CompactClickableRow(
                    text = SessionTexts.MDNS_CONNECT_SERVICES.get(),
                    trailingText = when {
                        mdnsConnectServices.isNotEmpty() -> "${mdnsConnectServices.size}"
                        mdnsConnectLoading -> SessionTexts.MDNS_CONNECT_SCANNING.get()
                        else -> SessionTexts.MDNS_CONNECT_EMPTY.get()
                    },
                    onClick = onMdnsServicesClick, showArrow = true, helpText = SessionTexts.HELP_MDNS_SERVICE.get(),
                )
            }
        }
    }
}

@Composable
internal fun SessionAddressCardHeader(title: String, trailingContent: (@Composable () -> Unit)? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(AppDimens.listItemHeight)
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        if (trailingContent != null) {
            trailingContent()
        }
    }
}

@Composable
internal fun EditableAddressTypeDropdownRow(address: EditableSessionAddress) {
    LabeledDropdownRow(
        label = SessionTexts.LABEL_DEVICE_TYPE.get(), trailingText = address.type.displayText(),
        onClick = {
            address.showTypeMenu = true
        },
        helpText = SessionTexts.HELP_DEVICE_TYPE.get(),
    ) {
        IOSStyledDropdownMenu(
            expanded = address.showTypeMenu,
            onDismissRequest = {
                address.showTypeMenu = false
            },
            offset = DpOffset(0.dp, AppDimens.listItemHeight), alignment = Alignment.TopEnd,
        ) {
            SessionDeviceType.entries.forEach { type ->
                IOSStyledDropdownMenuItem(
                    text = type.displayText(),
                    onClick = {
                        address.showTypeMenu = false
                        address.selectType(type)
                    },
                )
            }
        }
    }
}

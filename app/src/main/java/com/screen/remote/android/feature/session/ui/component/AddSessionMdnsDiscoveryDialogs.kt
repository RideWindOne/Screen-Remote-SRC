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
internal fun rememberMdnsSessionDiscoveryManager(): MdnsSessionDiscoveryManager {
    val manager = remember {
        MdnsSessionDiscoveryManager.get()
    }
    DisposableEffect(manager) {
        val lease = manager.acquireInteractiveDiscovery()
        onDispose {
            lease.close()
        }
    }
    return manager
}

@Composable
internal fun SessionAddressUsbDeviceSelectionOverlay(state: SessionAddressDialogState) {
    if (!state.showUsbDeviceDialog) {
        return
    }
    UsbDeviceSelectionDialog(
        currentSerialNumber = state.usbSerialNumber,
        onDeviceSelected = { serialNumber, _ ->
            state.usbSerialNumber = normalizeUsbAddress(serialNumber)
            state.selectDeviceType(SessionDeviceType.USB)
            state.host = ""
            state.showUsbDeviceDialog = false
        },
        onDismiss = {
            state.showUsbDeviceDialog = false
        },
    )
}

@Composable
internal fun BackupAddressUsbDeviceSelectionOverlay(state: SessionAddressDialogState) {
    val selectedIndex = state.selectedBackupUsbAddressIndex ?: return
    val address = state.backupAddresses.getOrNull(selectedIndex) ?: return
    UsbDeviceSelectionDialog(
        currentSerialNumber = address.host,
        onDeviceSelected = { serialNumber, _ ->
            address.selectType(SessionDeviceType.USB)
            address.host = normalizeUsbAddress(serialNumber)
            state.selectedBackupUsbAddressIndex = null
        },
        onDismiss = {
            state.selectedBackupUsbAddressIndex = null
        },
    )
}

@Composable
internal fun SessionAddressMdnsServiceSelectionOverlay(
    state: SessionAddressDialogState,
    services: List<MdnsDiscoveredConnectService>,
    loading: Boolean,
) {
    if (!state.showMdnsServiceDialog) {
        return
    }
    MdnsDeviceSelectionDialog(
        services = services, loading = loading, selectedDeviceSerial = state.host,
        onSelected = { service ->
            state.deviceType = SessionDeviceType.MDNS
            state.host = service.deviceSerial
            state.port = "0"
            state.showMdnsServiceDialog = false
        },
        onDismiss = {
            state.showMdnsServiceDialog = false
        },
    )
}

@Composable
internal fun BackupAddressMdnsServiceSelectionOverlay(
    state: SessionAddressDialogState,
    services: List<MdnsDiscoveredConnectService>,
    loading: Boolean,
) {
    val selectedIndex = state.selectedBackupMdnsAddressIndex ?: return
    val address = state.backupAddresses.getOrNull(selectedIndex) ?: return
    MdnsDeviceSelectionDialog(
        services = services, loading = loading, selectedDeviceSerial = address.host,
        onSelected = { service ->
            address.selectType(SessionDeviceType.MDNS)
            address.host = service.deviceSerial
            state.selectedBackupMdnsAddressIndex = null
        },
        onDismiss = {
            state.selectedBackupMdnsAddressIndex = null
        },
    )
}

@Composable
internal fun MdnsServiceSelectionOverlay(
    state: SessionDialogState,
    services: List<MdnsDiscoveredConnectService>,
    loading: Boolean,
) {
    if (!state.showMdnsServiceDialog) {
        return
    }
    MdnsDeviceSelectionDialog(
        services = services, loading = loading, selectedDeviceSerial = state.host,
        onSelected = { service ->
            state.selectMdnsService(serviceName = service.deviceSerial, displayName = service.name)
            state.showMdnsServiceDialog = false
        },
        onDismiss = {
            state.showMdnsServiceDialog = false
        },
    )
}

@Composable
internal fun MdnsDeviceSelectionDialog(
    services: List<MdnsDiscoveredConnectService>,
    loading: Boolean,
    selectedDeviceSerial: String,
    onSelected: (MdnsDiscoveredConnectService) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnBackPress = true, dismissOnClickOutside = true),
    ) {
        DialogContainer {
            DialogHeader(
                title = SessionTexts.MDNS_CONNECT_SERVICES.get(),
                onDismiss = onDismiss,
                showBackButton = false,
                leftButtonText = CommonTexts.BUTTON_CLOSE.get(),
                centerTitleInWindow = true,
            )
            DialogHeaderSpacer()
            MdnsServiceListContent(
                services = services, loading = loading, selectedDeviceSerial = selectedDeviceSerial,
                onSelected = { service ->
                    onSelected(service)
                    if (service.requiresPairingPrompt()) {
                        Toast.makeText(context, SessionTexts.MDNS_PAIRING_REQUIRED.get(), Toast.LENGTH_SHORT).show()
                    }
                },
            )
        }
    }
}

@Composable
internal fun MdnsServiceListContent(
    services: List<MdnsDiscoveredConnectService>,
    loading: Boolean,
    selectedDeviceSerial: String,
    onSelected: (MdnsDiscoveredConnectService) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = AppDimens.paddingStandard,
                end = AppDimens.paddingStandard,
                bottom = AppDimens.paddingStandard,
            ),
    ) {
        if (services.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp), contentAlignment = Alignment.Center
            ) {
                if (loading) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text(
                            text = SessionTexts.MDNS_CONNECT_SCANNING.get(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = AppTextSizes.body,
                            modifier = Modifier.padding(start = 10.dp),
                        )
                    }
                } else {
                    Text(
                        text = SessionTexts.MDNS_CONNECT_EMPTY.get(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = AppTextSizes.body,
                    )
                }
            }
        } else {
            val selectedServiceIndex =
                selectedMdnsServiceIndex(services = services, selectedDeviceSerial = selectedDeviceSerial)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 300.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                services.forEachIndexed { index, service ->
                    MdnsServiceItem(
                        service = service, isSelected = index == selectedServiceIndex,
                        onClick = {
                            onSelected(service)
                        },
                    )
                }
            }
        }
    }
}

internal fun selectedMdnsServiceIndex(
    services: List<MdnsDiscoveredConnectService>,
    selectedDeviceSerial: String,
): Int {
    val normalizedSerial = normalizeMdnsAddress(selectedDeviceSerial)
    if (normalizedSerial.isBlank()) {
        return -1
    }
    val matchingIndexes = services.indices.filter { index ->
        services[index].deviceSerial.equals(normalizedSerial, ignoreCase = true)
    }
    return matchingIndexes.firstOrNull { index ->
        !services[index].requiresPairing
    } ?: matchingIndexes.firstOrNull() ?: -1
}

internal fun MdnsDiscoveredConnectService.requiresPairingPrompt(): Boolean = requiresPairing

@Composable
internal fun MdnsServiceItem(service: MdnsDiscoveredConnectService, isSelected: Boolean, onClick: () -> Unit) {
    MiuixCard(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(enabled = !service.confirming) {
                    onClick()
                },
        cornerRadius = AppDimens.cardCornerRadius,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp), verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = service.name,
                fontSize = AppTextSizes.body,
                maxLines = 1,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 4.dp, end = 12.dp),
            )
            Text(
                text = if (service.confirming) {
                    SessionTexts.MDNS_DEVICE_CONFIRMING.get()
                } else if (service.requiresPairing) {
                    SessionTexts.MDNS_DEVICE_UNPAIRED.get()
                } else if (service.previouslyPaired) {
                    AdbTexts.PAIRING_DISCOVERY_RECORDED.get()
                } else {
                    AdbTexts.PAIRING_DISCOVERY_DISCOVERED.get()
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (service.requiresPairing && !service.confirming) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.padding(end = 8.dp),
            )
            if (isSelected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

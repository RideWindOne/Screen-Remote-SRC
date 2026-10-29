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


internal class EditableSessionAddress(
    type: SessionDeviceType = SessionDeviceType.TCP,
    host: String = "",
    port: String = "5555",
) {
    var type by mutableStateOf(type)
    var host by mutableStateOf(host)
    var port by mutableStateOf(port)
    var showTypeMenu by mutableStateOf(false)
    fun selectType(nextType: SessionDeviceType) {
        type = nextType
        when (nextType) {
            SessionDeviceType.USB -> port = "0"
            SessionDeviceType.MDNS -> port = "0"
            SessionDeviceType.TCP -> if (port.isBlank() || port == "0") port = "5555"
        }
    }

    fun toEndpoint(): String? {
        val normalizedHost = when (type) {
            SessionDeviceType.USB -> DeviceTransportSerial.stripUsbPrefix(host)
            SessionDeviceType.MDNS -> DeviceTransportSerial.mdnsDeviceSerial(host)
            SessionDeviceType.TCP -> parseTcpHostPort(host.trim())?.host ?: DeviceTransportSerial.stripTcpPrefix(host)
        }
        if (normalizedHost.isBlank()) {
            return null
        }
        return when (type) {
            SessionDeviceType.USB -> ConnectionCandidate(
                ConnectionTransport.USB, normalizedHost, port = 0
            ).toAddressEndpoint()

            SessionDeviceType.MDNS -> ConnectionCandidate(
                ConnectionTransport.MDNS, normalizedHost, 0
            ).toAddressEndpoint()

            SessionDeviceType.TCP -> {
                val parsed = parseTcpHostPort(host.trim())
                val fallbackPort = parsed?.port ?: port.trim().toIntOrNull() ?: NetworkConstants.DEFAULT_ADB_PORT_INT
                ConnectionCandidate(ConnectionTransport.TCP, normalizedHost, fallbackPort).toAddressEndpoint()
            }
        }
    }

    companion object {
        fun from(endpoint: String): EditableSessionAddress {
            val value = endpoint.trim()
            val candidate = parseSessionAddressCandidate(value)
            return when {
                candidate != null -> EditableSessionAddress(
                    type = when (candidate.transport) {
                        ConnectionTransport.USB -> SessionDeviceType.USB
                        ConnectionTransport.MDNS -> SessionDeviceType.MDNS
                        ConnectionTransport.TCP -> SessionDeviceType.TCP
                    },
                    host = candidate.host, port = candidate.port.coerceAtLeast(0).toString(),
                )

                else -> {
                    val parsed = parseTcpHostPort(value)
                    EditableSessionAddress(
                        type = SessionDeviceType.TCP,
                        host = parsed?.host ?: DeviceTransportSerial.stripTcpPrefix(value),
                        port = parsed?.port?.toString() ?: "5555",
                    )
                }
            }
        }
    }
}
internal class SessionAddressDialogState(source: SessionDialogState) {
    val isLocalDevice: Boolean = source.isLocalDevice
    var deviceType by mutableStateOf(source.deviceType)
    var host by mutableStateOf(if (source.isLocalDevice) "127.0.0.1" else source.host)
    var port by mutableStateOf(source.port)
    var usbSerialNumber by mutableStateOf(source.usbSerialNumber)
    var backupAddresses by mutableStateOf(
        source.backupEndpoints.map {
            EditableSessionAddress.from(it)
        })
    var showDeviceTypeMenu by mutableStateOf(false)
    var showUsbDeviceDialog by mutableStateOf(false)
    var showMdnsServiceDialog by mutableStateOf(false)
    var showTcpServiceDialog by mutableStateOf(false)
    var selectedBackupUsbAddressIndex by mutableStateOf<Int?>(null)
    var selectedBackupMdnsAddressIndex by mutableStateOf<Int?>(null)
    var selectedBackupTcpAddressIndex by mutableStateOf<Int?>(null)
    fun selectDeviceType(type: SessionDeviceType) {
        if (isLocalDevice) return
        deviceType = type
        when (type) {
            SessionDeviceType.USB -> port = "0"
            SessionDeviceType.MDNS -> port = "0"
            SessionDeviceType.TCP -> {
                if (port.isBlank() || port == "0") {
                    port = "5555"
                }
            }
        }
    }

    fun addBackupEndpoint() {
        backupAddresses = backupAddresses + EditableSessionAddress()
    }

    fun removeBackupEndpoint(index: Int) {
        backupAddresses = backupAddresses.filterIndexed { itemIndex, _ -> itemIndex != index }
        selectedBackupUsbAddressIndex = selectedBackupUsbAddressIndex.adjustAfterRemoving(index)
        selectedBackupMdnsAddressIndex = selectedBackupMdnsAddressIndex.adjustAfterRemoving(index)
        selectedBackupTcpAddressIndex = selectedBackupTcpAddressIndex.adjustAfterRemoving(index)
    }

    fun applyTo(target: SessionDialogState) {
        target.deviceType = if (isLocalDevice) SessionDeviceType.TCP else deviceType
        target.host = if (isLocalDevice) "127.0.0.1" else host
        target.port = port
        target.updateUsbSerialNumber(usbSerialNumber)
        if (deviceType == SessionDeviceType.MDNS && !isLocalDevice) {
            target.updateMdnsServiceName(host)
        }
        target.backupEndpoints = backupAddresses.mapNotNull {
            it.toEndpoint()
        }
    }
}
internal fun Int?.adjustAfterRemoving(removedIndex: Int): Int? = when {
    this == null -> null
    this == removedIndex -> null
    this > removedIndex -> this - 1
    else -> this
}
internal fun SessionDeviceType.displayText(): String = when (this) {
    SessionDeviceType.TCP -> SessionTexts.DEVICE_TYPE_TCP.get()
    SessionDeviceType.USB -> SessionTexts.DEVICE_TYPE_USB.get()
    SessionDeviceType.MDNS -> SessionTexts.DEVICE_TYPE_MDNS.get()
}

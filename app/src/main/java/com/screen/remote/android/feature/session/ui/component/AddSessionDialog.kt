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

internal val SessionDialogSectionShape = RoundedCornerShape(12.dp)

@Composable
fun AddSessionDialog(
    sessionData: SessionData? = null,
    initialPrefill: NewSessionPrefill = NewSessionPrefill(),
    availableGroups: List<DeviceGroup>,
    onDismiss: () -> Unit,
    onConfirm: (SessionData) -> Unit,
) {
    val state = remember(sessionData, initialPrefill) {
        SessionDialogState(sessionData, initialPrefill)
    }
    val remoteAppCache = remember(state) {
        RemoteLaunchableAppCache()
    }
    val mdnsManager = rememberMdnsSessionDiscoveryManager()
    val mdnsState by mdnsManager.state.collectAsState()
    AddSessionDialogContent(
        state = state, isEditMode = sessionData != null, availableGroups = availableGroups, onDismiss = onDismiss,
        onConnectionLatencyTest = {
            state.showConnectionLatencyTest = true
        },
        onConfirm = {
            onConfirm(state.toSessionData(sessionData?.id))
            onDismiss()
        },
    )
    AddSessionDialogOverlays(
        state = state,
        sessionId = sessionData?.id,
        availableGroups = availableGroups,
        mdnsConnectServices = mdnsState.connectServices,
        mdnsTcpServices = mdnsState.tcpServices,
        mdnsConnectLoading = mdnsState.loading,
        mdnsTcpLoading = mdnsState.refreshing && mdnsState.tcpServices.isEmpty(),
        remoteAppCache = remoteAppCache,
    )
    if (state.showConnectionLatencyTest && sessionData != null) {
        ConnectionLatencyTestPage(
            sessionData = state.toSessionData(sessionData.id),
            onBack = {
                state.showConnectionLatencyTest = false
            },
        )
    }
}

@Composable
internal fun AddSessionDialogContent(
    state: SessionDialogState,
    isEditMode: Boolean,
    availableGroups: List<DeviceGroup>,
    onDismiss: () -> Unit,
    onConnectionLatencyTest: () -> Unit,
    onConfirm: () -> Unit,
) {
    val context = LocalContext.current
    DialogPage(
        title = if (isEditMode) {
            SessionTexts.SESSION_EDIT.get()
        } else {
            SessionTexts.SESSION_ADD.get()
        },
        onDismiss = onDismiss,
        leftButtonText = SessionTexts.SESSION_CANCEL.get(),
        rightButtonText = SessionTexts.SESSION_SAVE.get(),
        onRightButtonClick = {
            if (state.validate()) {
                if (isVideoCodecSelectionCompatible(state) && isAudioCodecSelectionCompatible(state)) {
                    onConfirm()
                } else {
                    showCodecProtocolMismatch(context)
                }
            }
        },
        enableScroll = true,
        scrollContentTopPadding = IosDesignTokens.dialogCompactHeaderSpacerHeight,
        scrollContentBottomPadding = IosDesignTokens.dialogCompactBottomSpacerHeight,
        verticalSpacing = 8.dp,
    ) {
        RemoteDeviceSection(
            state = state, availableGroups = availableGroups,
            onGroupSelectorClick = {
                state.showGroupSelector = true
            },
            onConnectionLatencyTest = onConnectionLatencyTest, showConnectionLatencyTest = isEditMode,
        )
        ConnectionOptionsSection(state)
        VideoConfigSection(state)
        PatternLockConfigSection(state)
        AudioConfigSection(state)
        OtherOptionsSection(state)
        VirtualDisplaySection(state)
        if (!state.config.newDisplayEnabled) {
            StartAppSection(state)
        }
    }
}
@Composable
internal fun SessionDialogSection(title: String, content: @Composable () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionTitle(title)
        MiuixCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = AppDimens.cardCornerRadius,
        ) { content() }
    }
}

@Composable
internal fun PatternLockConfigSection(state: SessionDialogState) {
    SessionDialogSection(title = "图案密码配置") {
        VerticalOptionPicker(
            label = "循环检测间隔（毫秒）",
            value = state.patternLockPollInterval,
            presets = listOf(
                "100ms" to "100",
                "200ms" to "200",
                "300ms" to "300",
                "500ms" to "500",
                "1000ms" to "1000",
            ),
            customEnabled = true,
            emptyCustomFallback = "200",
            onValueChange = {
                state.patternLockPollInterval = it
            },
            helpText = "图案密码界面循环检测的时间间隔，值越小检测越快但消耗更多资源",
        )
    }
}

@Composable
internal fun RemoteDeviceSection(
    state: SessionDialogState,
    availableGroups: List<DeviceGroup>,
    onGroupSelectorClick: () -> Unit,
    onConnectionLatencyTest: () -> Unit,
    showConnectionLatencyTest: Boolean,
) {
    SessionDialogSection(title = SessionTexts.SECTION_REMOTE_DEVICE.get()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            LabeledTextField(
                label = SessionTexts.LABEL_SESSION_NAME.get(),
                value = state.sessionName,
                onValueChange = {
                    state.sessionName = it
                },
                placeholder = SessionTexts.PLACEHOLDER_SESSION_NAME.get(),
                helpText = SessionTexts.HELP_SESSION_NAME.get(),
            )
            AppDivider()
            CompactClickableRow(
                text = SessionTexts.LABEL_SESSION_ADDRESS.get(), trailingText = state.sessionAddressPreview(),
                onClick = {
                    state.showSessionAddressDialog = true
                },
                helpText = SessionTexts.HELP_CONNECTION_ENDPOINTS.get(), showArrow = true,
            )
            AppDivider()
            CompactClickableRow(
                text = SessionTexts.GROUP_SELECT.get(),
                trailingText = formatGroupDisplay(state.selectedGroupIds, availableGroups),
                onClick = onGroupSelectorClick,
                helpText = SessionTexts.HELP_SELECT_GROUP.get(),
                showArrow = true,
            )
            if (showConnectionLatencyTest) {
                AppDivider()
                CompactClickableRow(
                    text = SessionTexts.LATENCY_TEST_ENTRY.get(),
                    trailingText = "10 × 10",
                    onClick = onConnectionLatencyTest,
                    helpText = SessionTexts.LATENCY_TEST_HELP.get(),
                    showArrow = true,
                )
            }
        }
    }
}

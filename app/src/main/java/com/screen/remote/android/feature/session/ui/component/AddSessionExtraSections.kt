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
import androidx.compose.ui.focus.onFocusChanged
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
internal fun ConnectionOptionsSection(state: SessionDialogState) {
    SessionDialogSection(title = SessionTexts.SECTION_CONNECTION_OPTIONS.get()) {
        CompactSwitchRow(
            text = SessionTexts.SWITCH_COMPATIBILITY_MODE.get(),
            checked = state.config.compatibilityMode,
            onCheckedChange = state::updateCompatibilityMode,
            helpText = SessionTexts.HELP_COMPATIBILITY_MODE.get(),
        )
        AppDivider()
        CompactSwitchRow(
            text = SessionTexts.SWITCH_GAME_MODE.get(),
            checked = state.config.gameMode,
            onCheckedChange = state::updateGameMode,
            helpText = SessionTexts.HELP_GAME_MODE.get(),
            enabled = !state.config.compatibilityMode,
        )
        AppDivider()
        CompactSwitchRow(
            text = SessionTexts.SWITCH_FULL_SCREEN.get(),
            checked = state.config.useFullScreen && !state.config.gameMode,
            onCheckedChange = { enabled ->
                state.updateConfig {
                    copy(useFullScreen = enabled)
                }
            },
            helpText = if (state.config.compatibilityMode) {
                SessionTexts.HELP_COMPATIBILITY_REQUIRES_SCRCPY.get()
            } else if (state.config.gameMode) {
                SessionTexts.HELP_GAME_MODE_FULL_SCREEN_DISABLED.get()
            } else {
                SessionTexts.HELP_USE_FULL_SCREEN.get()
            },
            enabled = !state.config.gameMode && !state.config.compatibilityMode,
        )
        AppDivider()
        CompactSwitchRow(
            text = SessionTexts.SWITCH_SHOW_FLOATING_BALL.get(), checked = state.config.showFloatingBall,
            onCheckedChange = { enabled -> state.updateConfig { copy(showFloatingBall = enabled) } },
            helpText = SessionTexts.HELP_SHOW_FLOATING_BALL.get(),
        )
        AppDivider()
        CompactSwitchRow(
            text = SessionTexts.SWITCH_ENABLE_HARDWARE_DECODING.get(), checked = state.config.enableHardwareDecoding,
            onCheckedChange = { enabled ->
                state.updateConfig {
                    copy(enableHardwareDecoding = enabled)
                }
            },
            helpText = if (state.config.compatibilityMode) {
                SessionTexts.HELP_COMPATIBILITY_REQUIRES_SCRCPY.get()
            } else {
                SessionTexts.HELP_ENABLE_HARDWARE_DECODING.get()
            },
            enabled = !state.config.compatibilityMode,
        )

        AppDivider()

        CompactSegmentedChoiceRow(
            text = SessionTexts.LABEL_SCREEN_ROTATION.get(),
            choices = listOf(
                ScreenRotationPolicy.NONE to SessionTexts.OPTION_ROTATION_NONE.get(),
                ScreenRotationPolicy.LOCAL to SessionTexts.OPTION_ROTATION_LOCAL.get(),
                ScreenRotationPolicy.TARGET to SessionTexts.OPTION_ROTATION_TARGET.get(),
            ),
            selectedChoice = state.config.screenRotationPolicy,
            onChoiceChange = { policy ->
                state.updateConfig {
                    copy(screenRotationPolicy = policy)
                }
            },
            helpText = SessionTexts.HELP_FOLLOW_ORIENTATION.get(),
        )

        AppDivider()

        LabeledTextField(
            label = SessionTexts.LABEL_SHELL_PASSWORD.get(),
            helpText = SessionTexts.HELP_SHELL_PASSWORD.get(),
            value = state.config.shellPassword,
            onValueChange = { value -> state.updateConfig { copy(shellPassword = value) } },
            placeholder = SessionTexts.PLACEHOLDER_SHELL_PASSWORD.get(),
            keyboardType = KeyboardType.Password,
            trailingContent = if (state.config.shellPassword.isNotEmpty()) {
                {
                    IconButton(
                        onClick = { state.updateConfig { copy(shellPassword = "") } },
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = SessionTexts.ACTION_CLEAR_SHELL_PASSWORD.get(),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            } else {
                null
            },
        )

        AppDivider()

        CompactSwitchRow(
            text = SessionTexts.SWITCH_USE_ADB_FORWARD.get(),
            checked = state.config.tunnelMode == ScrcpyTunnelMode.ADB_FORWARD,
            onCheckedChange = { enabled ->
                state.updateConfig {
                    copy(
                        tunnelMode = if (enabled) ScrcpyTunnelMode.ADB_FORWARD
                        else ScrcpyTunnelMode.DIRECT_ADB
                    )
                }
            },
            helpText = SessionTexts.HELP_USE_ADB_FORWARD.get(),
            enabled = !state.config.compatibilityMode,
        )
    }
}
@Composable
internal fun OtherOptionsSection(state: SessionDialogState) {
    SessionDialogSection(title = SessionTexts.SECTION_OTHER_OPTIONS.get()) {
        CompactSwitchRow(
            text = SessionTexts.SWITCH_CLIPBOARD_SYNC.get(), checked = state.config.clipboardSync,
            onCheckedChange = { enabled ->
                state.updateConfig {
                    copy(clipboardSync = enabled)
                }
            },
            helpText = SessionTexts.HELP_CLIPBOARD_SYNC.get(),
        )
        AppDivider()
        CompactSwitchRow(
            text = SessionTexts.SWITCH_TURN_SCREEN_OFF.get(), checked = state.config.turnScreenOff,
            onCheckedChange = { enabled ->
                state.updateConfig {
                    copy(turnScreenOff = enabled)
                }
            },
            helpText = if (state.config.compatibilityMode) {
                SessionTexts.HELP_COMPATIBILITY_REQUIRES_SCRCPY.get()
            } else {
                SessionTexts.HELP_TURN_SCREEN_OFF.get()
            },
            enabled = !state.config.compatibilityMode,
        )
        AppDivider()
        CompactSwitchRow(
            text = SessionTexts.SWITCH_POWER_OFF_ON_CLOSE.get(),
            checked = state.config.powerOffOnClose && state.config.cleanupOnDisconnect,
            onCheckedChange = { enabled ->
                state.updateConfig {
                    copy(powerOffOnClose = enabled)
                }
            },
            helpText = SessionTexts.HELP_POWER_OFF_ON_CLOSE.get(),
            enabled = state.config.cleanupOnDisconnect && !state.config.compatibilityMode,
        )
        AppDivider()
        CompactSwitchRow(
            text = SessionTexts.SWITCH_CLEANUP_ON_DISCONNECT.get(), checked = state.config.cleanupOnDisconnect,
            onCheckedChange = { cleanupEnabled ->
                state.updateConfig {
                    copy(
                        cleanupOnDisconnect = cleanupEnabled,
                        powerOffOnClose = powerOffOnClose && cleanupEnabled,
                        stayAwake = stayAwake && cleanupEnabled,
                    )
                }
            },
            helpText = SessionTexts.HELP_CLEANUP_ON_DISCONNECT.get(), enabled = !state.config.compatibilityMode,
        )
        AppDivider()
        CompactSwitchRow(
            text = SessionTexts.SWITCH_KEEP_DEVICE_AWAKE.get(), checked = state.config.keepDeviceAwake,
            onCheckedChange = { enabled ->
                state.updateConfig {
                    copy(keepDeviceAwake = enabled)
                }
            },
            helpText = SessionTexts.HELP_KEEP_DEVICE_AWAKE.get(),
        )
        AppDivider()
        CompactSwitchRow(
            text = SessionTexts.SWITCH_STAY_AWAKE.get(),
            checked = state.config.stayAwake && state.config.cleanupOnDisconnect,
            onCheckedChange = { enabled ->
                state.updateConfig {
                    copy(stayAwake = enabled)
                }
            },
            helpText = SessionTexts.HELP_STAY_AWAKE.get(),
            enabled = state.config.cleanupOnDisconnect && !state.config.compatibilityMode,
        )
        AppDivider()
        CompactSwitchRow(
            text = SessionTexts.SWITCH_IGNORE_VIDEO_ENCODER_CONSTRAINTS.get(),
            checked = state.config.ignoreVideoEncoderConstraints,
            onCheckedChange = { enabled ->
                state.updateConfig {
                    copy(ignoreVideoEncoderConstraints = enabled)
                }
            },
            helpText = SessionTexts.HELP_IGNORE_VIDEO_ENCODER_CONSTRAINTS.get(),
            enabled = !state.config.compatibilityMode,
        )
    }
}

@Composable
internal fun VirtualDisplaySection(state: SessionDialogState) {
    val context = LocalContext.current
    SessionDialogSection(title = SessionTexts.SECTION_VIRTUAL_DISPLAY.get()) {
        CompactSwitchRow(
            text = SessionTexts.SWITCH_NEW_DISPLAY.get(), checked = state.config.newDisplayEnabled,
            onCheckedChange = { enabled ->
                state.updateConfig {
                    copy(newDisplayEnabled = enabled)
                }
            },
            helpText = if (state.config.compatibilityMode) {
                SessionTexts.HELP_COMPATIBILITY_REQUIRES_SCRCPY.get()
            } else {
                SessionTexts.HELP_NEW_DISPLAY.get()
            },
            enabled = !state.config.compatibilityMode,
        )
        if (state.config.newDisplayEnabled) {
            AppDivider()
            StartAppFields(state)
            AppDivider()
            CompactSwitchRow(
                text = SessionTexts.SWITCH_VIRTUAL_DISPLAY_SYSTEM_DECORATIONS.get(),
                checked = state.config.virtualDisplaySystemDecorations,
                onCheckedChange = { enabled ->
                    state.updateConfig {
                        copy(virtualDisplaySystemDecorations = enabled)
                    }
                },
                helpText = SessionTexts.HELP_VIRTUAL_DISPLAY_SYSTEM_DECORATIONS.get(),
            )
            AppDivider()
            CompactSwitchRow(
                text = SessionTexts.SWITCH_PRESERVE_VIRTUAL_DISPLAY_CONTENT.get(),
                checked = state.config.preserveVirtualDisplayContent,
                onCheckedChange = { enabled ->
                    state.updateConfig {
                        copy(preserveVirtualDisplayContent = enabled)
                    }
                },
                helpText = SessionTexts.HELP_PRESERVE_VIRTUAL_DISPLAY_CONTENT.get(),
            )
            AppDivider()
            LabeledRow(label = SessionTexts.LABEL_NEW_DISPLAY_SIZE.get()) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    InlineDisplayMetricField(
                        value = state.newDisplayWidth,
                        onValueChange = {
                            state.newDisplayWidth = it.filter(Char::isDigit)
                        },
                        placeholder = SessionTexts.LABEL_NEW_DISPLAY_WIDTH.get(), modifier = Modifier.weight(1f),
                    )
                    Text("×", modifier = Modifier.padding(horizontal = 3.dp))
                    InlineDisplayMetricField(
                        value = state.newDisplayHeight,
                        onValueChange = {
                            state.newDisplayHeight = it.filter(Char::isDigit)
                        },
                        placeholder = SessionTexts.LABEL_NEW_DISPLAY_HEIGHT.get(), modifier = Modifier.weight(1f),
                    )
                    Text("×", modifier = Modifier.padding(horizontal = 3.dp))
                    InlineDisplayMetricField(
                        value = state.newDisplayDpi,
                        onValueChange = {
                            state.newDisplayDpi = it.filter(Char::isDigit)
                        },
                        placeholder = SessionTexts.LABEL_NEW_DISPLAY_DPI.get(), modifier = Modifier.weight(0.8f),
                    )
                    IconButton(
                        onClick = {
                            state.newDisplayWidth = ""
                            state.newDisplayHeight = ""
                            state.newDisplayDpi = ""
                        },
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = SessionTexts.ACTION_CLEAR_NEW_DISPLAY_SIZE.get(),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(2.dp))
                    IconButton(
                        onClick = {
                            val display = context.resolveLocalDisplaySpec()
                            state.newDisplayWidth = display.width.toString()
                            state.newDisplayHeight = display.height.toString()
                            state.newDisplayDpi = display.densityDpi.takeIf {
                                it > 0
                            }?.toString().orEmpty()
                        },
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = SessionTexts.ACTION_SYNC_LOCAL_DISPLAY_SIZE.get(),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun StartAppSection(state: SessionDialogState) {
    SessionDialogSection(title = SessionTexts.SECTION_START_APP.get()) {
        StartAppFields(state)
    }
}

internal fun formatStartAppDisplayText(
    startApp: String,
    appLabel: String?,
): String {
    val raw = startApp.trim()
    if (raw.isEmpty()) return ""
    val packageName = raw.substringBefore('/')
    val label = appLabel?.trim().orEmpty()
    return if (label.isNotEmpty() && label != packageName) {
        "$label ($raw)"
    } else {
        raw
    }
}

@Composable
internal fun StartAppFields(state: SessionDialogState) {
    var isFocused by remember { mutableStateOf(false) }
    val displayValue = if (isFocused) {
        state.config.startApp
    } else {
        formatStartAppDisplayText(
            startApp = state.config.startApp,
            appLabel = state.remoteAppLabelFor(state.config.startApp),
        )
    }
    LabeledRow(label = SessionTexts.LABEL_START_APP.get()) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            BasicTextField(
                value = displayValue,
                onValueChange = { value ->
                    if (isFocused) {
                        state.updateConfig { copy(startApp = value.trim()) }
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .height(AppDimens.listItemHeight)
                    .onFocusChanged { isFocused = it.isFocused },
                textStyle = MaterialTheme.typography.bodySmall.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.End,
                ),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                singleLine = true,
                decorationBox = { innerTextField ->
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.CenterEnd) {
                        if (state.config.startApp.isEmpty()) {
                            Text(
                                text = SessionTexts.PLACEHOLDER_START_APP.get(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelSmall,
                                textAlign = TextAlign.End,
                                maxLines = 1,
                            )
                        }
                        innerTextField()
                    }
                },
            )
            Spacer(modifier = Modifier.width(2.dp))
            if (state.config.startApp.isNotEmpty()) {
                IconButton(
                    onClick = { state.updateConfig { copy(startApp = "") } },
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = SessionTexts.ACTION_CLEAR_START_APP.get(),
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(modifier = Modifier.width(2.dp))
            }
            IconButton(
                onClick = { state.showRemoteAppSelector = true },
                modifier = Modifier.size(28.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = SessionTexts.ACTION_SELECT_REMOTE_APP.get(),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
internal fun InlineDisplayMetricField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .height(32.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 4.dp),
        textStyle = MaterialTheme.typography.bodySmall.copy(
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        ),
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        decorationBox = { innerTextField ->
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                    )
                }
                innerTextField()
            }
        },
    )
}

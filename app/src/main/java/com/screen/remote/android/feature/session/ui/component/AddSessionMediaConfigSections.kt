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


internal val AudioVolumeRowHorizontalPadding = 10.dp
internal val AudioVolumeLabelMinWidth = 30.dp
internal val AudioVolumeLabelMaxWidth = 120.dp
internal val AudioVolumeLabelSpacing = 6.dp
internal val AudioVolumeValueWidth = 50.dp
internal val AudioVolumeSliderTrackHeight = 4.dp
internal val AudioVolumeSliderThumbSize = 14.dp
internal val AudioVolumeSliderThumbHaloSize = 22.dp

@Composable
internal fun VideoConfigSection(state: SessionDialogState) {
    SessionDialogSection(title = SessionTexts.SECTION_VIDEO_CONFIG.get()) {
        if (state.config.compatibilityMode) {
            VerticalOptionPicker(
                label = SessionTexts.LABEL_MAX_SIZE.get(), value = state.maxSize,
                presets = listOf(
                    "10%" to "10",
                    "20%" to "20",
                    "30%" to "30",
                    "40%" to "40",
                    "50%" to "50",
                    "60%" to "60",
                    "70%" to "70",
                    "80%" to "80",
                    "90%" to "90",
                    SessionTexts.LABEL_ORIGINAL.get() to "",
                ),
                customEnabled = true, emptyCustomFallback = "", alwaysApplyEmptyCustomFallback = true,
                onValueChange = {
                    state.maxSize = it
                },
                helpText = SessionTexts.HELP_COMPATIBILITY_QUALITY.get(),
            )
        } else {
            ScrcpyVideoConfigRows(state)
        }
    }
}

@Composable
internal fun ScrcpyVideoConfigRows(state: SessionDialogState) {
    VerticalOptionPicker(
        label = SessionTexts.LABEL_MAX_SIZE.get(), value = state.maxSize,
        presets = if (state.config.gameMode) {
            listOf(
                "720" to "720", "1080" to "1080", "1920" to "1920"
            )
        } else {
            listOf(
                "720" to "720",
                "1080" to "1080",
                "1920" to "1920",
                SessionTexts.LABEL_ORIGINAL.get() to "",
            )
        },
        customEnabled = !state.config.gameMode, emptyCustomFallback = "", alwaysApplyEmptyCustomFallback = true,
        onValueChange = {
            state.maxSize = it
        },
        helpText = if (state.config.gameMode) SessionTexts.HELP_GAME_MAX_SIZE.get()
        else SessionTexts.HELP_NORMAL_MAX_SIZE.get(),
    )
    AppDivider()
    VerticalOptionPicker(
        label = SessionTexts.LABEL_VIDEO_BITRATE.get(),
        value = state.videoBitrate,
        presets = if (state.config.gameMode) {
            listOf(
                "1M" to "1M",
                "2M" to "2M",
                "4M" to "4M",
                "8M" to "8M",
                "12M" to "12M",
                "20M" to "20M",
            )
        } else {
            listOf(
                "700K" to "700K",
                "1M" to "1M",
                "2M" to "2M",
                "4M" to "4M",
                "8M" to "8M",
                "12M" to "12M",
                "20M" to "20M",
                "40M" to "40M",
                "80M" to "80M",
                "120M" to "120M"
            )
        },
        customEnabled = !state.config.gameMode,
        customUnits = listOf("K", "M"),
        defaultCustomUnit = "M",
        emptyCustomFallback = ScrcpyConstants.DEFAULT_VIDEO_BITRATE,
        onValueChange = {
            state.videoBitrate = it
        },
        helpText = if (state.config.gameMode) {
            SessionTexts.HELP_GAME_VIDEO_BITRATE.get()
        } else {
            SessionTexts.HELP_NORMAL_VIDEO_BITRATE.get()
        },
    )
    AppDivider()
    VerticalOptionPicker(
        label = SessionTexts.LABEL_MAX_FPS.get(), value = state.maxFps,
        presets = if (state.config.gameMode) {
            listOf(
                "60" to "60", "90" to "90", "120" to "120"
            )
        } else {
            listOf(
                "15" to "15", "30" to "30", "60" to "60", "90" to "90", "120" to "120"
            )
        },
        customEnabled = !state.config.gameMode, emptyCustomFallback = ScrcpyConstants.DEFAULT_MAX_FPS.toString(),
        onValueChange = {
            state.maxFps = it
        },
        helpText = if (state.config.gameMode) SessionTexts.HELP_GAME_MAX_FPS.get()
        else SessionTexts.HELP_NORMAL_MAX_FPS.get(),
    )
    AppDivider()
    LabeledClickableRow(
        label = SessionTexts.LABEL_VIDEO_ENCODER.get(),
        trailingText = when {
            !state.hasValidDevice() -> SessionTexts.ENCODER_ERROR_INPUT_HOST.get()
            state.config.userVideoEncoder.isNotEmpty() -> state.config.userVideoEncoder
            else -> SessionTexts.LABEL_DEFAULT.get()
        },
        onClick = {
            if (state.hasValidDevice()) {
                state.showEncoderOptionsDialog = true
            }
        },
        helpText = SessionTexts.HELP_VIDEO_ENCODER.get(),
    )
    AppDivider()
    LabeledClickableRow(
        label = SessionTexts.LABEL_VIDEO_DECODER.get(),
        trailingText = state.config.userVideoDecoder.ifEmpty {
            SessionTexts.LABEL_DEFAULT.get()
        },
        onClick = {
            state.showVideoDecoderSelector = true
        },
        helpText = SessionTexts.HELP_VIDEO_DECODER.get(),
    )
}

@SuppressLint("DefaultLocale")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AudioConfigSection(state: SessionDialogState) {
    SessionDialogSection(title = SessionTexts.SECTION_AUDIO_CONFIG.get()) {
        CompactSwitchRow(
            text = SessionTexts.SWITCH_ENABLE_AUDIO.get(), checked = state.config.enableAudio,
            onCheckedChange = { enabled ->
                state.updateConfig {
                    copy(enableAudio = enabled)
                }
            },
            helpText = if (state.config.compatibilityMode) {
                SessionTexts.HELP_COMPATIBILITY_AUDIO_DISABLED.get()
            } else {
                SessionTexts.HELP_ENABLE_AUDIO.get()
            },
            enabled = !state.config.compatibilityMode,
        )
        if (state.config.enableAudio) {
            AppDivider()
            VerticalOptionPicker(
                label = SessionTexts.LABEL_AUDIO_BITRATE.get(),
                value = state.audioBitrate,
                presets = if (state.config.gameMode) {
                    listOf(
                        "64K" to "64K", "128K" to "128K"
                    )
                } else {
                    listOf(
                        "64K" to "64K", "128K" to "128K", "192K" to "192K", "256K" to "256K"
                    )
                },
                customEnabled = true,
                customUnits = listOf("K", "M"),
                defaultCustomUnit = "K",
                emptyCustomFallback = "128K",
                onValueChange = {
                    state.audioBitrate = it
                },
                helpText = SessionTexts.HELP_AUDIO_BITRATE_PICKER.get(),
            )
            AppDivider()
            LabeledClickableRow(
                label = SessionTexts.LABEL_AUDIO_ENCODER.get(),
                trailingText = when {
                    !state.hasValidDevice() -> SessionTexts.ENCODER_ERROR_INPUT_HOST.get()
                    state.config.userAudioEncoder.isNotEmpty() -> state.config.userAudioEncoder
                    else -> SessionTexts.LABEL_DEFAULT.get()
                },
                onClick = {
                    if (state.hasValidDevice()) {
                        state.showAudioEncoderDialog = true
                    }
                },
                helpText = SessionTexts.HELP_AUDIO_ENCODER.get(),
            )
            AppDivider()
            LabeledClickableRow(
                label = SessionTexts.LABEL_AUDIO_DECODER.get(),
                trailingText = state.config.userAudioDecoder.ifEmpty {
                    SessionTexts.LABEL_DEFAULT.get()
                },
                onClick = {
                    state.showAudioDecoderSelector = true
                },
                helpText = SessionTexts.HELP_AUDIO_DECODER.get(),
            )
            AppDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(AppDimens.listItemHeight)
                    .padding(horizontal = AudioVolumeRowHorizontalPadding),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AudioVolumeLabelSpacing),
                    modifier = Modifier
                        .widthIn(min = AudioVolumeLabelMinWidth, max = AudioVolumeLabelMaxWidth)
                        .wrapContentWidth(),
                ) {
                    Text(SessionTexts.LABEL_AUDIO_VOLUME.get(), style = MaterialTheme.typography.bodyLarge)
                    HelpIcon(helpText = SessionTexts.HELP_AUDIO_VOLUME.get())
                }
                Slider(
                    value = state.audioVolume,
                    onValueChange = {
                        state.audioVolume = it
                    },
                    valueRange = 0.1f..2.0f, steps = 18, modifier = Modifier.weight(1f),
                    thumb = {
                        Box(
                            modifier = Modifier
                                .size(AudioVolumeSliderThumbHaloSize)
                                .background(
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                    shape = CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(AudioVolumeSliderThumbSize)
                                    .background(color = MaterialTheme.colorScheme.primary, shape = CircleShape),
                            )
                        }
                    },
                    track = { sliderState ->
                        SliderDefaults.Track(
                            sliderState = sliderState,
                            modifier = Modifier.height(AudioVolumeSliderTrackHeight),
                            colors = SliderDefaults.colors(
                                activeTrackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.82f),
                                inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f),
                            ),
                            drawStopIndicator = null,
                            thumbTrackGapSize = 0.dp,
                            trackInsideCornerSize = 2.dp,
                        )
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = Color.Transparent,
                        activeTrackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.82f),
                        inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f),
                    ),
                )
                Text(
                    "${String.format(LocalLocale.current.platformLocale, "%.1f", state.audioVolume)}x",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(AudioVolumeValueWidth),
                    textAlign = TextAlign.End,
                )
            }
        }
    }
}

internal fun isVideoCodecSelectionCompatible(state: SessionDialogState): Boolean =
    state.config.compatibilityMode || CodecUtils.isEncoderDecoderCompatible(
        encoders = state.capabilityCache.remoteVideoEncoders,
        encoderName = state.config.userVideoEncoder,
        decoderName = state.config.userVideoDecoder,
        mediaType = CodecMediaType.VIDEO,
    )

internal fun isAudioCodecSelectionCompatible(state: SessionDialogState): Boolean =
    !state.config.enableAudio || CodecUtils.isEncoderDecoderCompatible(
        encoders = state.capabilityCache.remoteAudioEncoders,
        encoderName = state.config.userAudioEncoder,
        decoderName = state.config.userAudioDecoder,
        mediaType = CodecMediaType.AUDIO,
    )

internal fun showCodecProtocolMismatch(context: Context) {
    Toast.makeText(context, CodecTexts.CODEC_PROTOCOL_MISMATCH.get(), Toast.LENGTH_SHORT).show()
}

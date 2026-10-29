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


internal val VideoPickerWidth = 104.dp
internal val VideoPickerHeight = 42.dp
internal val VideoPickerInnerMargin = 2.dp
internal val VideoPickerItemGap = 2.dp
internal val VideoPickerDragThreshold = 50.dp

@Composable
internal fun VerticalOptionPicker(
    label: String,
    value: String,
    presets: List<Pair<String, String>>,
    customEnabled: Boolean,
    customUnits: List<String> = emptyList(),
    defaultCustomUnit: String = "",
    emptyCustomFallback: String? = null,
    alwaysApplyEmptyCustomFallback: Boolean = false,
    onValueChange: (String) -> Unit,
    helpText: String,
) {
    val displayedValue = if (value.isBlank() && !alwaysApplyEmptyCustomFallback) {
        emptyCustomFallback.orEmpty()
    } else {
        value
    }
    val matchesPreset = presets.any { (_, storedValue) ->
        storedValue.equals(displayedValue, ignoreCase = true)
    }
    var customValue by remember(customEnabled) {
        mutableStateOf(
            if (customEnabled && !matchesPreset && displayedValue.isNotBlank()) displayedValue
            else ""
        )
    }
    val options = if (customEnabled) {
        presets + (SessionTexts.LABEL_CUSTOM.get() to customValue)
    } else {
        presets
    }
    var pendingCustomSelection by remember {
        mutableStateOf(false)
    }
    val selectedIndex = if (pendingCustomSelection) {
        options.lastIndex
    } else {
        options.indexOfFirst { (_, storedValue) ->
            storedValue.equals(displayedValue, ignoreCase = true)
        }.takeIf { it >= 0 } ?: 0
    }
    val selectedIsCustom = customEnabled && selectedIndex == options.lastIndex
    var accumulatedDrag by remember {
        mutableFloatStateOf(0f)
    }
    var isDragging by remember {
        mutableStateOf(false)
    }
    var showCustomEditor by remember {
        mutableStateOf(false)
    }
    val density = LocalDensity.current
    val dragThresholdPx = with(density) {
        VideoPickerDragThreshold.toPx()
    }
    val innerPickerHeight = VideoPickerHeight - VideoPickerInnerMargin * 2
    val innerPickerHeightPx = with(density) {
        innerPickerHeight.toPx()
    }
    val pickerHeightPx = with(density) {
        VideoPickerHeight.toPx()
    }
    val itemPitchPx = innerPickerHeightPx + with(density) {
        VideoPickerItemGap.toPx()
    }
    val renderedDragSteps = if (isDragging) -accumulatedDrag / dragThresholdPx
    else 0f

    fun optionIndexForDrag(): Int {
        val optionSteps = (-accumulatedDrag / dragThresholdPx).roundToInt()
        return (selectedIndex + optionSteps).coerceIn(options.indices)
    }

    val dragState = rememberDraggableState { delta ->
        val maximumUpwardDrag = -(options.lastIndex - selectedIndex) * dragThresholdPx
        val maximumDownwardDrag = selectedIndex * dragThresholdPx
        accumulatedDrag = (accumulatedDrag + delta).coerceIn(maximumUpwardDrag, maximumDownwardDrag)
    }
    val pickerColumnOffset =
        pickerHeightPx / 2f - innerPickerHeightPx / 2f - (selectedIndex + renderedDragSteps) * itemPitchPx

    fun optionLabel(index: Int): String = if (customEnabled && index == options.lastIndex) {
        customValue.ifBlank {
            SessionTexts.LABEL_CUSTOM.get()
        }
    } else {
        options[index].first
    }

    fun settleSelection() {
        val nextIndex = optionIndexForDrag()
        if (nextIndex != selectedIndex) {
            if (customEnabled && nextIndex == options.lastIndex) {
                pendingCustomSelection = true
                showCustomEditor = true
            } else {
                pendingCustomSelection = false
                onValueChange(options[nextIndex].second)
            }
        }
        accumulatedDrag = 0f
        isDragging = false
    }
    LabeledRow(label = label, helpText = helpText) {
        Box(
            modifier = Modifier
                .width(VideoPickerWidth)
                .height(VideoPickerHeight)
                .clip(RoundedCornerShape(8.dp))
                .clipToBounds()
                .draggable(
                    state = dragState, orientation = Orientation.Vertical, startDragImmediately = true,
                    onDragStarted = {
                        accumulatedDrag = 0f
                        isDragging = true
                    },
                    onDragStopped = {
                        settleSelection()
                    },
                )
                .clickable(enabled = selectedIsCustom) {
                    pendingCustomSelection = false
                    showCustomEditor = true
                },
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight(align = Alignment.Top, unbounded = true)
                    .graphicsLayer {
                        translationY = pickerColumnOffset
                    },
                verticalArrangement = Arrangement.spacedBy(VideoPickerItemGap),
            ) {
                options.indices.forEach { optionIndex ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(innerPickerHeight)
                            .padding(horizontal = VideoPickerInnerMargin)
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.primary.copy(
                                    alpha = if (isDragging) 0.55f
                                    else 0.22f,
                                ),
                                shape = RoundedCornerShape(6.dp),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = optionLabel(optionIndex),
                            modifier = Modifier.fillMaxWidth(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
    if (showCustomEditor) {
        var editorValue by remember(customValue) {
            mutableStateOf(customValue.filter(Char::isDigit))
        }
        var editorUnit by remember(customValue, customUnits) {
            mutableStateOf(
                customUnits.firstOrNull { unit ->
                    customValue.endsWith(unit, ignoreCase = true)
                } ?: defaultCustomUnit,
            )
        }
        val parsedValue = editorValue.toIntOrNull()?.takeIf { it > 0 }
        val dismissCustomEditor = {
            if (pendingCustomSelection) {
                if (alwaysApplyEmptyCustomFallback || value.isBlank()) {
                    emptyCustomFallback?.let(onValueChange)
                }
            }
            pendingCustomSelection = false
            showCustomEditor = false
        }
        SessionManagementCenteredDialog(
            title = "${SessionTexts.LABEL_CUSTOM.get()} $label",
            onDismiss = dismissCustomEditor,
            leftButtonText = CommonTexts.BUTTON_CANCEL.get(),
            rightButtonText = CommonTexts.BUTTON_CONFIRM.get(),
            onRightButtonClick = {
                val storedValue = "$parsedValue$editorUnit"
                customValue = storedValue
                onValueChange(storedValue)
                pendingCustomSelection = false
                showCustomEditor = false
            },
            rightButtonEnabled = parsedValue != null,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = editorValue,
                    onValueChange = { next ->
                        editorValue = next.filter(Char::isDigit)
                    },
                    label = { Text(label) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                if (customUnits.isNotEmpty()) {
                    val currentUnitIndex = customUnits.indexOf(editorUnit).coerceAtLeast(0)
                    Surface(
                        modifier = Modifier
                            .width(52.dp)
                            .height(48.dp)
                            .clickable {
                                editorUnit = customUnits[(currentUnitIndex + 1) % customUnits.size]
                            },
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = editorUnit,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}

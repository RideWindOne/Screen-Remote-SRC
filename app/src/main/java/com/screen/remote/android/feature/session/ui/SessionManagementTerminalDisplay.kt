package com.screen.remote.android.feature.session.ui

import android.annotation.SuppressLint
import android.content.ClipData
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider as MiuixHorizontalDivider
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.screen.remote.android.core.domain.model.CustomShellCommand
import com.screen.remote.android.core.i18n.ManagementTexts
import com.screen.remote.android.core.i18n.SettingsTexts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds

internal const val SESSION_MANAGEMENT_COMMAND_OUTPUT_LIMIT = 16_000

@SuppressLint("AutoboxingStateCreation")
@Composable
internal fun SessionManagementTerminalDisplay(
    modifier: Modifier = Modifier,
    output: String,
    isConnected: Boolean,
    commandInput: String,
    inputEnabled: Boolean,
    onCommandInputChange: (String) -> Unit,
    onExecuteCommand: (String) -> Unit,
    historyPreviousEnabled: Boolean,
    historyNextEnabled: Boolean,
    isCompletionLoading: Boolean,
    onInterrupt: () -> Unit,
    onComplete: () -> Unit,
    onHistoryPrevious: () -> Unit,
    onHistoryNext: () -> Unit,
    onClear: () -> Unit,
) {
    val terminalPalette = sessionManagementTerminalPalette()
    var textScale by rememberSaveable { mutableFloatStateOf(1f) }
    val outputFontSize = SessionManagementTerminalTextTokens.outputFontSize * textScale
    val outputLineHeight = SessionManagementTerminalTextTokens.outputLineHeight * textScale
    val inputFontSize = SessionManagementTerminalTextTokens.inputFontSize * textScale
    val inputLineHeight = SessionManagementTerminalTextTokens.inputLineHeight * textScale
    SessionManagementCard(
        modifier = modifier,
    ) {
        Surface(
            shape = SessionManagementCardShape,
            color = terminalPalette.background,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .terminalPinchZoom(
                        onZoom = { zoom ->
                            textScale =
                                (textScale * zoom).coerceIn(
                                    SESSION_MANAGEMENT_TERMINAL_MIN_TEXT_SCALE,
                                    SESSION_MANAGEMENT_TERMINAL_MAX_TEXT_SCALE,
                                )
                        },
                    )
                    .padding(start = 8.dp, top = 8.dp, end = 8.dp, bottom = 8.dp),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(),
            ) {
                SessionManagementTerminalContent(
                    modifier = Modifier.weight(1f),
                    output = output,
                    isConnected = isConnected,
                    fontSize = outputFontSize,
                    lineHeight = outputLineHeight,
                    onClear = onClear,
                )

                MiuixHorizontalDivider(
                    thickness = 0.5.dp,
                )

                SessionManagementTerminalHistoryActions(
                    interruptEnabled = inputEnabled,
                    previousEnabled = historyPreviousEnabled,
                    nextEnabled = historyNextEnabled,
                    isCompletionLoading = isCompletionLoading,
                    onInterrupt = onInterrupt,
                    onComplete = onComplete,
                    onPrevious = onHistoryPrevious,
                    onNext = onHistoryNext,
                )

                SessionManagementTerminalInputLine(
                    commandInput = commandInput,
                    inputEnabled = inputEnabled,
                    fontSize = inputFontSize,
                    lineHeight = inputLineHeight,
                    onCommandInputChange = onCommandInputChange,
                    onExecuteCommand = onExecuteCommand,
                    onInterrupt = onInterrupt,
                    onHistoryPrevious = onHistoryPrevious,
                    onHistoryNext = onHistoryNext,
                    onComplete = onComplete,
                )
            }
        }
    }
}

internal fun Modifier.terminalPinchZoom(onZoom: (Float) -> Unit): Modifier =
    pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            do {
                val event = awaitPointerEvent()
                val pressedPointers = event.changes.filter { it.pressed }
                if (pressedPointers.size >= 2) {
                    val zoom = event.calculateZoom()
                    if (zoom.isFinite() && zoom > 0f && zoom != 1f) {
                        onZoom(zoom)
                    }
                    pressedPointers.forEach { it.consume() }
                }
            } while (event.changes.any { it.pressed })
        }
    }

@Composable
internal fun SessionManagementTerminalHistoryActions(
    interruptEnabled: Boolean,
    previousEnabled: Boolean,
    nextEnabled: Boolean,
    isCompletionLoading: Boolean,
    onInterrupt: () -> Unit,
    onComplete: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, end = 8.dp),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MiuixTextButton(
            text = "Ctrl+C",
            onClick = onInterrupt,
            enabled = interruptEnabled,
            minHeight = 30.dp,
            colors =
                MiuixButtonDefaults.textButtonColors(
                    color = androidx.compose.ui.graphics.Color.Transparent,
                    disabledColor = androidx.compose.ui.graphics.Color.Transparent,
                    textColor =
                        if (interruptEnabled) {
                            SessionManagementCommandErrorColor
                        } else {
                            SessionManagementCommandHintColor.copy(alpha = 0.32f)
                        },
                ),
        )
        MiuixTextButton(
            text = ManagementTexts.Commands.COMPLETE.get(),
            onClick = onComplete,
            enabled = interruptEnabled && !isCompletionLoading,
            minHeight = 30.dp,
            colors =
                MiuixButtonDefaults.textButtonColors(
                    color = androidx.compose.ui.graphics.Color.Transparent,
                    disabledColor = androidx.compose.ui.graphics.Color.Transparent,
                    textColor =
                        if (interruptEnabled) {
                            SessionManagementCommandPromptColor
                        } else {
                            SessionManagementCommandHintColor.copy(alpha = 0.32f)
                        },
                ),
        )
        if (isCompletionLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(14.dp),
                color = SessionManagementCommandPromptColor,
                strokeWidth = 2.dp,
            )
        }
        Spacer(modifier = Modifier.weight(1f))
        IconButton(
            onClick = onPrevious,
            enabled = previousEnabled,
            modifier = Modifier.size(30.dp),
        ) {
            Icon(
                imageVector = Icons.Default.KeyboardArrowUp,
                contentDescription = ManagementTexts.Commands.PREVIOUS_COMMAND.get(),
                tint = if (previousEnabled) SessionManagementCommandPromptColor else SessionManagementCommandHintColor.copy(
                    alpha = 0.32f
                ),
                modifier = Modifier.size(18.dp),
            )
        }
        IconButton(
            onClick = onNext,
            enabled = nextEnabled,
            modifier = Modifier.size(30.dp),
        ) {
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = ManagementTexts.Commands.NEXT_COMMAND.get(),
                tint = if (nextEnabled) SessionManagementCommandPromptColor else SessionManagementCommandHintColor.copy(
                    alpha = 0.32f
                ),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
internal fun SessionManagementTerminalContent(
    modifier: Modifier = Modifier,
    output: String,
    isConnected: Boolean,
    fontSize: TextUnit,
    lineHeight: TextUnit,
    onClear: () -> Unit,
) {
    val outputScrollState = androidx.compose.foundation.lazy.rememberLazyListState()
    val terminalPalette = sessionManagementTerminalPalette()
    val clipboardManager = LocalClipboard.current
    val clipboardScope = rememberCoroutineScope()
    val displayLines =
        rememberTerminalOutputLines(
            output = output,
            isConnected = isConnected,
        )

    LaunchedEffect(displayLines.size, output.length, isConnected) {
        if (displayLines.isNotEmpty()) {
            outputScrollState.animateScrollToItem(
                index = displayLines.lastIndex,
            )
        }
    }

    Box(
        modifier = modifier.fillMaxWidth(),
    ) {
        SelectionContainer {
            LazyColumn(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 150.dp)
                        .padding(14.dp),
                state = outputScrollState,
            ) {
                items(displayLines.size) { index ->
                    val line = displayLines[index]
                    if (line.tone == TerminalOutputTone.COMMAND_SEPARATOR) {
                        MiuixHorizontalDivider(
                            modifier = Modifier.padding(vertical = 5.dp),
                            thickness = 0.5.dp,
                        )
                    } else {
                        Text(
                            text = terminalLineText(line, terminalPalette),
                            style =
                                MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = SessionManagementTerminalTextTokens.monospace,
                                    fontSize = fontSize,
                                    lineHeight = lineHeight,
                                ),
                            color = terminalLineColor(line.tone, terminalPalette),
                        )
                    }
                }
            }
        }

        if (output.isNotEmpty()) {
            Row(
                modifier =
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MiuixTextButton(
                    text = ManagementTexts.Commands.COPY_ALL.get(),
                    onClick = {
                        clipboardScope.launch {
                            clipboardManager.setClipEntry(ClipEntry(ClipData.newPlainText("Screen Remote", output)))
                        }
                    },
                    minHeight = 30.dp,
                    colors =
                        MiuixButtonDefaults.textButtonColors(
                            color = androidx.compose.ui.graphics.Color.Transparent,
                            disabledColor = androidx.compose.ui.graphics.Color.Transparent,
                            textColor = SessionManagementCommandPromptColor,
                        ),
                )

                IconButton(
                    onClick = onClear,
                    modifier =
                        Modifier
                            .size(28.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = ManagementTexts.Commands.CLEAR.get(),
                        tint = SessionManagementCommandErrorColor,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}


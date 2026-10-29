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

internal val SESSION_MANAGEMENT_UNSUPPORTED_INTERACTIVE_COMMANDS =
    setOf(
        "vi", "vim", "view", "ex", "vimdiff", "nvim", "nano",
        "emacs", "less", "more", "man", "watch", "screen", "tmux"
    )
internal val SESSION_MANAGEMENT_SHELL_SEGMENT_PATTERN = Regex("""&&|\|\||[|;]""")
internal val SESSION_MANAGEMENT_SHELL_ASSIGNMENT_PATTERN = Regex("""[A-Za-z_][A-Za-z0-9_]*=.*""")
internal fun unsupportedInteractiveCommand(command: String): String? =
    unsupportedInteractiveCommand(command, depth = 0)

internal fun unsupportedInteractiveCommand(
    command: String,
    depth: Int,
): String? {
    if (depth > 2) return null
    return SESSION_MANAGEMENT_SHELL_SEGMENT_PATTERN.split(command).firstNotNullOfOrNull { segment ->
        val tokens =
            SESSION_MANAGEMENT_SHELL_TOKEN_PATTERN
                .findAll(segment)
                .map { it.value.unquoteShellToken() }
                .toList()
        var index = 0

        while (index < tokens.size && SESSION_MANAGEMENT_SHELL_ASSIGNMENT_PATTERN.matches(tokens[index])) index += 1
        if (tokens.getOrNull(index) == "env") {
            index += 1
            while (
                index < tokens.size &&
                (tokens[index].startsWith("-") || SESSION_MANAGEMENT_SHELL_ASSIGNMENT_PATTERN.matches(tokens[index]))
            ) {
                index += 1
            }
        }
        if (tokens.getOrNull(index) == "command") index += 1
        if (tokens.getOrNull(index) in setOf("busybox", "toybox")) index += 1

        val executable =
            tokens.getOrNull(index)?.substringAfterLast('/')?.lowercase() ?: return@firstNotNullOfOrNull null
        when (executable) {
            in SESSION_MANAGEMENT_UNSUPPORTED_INTERACTIVE_COMMANDS -> executable
            in setOf("sh", "bash", "zsh") if tokens.getOrNull(index + 1) == "-c" ->
                tokens.getOrNull(index + 2)?.let { nested -> unsupportedInteractiveCommand(nested, depth + 1) }

            else -> null
        }
    }
}

@Composable
internal fun SessionManagementTerminalInputLine(
    commandInput: String,
    inputEnabled: Boolean,
    fontSize: TextUnit,
    lineHeight: TextUnit,
    onCommandInputChange: (String) -> Unit,
    onExecuteCommand: (String) -> Unit,
    onInterrupt: () -> Unit,
    onHistoryPrevious: () -> Unit,
    onHistoryNext: () -> Unit,
    onComplete: () -> Unit,
) {
    val normalizedCommand = commandInput.trim()
    val inputScrollState = rememberScrollState()
    var fieldValue by remember {
        mutableStateOf(
            TextFieldValue(
                text = commandInput,
                selection = TextRange(commandInput.length),
            ),
        )
    }

    LaunchedEffect(commandInput) {
        if (commandInput != fieldValue.text) {
            fieldValue =
                TextFieldValue(
                    text = commandInput,
                    selection = TextRange(commandInput.length),
                )
        }
    }

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = "$",
            style =
                MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = SessionManagementTerminalTextTokens.monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = fontSize,
                    lineHeight = lineHeight,
                ),
            color = SessionManagementCommandPromptColor,
            modifier =
                Modifier
                    .padding(top = 9.dp, end = 8.dp),
        )

        BasicTextField(
            value = fieldValue,
            onValueChange = { value ->
                fieldValue = value
                onCommandInputChange(value.text)
            },
            enabled = inputEnabled,
            modifier =
                Modifier
                    .weight(1f)
                    .heightIn(min = SessionManagementControlHeight, max = 132.dp)
                    .verticalScroll(inputScrollState)
                    .onPreviewKeyEvent { event ->
                        when {
                            event.isCtrlPressed && event.key == Key.C -> {
                                if (event.type == KeyEventType.KeyDown) onInterrupt()
                                true
                            }

                            event.type == KeyEventType.KeyDown && event.key == Key.DirectionUp -> {
                                onHistoryPrevious()
                                true
                            }

                            event.type == KeyEventType.KeyDown && event.key == Key.DirectionDown -> {
                                onHistoryNext()
                                true
                            }

                            event.type == KeyEventType.KeyDown && event.key == Key.Tab -> {
                                onComplete()
                                true
                            }

                            else -> false
                        }
                    }
                    .padding(top = 8.dp, bottom = 8.dp),
            textStyle =
                TextStyle(
                    fontFamily = SessionManagementTerminalTextTokens.monospace,
                    fontSize = fontSize,
                    lineHeight = lineHeight,
                    color = SessionManagementCommandTextColor,
                ),
            cursorBrush = SolidColor(SessionManagementCommandPromptColor),
            keyboardOptions =
                KeyboardOptions(
                    imeAction = ImeAction.Send,
                ),
            keyboardActions =
                KeyboardActions(
                    onSend = {
                        if (normalizedCommand.isNotBlank() && inputEnabled) {
                            onExecuteCommand(normalizedCommand)
                        }
                    },
                ),
            decorationBox = { innerTextField ->
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.TopStart,
                ) {
                    if (fieldValue.text.isEmpty()) {
                        Text(
                            text =
                                if (inputEnabled) {
                                    ManagementTexts.Commands.ENTER_SHELL_COMMAND.get()
                                } else {
                                    ManagementTexts.Commands.CONNECTING_SHELL.get()
                                },
                            style =
                                MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = SessionManagementTerminalTextTokens.monospace,
                                    fontSize = fontSize,
                                    lineHeight = lineHeight,
                                ),
                            color = SessionManagementCommandHintColor,
                        )
                    }
                    innerTextField()
                }
            },
        )

        IconButton(
            onClick = { onExecuteCommand(normalizedCommand) },
            enabled = normalizedCommand.isNotBlank() && inputEnabled,
            modifier = Modifier.size(SessionManagementControlHeight),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Send,
                contentDescription = ManagementTexts.Commands.RUN_COMMAND.get(),
                tint =
                    if (normalizedCommand.isNotBlank() && inputEnabled) {
                        SessionManagementCommandPromptColor
                    } else {
                        SessionManagementCommandHintColor.copy(alpha = 0.32f)
                    },
            )
        }
    }
}
internal fun nextTerminalCommandHistory(
    history: List<String>,
    command: String,
): List<String> =
    (listOf(command) + history.filterNot { it == command })

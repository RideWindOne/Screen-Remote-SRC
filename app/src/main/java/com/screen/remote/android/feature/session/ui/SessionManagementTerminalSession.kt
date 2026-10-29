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

internal const val SESSION_MANAGEMENT_SHELL_KEEPALIVE_INTERVAL_MS = 20_000L
internal const val SESSION_MANAGEMENT_SHELL_RECONNECT_DELAY_MS = 1_200L
internal const val SESSION_MANAGEMENT_SHELL_MAX_RECONNECT_ATTEMPTS = 3
@SuppressLint("SdCardPath")
internal const val SESSION_MANAGEMENT_DEFAULT_SHELL_DIRECTORY = "/sdcard"
internal const val SESSION_MANAGEMENT_COMMAND_DONE_MARKER = "__SCREEN_REMOTE_COMMAND_DONE__"
internal const val SESSION_MANAGEMENT_SHELL_INTERRUPT = "\u0003"
internal class ManagementTerminalSession(
    private val scope: CoroutineScope,
) {
    var output by mutableStateOf("")
        private set
    var isConnected by mutableStateOf(false)
        private set
    var commandHistory by mutableStateOf<List<String>>(emptyList())
        private set
    var isCompletionLoading by mutableStateOf(false)
        private set

    private var shellStream: ManagementShellStream? = null
    private var readJob: Job? = null
    private var keepAliveJob: Job? = null
    private var completionJob: Job? = null
    private var completionCycle: ShellCompletionCycle? = null
    private var completionRequestId = 0L
    private var pendingMarkerText = ""
    private var pendingCarriageReturn = false
    private var closeRequested = false
    private var userRequestedExit = false
    private var hasEverConnected = false
    private var reconnectAttempts = 0

    val canWrite: Boolean
        get() = isConnected && shellStream != null

    fun start() {
        if (readJob?.isActive == true) {
            return
        }

        closeRequested = false
        userRequestedExit = false
        if (!hasEverConnected) {
            append(ManagementTexts.Commands.SHELL_CONNECTING.get())
        }
        readJob =
            scope.launch {
                val stream = openManagementShellStream()
                if (stream == null) {
                    appendConnectionFailed()
                    return@launch
                }

                shellStream = stream
                isConnected = true
                if (!hasEverConnected) {
                    append(ManagementTexts.Commands.SHELL_CONNECTED.get())
                }
                withContext(Dispatchers.IO) {
                    runCatching {
                        stream.write("cd $SESSION_MANAGEMENT_DEFAULT_SHELL_DIRECTORY\n")
                    }
                }
                hasEverConnected = true
                reconnectAttempts = 0
                startKeepAlive(stream)

                withContext(Dispatchers.IO) {
                    try {
                        while (true) {
                            when (val packet = stream.read()) {
                                is ManagementShellPacket.Output -> {
                                    appendTerminalTextOnMain(packet.text)
                                }

                                is ManagementShellPacket.Exit -> {
                                    appendOnMain(ManagementTexts.Commands.SHELL_EXITED.format(packet.code))
                                    break
                                }
                            }
                        }
                    } catch (error: Exception) {
                        // Idle shell streams may be closed by the transport. Reconnect silently below.
                    } finally {
                        keepAliveJob?.cancel()
                        keepAliveJob = null
                        withContext(Dispatchers.Main) {
                            isConnected = false
                            shellStream = null
                        }
                        runCatching { stream.close() }
                    }
                }

                readJob = null
                if (!closeRequested && !userRequestedExit) {
                    reconnectAttempts += 1
                    if (reconnectAttempts <= SESSION_MANAGEMENT_SHELL_MAX_RECONNECT_ATTEMPTS) {
                        delay(SESSION_MANAGEMENT_SHELL_RECONNECT_DELAY_MS.milliseconds)
                        start()
                    } else {
                        appendConnectionFailed()
                    }
                }
            }
    }

    fun sendLine(command: String) {
        resetCompletion()
        val line = command.trimEnd()
        if (line.isBlank()) {
            return
        }
        commandHistory = nextTerminalCommandHistory(commandHistory, line)

        if (line.trim() == "clear") {
            clear()
            return
        }

        unsupportedInteractiveCommand(line)?.let { blockedCommand ->
            append("$ $line\n")
            append(ManagementTexts.Commands.UNSUPPORTED_INTERACTIVE_COMMAND.format(blockedCommand))
            return
        }

        val stream =
            shellStream ?: run {
                append(ManagementTexts.Commands.SHELL_NOT_CONNECTED.get())
                return
            }

        scope.launch(Dispatchers.IO) {
            try {
                withContext(Dispatchers.Main) {
                    append("$ $line\n")
                }
                if (line.trim() == "exit") {
                    userRequestedExit = true
                    stream.write("$line\n")
                } else {
                    stream.write(buildManagementShellPayload(line))
                }
            } catch (error: Exception) {
                withContext(Dispatchers.Main) {
                    append(ManagementTexts.Commands.SHELL_WRITE_FAILED.format(error.message.orEmpty()))
                    close(clearHistory = false)
                }
            }
        }
    }

    fun completeInput(
        input: String,
        onCompleted: (String) -> Unit,
    ) {
        completionCycle?.takeIf { it.completedInput == input }?.let { cycle ->
            if (!shouldLoadNextShellCompletionLevel(cycle.completedInput, cycle.candidates)) {
                val nextIndex = (cycle.selectedIndex + 1) % cycle.candidates.size
                val completed = applyShellCompletion(cycle.sourceInput, cycle.target, cycle.candidates, nextIndex)
                completionCycle =
                    cycle.copy(
                        selectedIndex = nextIndex,
                        completedInput = completed,
                    )
                if (completed != input) {
                    onCompleted(completed)
                }
                return
            }
        }

        val target = shellCompletionTarget(input) ?: return
        completionJob?.cancel()
        val requestId = ++completionRequestId
        isCompletionLoading = true
        completionJob =
            scope.launch {
                try {
                    val candidates = loadShellCompletionCandidates(target)
                    if (candidates.isEmpty()) {
                        completionCycle = null
                        return@launch
                    }
                    val completed = applyShellCompletion(input, target, candidates, candidateIndex = 0)
                    completionCycle =
                        ShellCompletionCycle(
                            sourceInput = input,
                            target = target,
                            candidates = candidates,
                            selectedIndex = 0,
                            completedInput = completed,
                        )
                    if (completed != input) {
                        onCompleted(completed)
                    }
                } finally {
                    if (completionRequestId == requestId) {
                        isCompletionLoading = false
                        completionJob = null
                    }
                }
            }
    }

    fun resetCompletion() {
        completionRequestId += 1
        completionJob?.cancel()
        completionJob = null
        completionCycle = null
        isCompletionLoading = false
    }

    fun interrupt() {
        val stream =
            shellStream ?: run {
                append(ManagementTexts.Commands.SHELL_NOT_CONNECTED.get())
                return
            }
        scope.launch(Dispatchers.IO) {
            try {
                stream.write(SESSION_MANAGEMENT_SHELL_INTERRUPT)
            } catch (error: Exception) {
                withContext(Dispatchers.Main) {
                    append(ManagementTexts.Commands.SHELL_WRITE_FAILED.format(error.message.orEmpty()))
                }
            }
        }
    }

    fun clear() {
        output = ""
        pendingMarkerText = ""
        pendingCarriageReturn = false
    }

    fun close(clearHistory: Boolean = true) {
        closeRequested = true
        resetCompletion()
        keepAliveJob?.cancel()
        keepAliveJob = null
        readJob?.cancel()
        readJob = null
        isConnected = false
        shellStream?.let { stream ->
            runCatching { stream.closeInput() }
            runCatching { stream.close() }
        }
        shellStream = null
        pendingMarkerText = ""
        pendingCarriageReturn = false
        if (clearHistory) {
            commandHistory = emptyList()
        }
    }

    private fun startKeepAlive(stream: ManagementShellStream) {
        keepAliveJob?.cancel()
        keepAliveJob =
            scope.launch(Dispatchers.IO) {
                while (!closeRequested && !userRequestedExit) {
                    delay(SESSION_MANAGEMENT_SHELL_KEEPALIVE_INTERVAL_MS.milliseconds)
                    runCatching {
                        stream.write(":\n")
                    }.onFailure {
                        return@launch
                    }
                }
            }
    }

    private fun append(text: String) {
        output = (output + text).takeLast(SESSION_MANAGEMENT_COMMAND_OUTPUT_LIMIT)
    }

    private fun appendConnectionFailed() {
        output = output.trimEnd()
        append(ManagementTexts.Commands.SHELL_DISCONNECTED.get())
    }

    private fun appendTerminalText(text: String) {
        val incomingText = pendingMarkerText + SESSION_MANAGEMENT_ANSI_PATTERN.replace(text, "")
        pendingMarkerText = ""
        val appended =
            appendTerminalTextChunk(
                currentOutput = output,
                incomingText = incomingText,
                pendingCarriageReturn = pendingCarriageReturn,
            )
        pendingCarriageReturn = appended.pendingCarriageReturn
        val partition = partitionTerminalMarkerTail(appended.output)
        pendingMarkerText = partition.pending
        output = partition.visible.takeLast(SESSION_MANAGEMENT_COMMAND_OUTPUT_LIMIT)
    }

    private suspend fun appendOnMain(text: String) {
        withContext(Dispatchers.Main) {
            append(text)
        }
    }

    private suspend fun appendTerminalTextOnMain(text: String) {
        withContext(Dispatchers.Main) {
            appendTerminalText(text)
        }
    }
}

internal fun buildManagementShellPayload(command: String): String =
    $$"$$command\nprintf '\\n$$SESSION_MANAGEMENT_COMMAND_DONE_MARKER:%s\\n' \"$?\"\n"

internal data class TerminalTextAppendResult(
    val output: String,
    val pendingCarriageReturn: Boolean,
)

internal fun appendTerminalTextChunk(
    currentOutput: String,
    incomingText: String,
    pendingCarriageReturn: Boolean = false,
): TerminalTextAppendResult {
    val result = StringBuilder(currentOutput.length + incomingText.length).append(currentOutput)
    var index = 0
    var hasPendingCarriageReturn = pendingCarriageReturn

    fun applyCarriageReturn() {
        val lineStart = result.lastIndexOf("\n") + 1
        result.setLength(lineStart)
    }

    if (hasPendingCarriageReturn) {
        if (incomingText.startsWith('\n')) {
            result.append('\n')
            index = 1
        } else {
            applyCarriageReturn()
        }
        hasPendingCarriageReturn = false
    }

    while (index < incomingText.length) {
        when (val char = incomingText[index]) {
            '\r' -> {
                if (index + 1 >= incomingText.length) {
                    hasPendingCarriageReturn = true
                    index += 1
                } else if (incomingText[index + 1] == '\n') {
                    result.append('\n')
                    index += 2
                } else {
                    applyCarriageReturn()
                    index += 1
                }
            }

            '\b' -> {
                if (result.isNotEmpty()) {
                    result.setLength(result.length - 1)
                }
                index += 1
            }

            else -> {
                result.append(char)
                index += 1
            }
        }
    }

    return TerminalTextAppendResult(
        output = result.toString(),
        pendingCarriageReturn = hasPendingCarriageReturn,
    )
}
internal data class TerminalMarkerPartition(
    val visible: String,
    val pending: String,
)

internal fun partitionTerminalMarkerTail(text: String): TerminalMarkerPartition {
    val lineStart = text.lastIndexOf('\n') + 1
    val tail = text.substring(lineStart)
    val incompleteMarker =
        tail.isNotEmpty() &&
            (SESSION_MANAGEMENT_COMMAND_DONE_MARKER.startsWith(tail) ||
                tail == "$SESSION_MANAGEMENT_COMMAND_DONE_MARKER:")
    return if (incompleteMarker) {
        TerminalMarkerPartition(
            visible = text.substring(0, lineStart),
            pending = tail,
        )
    } else {
        TerminalMarkerPartition(visible = text, pending = "")
    }
}
internal data class ShellCompletionTarget(
    val startIndex: Int,
    val token: String,
    val commandToken: Boolean,
)

internal data class ShellCompletionCycle(
    val sourceInput: String,
    val target: ShellCompletionTarget,
    val candidates: List<String>,
    val selectedIndex: Int,
    val completedInput: String,
)

internal fun shouldLoadNextShellCompletionLevel(
    completedInput: String,
    candidates: List<String>,
): Boolean = candidates.size == 1 && completedInput.endsWith('/')

internal fun shellCompletionTarget(input: String): ShellCompletionTarget? {
    if (input.isEmpty() || input.last().isWhitespace()) return null
    val startIndex = input.indexOfLast(Char::isWhitespace).let { if (it < 0) 0 else it + 1 }
    val token = input.substring(startIndex)
    if (token.isBlank() || token.any { it == '\'' || it == '"' }) return null
    return ShellCompletionTarget(
        startIndex = startIndex,
        token = token,
        commandToken = input.substring(0, startIndex).isBlank() && '/' !in token,
    )
}

internal suspend fun loadShellCompletionCandidates(target: ShellCompletionTarget): List<String> {
    val script =
        if (target.commandToken) {
            val prefix = quoteShellArg(target.token.lowercase(Locale.ROOT))
            $$"for dir in $(printf '%s' \"$PATH\" | tr ':' ' '); do " +
                $$"[ -d \"$dir\" ] || continue; " +
                $$"for item in \"$dir\"/*; do " +
                $$"[ -f \"$item\" ] && [ -x \"$item\" ] || continue; " +
                $$"name=${item##*/}; lower_name=$(printf '%s' \"$name\" | tr '[:upper:]' '[:lower:]'); " +
                $$"case \"$lower_name\" in $$prefix*) printf '%s\\n' \"$name\";; esac; " +
                "done; done"
        } else {
            val slashIndex = target.token.lastIndexOf('/')
            val displayDirectory = if (slashIndex >= 0) target.token.substring(0, slashIndex + 1) else ""
            val namePrefix =
                (if (slashIndex >= 0) target.token.substring(slashIndex + 1) else target.token)
                    .lowercase(Locale.ROOT)
            val searchDirectory =
                when {
                    displayDirectory.startsWith("/") -> displayDirectory.trimEnd('/').ifEmpty { "/" }
                    displayDirectory.isEmpty() -> SESSION_MANAGEMENT_DEFAULT_SHELL_DIRECTORY
                    else -> "$SESSION_MANAGEMENT_DEFAULT_SHELL_DIRECTORY/${displayDirectory.trimEnd('/')}"
                }
            $$"for item in $${quoteShellArg(searchDirectory)}/*; do " +
                $$"[ -e \"$item\" ] || continue; name=${item##*/}; " +
                $$"lower_name=$(printf '%s' \"$name\" | tr '[:upper:]' '[:lower:]'); " +
                $$"case \"$lower_name\" in $${quoteShellArg(namePrefix)}*) " +
                $$"if [ -d \"$item\" ]; then printf '%s/\\n' \"$name\"; else printf '%s\\n' \"$name\"; fi;; esac; done"
        }

    return executeManagementShell("sh -c ${quoteShellArg(script)}")
        .getOrNull()
        .orEmpty()
        .lineSequence()
        .map(String::trim)
        .filter(String::isNotEmpty)
        .distinct()
        .sorted()
        .toList()
}

internal fun applyShellCompletion(
    input: String,
    target: ShellCompletionTarget,
    candidates: List<String>,
    candidateIndex: Int = 0,
): String {
    if (candidates.isEmpty()) return input
    val slashIndex = target.token.lastIndexOf('/')
    val directoryPrefix = if (slashIndex >= 0) target.token.substring(0, slashIndex + 1) else ""
    val typedName = if (slashIndex >= 0) target.token.substring(slashIndex + 1) else target.token
    val completedName = candidates[candidateIndex.mod(candidates.size)]
    if (!completedName.startsWith(typedName, ignoreCase = true)) return input
    val completedToken = directoryPrefix + completedName
    val suffix = if (!completedToken.endsWith('/')) " " else ""
    return input.replaceRange(target.startIndex, input.length, completedToken + suffix)
}

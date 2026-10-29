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

internal const val SESSION_MANAGEMENT_TERMINAL_MIN_TEXT_SCALE = 0.7f
internal const val SESSION_MANAGEMENT_TERMINAL_MAX_TEXT_SCALE = 2.2f
internal val SESSION_MANAGEMENT_ANSI_PATTERN =
    Regex("""\u001B(?:\[[0-?]*[ -/]*[@-~]|][^\u0007]*(?:\u0007|\u001B\\)|[PX^_].*?\u001B\\|[@-Z\\-_])""")
internal val SESSION_MANAGEMENT_TERMINAL_ERROR_PATTERN =
    Regex(
        """\b(error|failed|failure|fatal|exception|denied|not found|cannot|can't|invalid|unable|timed? out|no such file|permission denied)\b""",
        RegexOption.IGNORE_CASE,
    )
internal val SESSION_MANAGEMENT_TERMINAL_WARNING_PATTERN =
    Regex("""\b(warn(?:ing)?|deprecated|retry|retrying|reconnect(?:ing)?)\b""", RegexOption.IGNORE_CASE)
internal val SESSION_MANAGEMENT_TERMINAL_SUCCESS_PATTERN =
    Regex("""\b(connected|success|succeeded|complete|completed|ready|enabled|ok|done)\b""", RegexOption.IGNORE_CASE)
internal val SESSION_MANAGEMENT_GREP_COMMAND_PATTERN = Regex("""(?:^|[|;&])\s*(?:grep|egrep|fgrep|rg)\b""")
internal val SESSION_MANAGEMENT_SHELL_TOKEN_PATTERN = Regex("""'(?:[^']*)'|"(?:[^"\\]|\\.)*"|\S+""")
internal val SESSION_MANAGEMENT_TERMINAL_TIMESTAMP_PATTERN =
    Regex("""\b(?:\d{4}-\d{2}-\d{2}[ T])?\d{2}:\d{2}:\d{2}(?:\.\d+)?\b""")
internal val SESSION_MANAGEMENT_TERMINAL_ENDPOINT_PATTERN =
    Regex("""\b(?:\d{1,3}\.){3}\d{1,3}(?::\d{1,5})?\b|\[[0-9A-Fa-f:]+](?::\d{1,5})?""")
internal val SESSION_MANAGEMENT_TERMINAL_PATH_PATTERN =
    Regex("""(?<![\w.])/(?:[^\s/:]+/)*[^\s]*""")
internal val SESSION_MANAGEMENT_TERMINAL_KEY_PATTERN =
    Regex("""\b[A-Za-z_][A-Za-z0-9_.-]*(?=\s*[:=])""")
internal val SESSION_MANAGEMENT_TERMINAL_NUMBER_PATTERN =
    Regex("""(?<![\w.])[-+]?(?:0x[0-9A-Fa-f]+|\d+(?:\.\d+)?)(?:\s?(?:%|ms|s|KB|MB|GB|KiB|MiB|GiB|GHz|MHz|DPI))?\b""")
internal val SESSION_MANAGEMENT_TERMINAL_BOOLEAN_PATTERN =
    Regex("""\b(true|false|on|off|yes|no|enabled|disabled|running|stopped)\b""", RegexOption.IGNORE_CASE)
internal val SESSION_MANAGEMENT_TERMINAL_QUOTED_STRING_PATTERN = Regex("""'(?:[^']*)'|"(?:[^"\\]|\\.)*""")
internal val SESSION_MANAGEMENT_TERMINAL_FLAG_PATTERN = Regex("""(?<!\S)--?[A-Za-z0-9][A-Za-z0-9_-]*""")
internal val SessionManagementCommandTextColor @Composable get() = sessionManagementTerminalPalette().text
internal val SessionManagementCommandHintColor @Composable get() = sessionManagementTerminalPalette().hint
internal val SessionManagementCommandPromptColor @Composable get() = sessionManagementTerminalPalette().accent
internal val SessionManagementCommandErrorColor @Composable get() = sessionManagementTerminalPalette().error
internal enum class TerminalOutputTone {
    PROMPT,
    NORMAL,
    SUCCESS,
    WARNING,
    ERROR,
    COMMAND_SEPARATOR,
}
internal data class TerminalTextRange(
    val start: Int,
    val endExclusive: Int,
)

internal data class TerminalOutputLine(
    val text: String,
    val tone: TerminalOutputTone,
    val grepMatches: List<TerminalTextRange> = emptyList(),
)
@Composable
internal fun rememberTerminalOutputLines(
    output: String,
    isConnected: Boolean,
): List<TerminalOutputLine> =
    androidx.compose.runtime.remember(output, isConnected) {
        val displayOutput =
            output.ifBlank {
                if (isConnected) {
                    ManagementTexts.Commands.INTERACTIVE_SHELL_CONNECTED.get()
                } else {
                    ManagementTexts.Commands.OPENING_INTERACTIVE_SHELL.get()
                }
            }
        parseTerminalOutputLines(displayOutput)
    }
internal fun parseTerminalOutputLines(output: String): List<TerminalOutputLine> {
    var activeGrepPattern: Regex? = null
    val parsedLines = mutableListOf<TerminalOutputLine>()
    output.lineSequence().forEach { line ->
        if (line.isCommandDoneMarker()) {
            activeGrepPattern = null
            if (parsedLines.lastOrNull()?.let { it.text.isEmpty() && it.tone == TerminalOutputTone.NORMAL } == true) {
                parsedLines.removeAt(parsedLines.lastIndex)
            }
            parsedLines +=
                TerminalOutputLine(
                    text = "",
                    tone = TerminalOutputTone.COMMAND_SEPARATOR,
                )
        } else if (line.startsWith("$ ")) {
            activeGrepPattern = extractGrepPattern(line.removePrefix("$ "))
            parsedLines +=
                TerminalOutputLine(
                    text = line,
                    tone = TerminalOutputTone.PROMPT,
                )
        } else {
            val tone = terminalOutputTone(line)
            val matches =
                activeGrepPattern
                    ?.findAll(line)
                    ?.map { match -> TerminalTextRange(match.range.first, match.range.last + 1) }
                    ?.filter { range -> range.endExclusive > range.start }
                    ?.toList()
                    .orEmpty()
            parsedLines +=
                TerminalOutputLine(
                    text = line,
                    tone = tone,
                    grepMatches = matches,
                )
        }
    }
    return parsedLines
}
internal fun String.isCommandDoneMarker(): Boolean =
    trim().startsWith("$SESSION_MANAGEMENT_COMMAND_DONE_MARKER:")
internal fun terminalOutputTone(line: String): TerminalOutputTone =
    when {
        SESSION_MANAGEMENT_TERMINAL_ERROR_PATTERN.containsMatchIn(line) -> TerminalOutputTone.ERROR
        SESSION_MANAGEMENT_TERMINAL_WARNING_PATTERN.containsMatchIn(line) -> TerminalOutputTone.WARNING
        SESSION_MANAGEMENT_TERMINAL_SUCCESS_PATTERN.containsMatchIn(line) -> TerminalOutputTone.SUCCESS
        else -> TerminalOutputTone.NORMAL
    }
internal fun extractGrepPattern(command: String): Regex? {
    val grepStart = SESSION_MANAGEMENT_GREP_COMMAND_PATTERN.findAll(command).lastOrNull() ?: return null
    val arguments = command.substring(grepStart.range.last + 1).trim()
    val tokens = SESSION_MANAGEMENT_SHELL_TOKEN_PATTERN.findAll(arguments).map { it.value }.toList()
    var ignoreCase = false
    var pattern: String? = null
    var index = 0

    while (index < tokens.size) {
        val token = tokens[index]
        when {
            token == "-e" || token == "--regexp" -> {
                pattern = tokens.getOrNull(index + 1)?.unquoteShellToken()
                break
            }

            token.startsWith("--regexp=") -> {
                pattern = token.substringAfter('=').unquoteShellToken()
                break
            }

            token.startsWith("-") -> {
                if ('i' in token) ignoreCase = true
            }

            else -> {
                pattern = token.unquoteShellToken()
                break
            }
        }
        index += 1
    }

    val normalizedPattern = pattern?.takeIf(String::isNotBlank) ?: return null
    val options = if (ignoreCase) setOf(RegexOption.IGNORE_CASE) else emptySet()
    return runCatching { Regex(normalizedPattern, options) }
        .getOrElse { Regex(Regex.escape(normalizedPattern), options) }
}
internal fun String.unquoteShellToken(): String =
    if (length >= 2 && ((first() == '\'' && last() == '\'') || (first() == '"' && last() == '"'))) {
        substring(1, lastIndex)
    } else {
        this
    }
internal fun terminalLineColor(
    tone: TerminalOutputTone,
    palette: SessionManagementTerminalPalette,
) =
    when (tone) {
        TerminalOutputTone.SUCCESS -> palette.success
        TerminalOutputTone.WARNING -> palette.warning
        TerminalOutputTone.ERROR -> palette.error
        TerminalOutputTone.COMMAND_SEPARATOR -> palette.separator
        else -> palette.text
    }
internal fun terminalLineText(
    line: TerminalOutputLine,
    palette: SessionManagementTerminalPalette,
): AnnotatedString =
    buildAnnotatedString {
        append(line.text)
        if (line.tone == TerminalOutputTone.PROMPT && line.text.startsWith("$")) {
            addStyle(
                SpanStyle(color = palette.accent, fontWeight = FontWeight.Bold),
                start = 0,
                end = 1,
            )
        }
        if (line.tone == TerminalOutputTone.NORMAL || line.tone == TerminalOutputTone.PROMPT) {
            SESSION_MANAGEMENT_TERMINAL_TIMESTAMP_PATTERN.findAll(line.text).forEach { match ->
                addStyle(SpanStyle(color = palette.hint), match.range.first, match.range.last + 1)
            }
            SESSION_MANAGEMENT_TERMINAL_KEY_PATTERN.findAll(line.text).forEach { match ->
                addStyle(
                    SpanStyle(color = palette.accent, fontWeight = FontWeight.Medium),
                    match.range.first,
                    match.range.last + 1,
                )
            }
            SESSION_MANAGEMENT_TERMINAL_NUMBER_PATTERN.findAll(line.text).forEach { match ->
                addStyle(SpanStyle(color = palette.number), match.range.first, match.range.last + 1)
            }
            SESSION_MANAGEMENT_TERMINAL_PATH_PATTERN.findAll(line.text).forEach { match ->
                addStyle(SpanStyle(color = palette.path), match.range.first, match.range.last + 1)
            }
            SESSION_MANAGEMENT_TERMINAL_ENDPOINT_PATTERN.findAll(line.text).forEach { match ->
                addStyle(
                    SpanStyle(color = palette.match, fontWeight = FontWeight.Medium),
                    match.range.first,
                    match.range.last + 1,
                )
            }
            SESSION_MANAGEMENT_TERMINAL_QUOTED_STRING_PATTERN.findAll(line.text).forEach { match ->
                addStyle(SpanStyle(color = palette.string), match.range.first, match.range.last + 1)
            }
            SESSION_MANAGEMENT_TERMINAL_FLAG_PATTERN.findAll(line.text).forEach { match ->
                addStyle(SpanStyle(color = palette.path), match.range.first, match.range.last + 1)
            }
            SESSION_MANAGEMENT_TERMINAL_BOOLEAN_PATTERN.findAll(line.text).forEach { match ->
                val positive =
                    match.value.lowercase() in setOf("true", "on", "yes", "enabled", "running")
                addStyle(
                    SpanStyle(
                        color = if (positive) palette.success else palette.error,
                        fontWeight = FontWeight.Medium,
                    ),
                    match.range.first,
                    match.range.last + 1,
                )
            }
        }
        line.grepMatches.forEach { range ->
            addStyle(
                SpanStyle(
                    color =
                        when (line.tone) {
                            TerminalOutputTone.ERROR -> palette.error
                            TerminalOutputTone.WARNING -> palette.warning
                            else -> palette.match
                        },
                    fontWeight = FontWeight.Bold,
                ),
                start = range.start,
                end = range.endExclusive,
            )
        }
    }

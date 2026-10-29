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

@Composable
internal fun SessionManagementCommandPage(
    modifier: Modifier = Modifier,
    terminalSession: ManagementTerminalSession,
    commandInput: String,
    onCommandInputChange: (String) -> Unit,
    showPresetDialog: Boolean,
    onShowPresetDialogChange: (Boolean) -> Unit,
    customCommands: List<CustomShellCommand>,
    replaceDefaultCommands: Boolean,
) {
    var historyCursor by remember(terminalSession) { mutableStateOf<Int?>(null) }
    var inputBeforeHistory by remember(terminalSession) { mutableStateOf("") }
    val availableHistory = terminalSession.commandHistory

    fun sendCommand(command: String) {
        val normalized = command.trim()
        if (normalized.isBlank()) return
        terminalSession.sendLine(normalized)
        historyCursor = null
        inputBeforeHistory = ""
        onCommandInputChange("")
    }

    LaunchedEffect(terminalSession) {
        terminalSession.start()
    }

    SessionManagementTerminalDisplay(
        modifier =
            modifier
                .fillMaxWidth()
                .imePadding(),
        output = terminalSession.output,
        isConnected = terminalSession.isConnected,
        commandInput = commandInput,
        inputEnabled = terminalSession.canWrite,
        onCommandInputChange = { value ->
            historyCursor = null
            inputBeforeHistory = value
            terminalSession.resetCompletion()
            onCommandInputChange(value)
        },
        onExecuteCommand = ::sendCommand,
        historyPreviousEnabled = availableHistory.isNotEmpty() && (historyCursor == null || historyCursor!! < availableHistory.lastIndex),
        historyNextEnabled = historyCursor != null,
        isCompletionLoading = terminalSession.isCompletionLoading,
        onInterrupt = terminalSession::interrupt,
        onComplete = {
            historyCursor = null
            terminalSession.completeInput(commandInput) { completedInput ->
                inputBeforeHistory = completedInput
                onCommandInputChange(completedInput)
            }
        },
        onHistoryPrevious = {
            terminalSession.resetCompletion()
            if (historyCursor == null) inputBeforeHistory = commandInput
            val nextIndex = ((historyCursor ?: -1) + 1).coerceAtMost(availableHistory.lastIndex)
            historyCursor = nextIndex
            onCommandInputChange(availableHistory[nextIndex])
        },
        onHistoryNext = {
            terminalSession.resetCompletion()
            val currentIndex = historyCursor ?: return@SessionManagementTerminalDisplay
            if (currentIndex == 0) {
                historyCursor = null
                onCommandInputChange(inputBeforeHistory)
            } else {
                val nextIndex = currentIndex - 1
                historyCursor = nextIndex
                onCommandInputChange(availableHistory[nextIndex])
            }
        },
        onClear = terminalSession::clear,
    )

    // 快捷命令弹窗
    if (showPresetDialog) {
        SessionManagementCommandPresetDialog(
            isExecuting = !terminalSession.canWrite,
            customCommands = customCommands,
            replaceDefaultCommands = replaceDefaultCommands,
            onExecuteCommand = { command ->
                sendCommand(command)
                onShowPresetDialogChange(false)
            },
            onDismiss = { onShowPresetDialogChange(false) },
        )
    }
}


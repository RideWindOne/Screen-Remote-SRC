package com.screen.remote.android.feature.session.ui

import android.content.Context
import android.media.MediaPlayer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.screen.remote.android.core.i18n.ManagementTexts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

internal class SessionManagementFilesDialogState {
    var addMenuOpen by mutableStateOf(false)
    var createFolderDialogOpen by mutableStateOf(false)
    var createFileDialogOpen by mutableStateOf(false)
    var renameTarget by mutableStateOf<RemoteFileEntry?>(null)
    var deleteTargets by mutableStateOf<List<RemoteFileEntry>>(emptyList())
    var selectedFile by mutableStateOf<RemoteFileEntry?>(null)
    var fileDetailEntry by mutableStateOf<RemoteFileEntry?>(null)
    var textEditorState by mutableStateOf<RemoteTextEditorState?>(null)
    var imagePreviewState by mutableStateOf<RemotePreparedFileState?>(null)
    var videoPreviewState by mutableStateOf<RemotePreparedFileState?>(null)
    var binaryPreviewState by mutableStateOf<RemoteBinaryPreviewState?>(null)
    var overwriteConfirmState by mutableStateOf<RemoteOverwriteConfirmState?>(null)
    var fileActionProgress by mutableStateOf<String?>(null)
    var fileActionMessage by mutableStateOf<String?>(null)
    var audioPreviewPlayer by mutableStateOf<MediaPlayer?>(null)

    fun stopAudioPreview() {
        audioPreviewPlayer?.let { player ->
            runCatching { player.release() }
        }
        audioPreviewPlayer = null
    }
}

@Composable
internal fun SessionManagementFilesDialogHost(
    dialogState: SessionManagementFilesDialogState,
    currentPath: String,
    fileClipboard: RemoteFileClipboard?,
    onClearClipboard: () -> Unit,
    onRequestUpload: () -> Unit,
    onRefreshAndClearSelection: () -> Unit,
    uploadProgressValue: Float?,
    uploadProgressDetail: String?,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    DisposableEffect(Unit) {
        onDispose {
            dialogState.stopAudioPreview()
        }
    }

    fun launchAction(
        progress: String,
        onSuccess: () -> Unit = {},
        block: suspend () -> Result<String>,
    ) {
        dialogState.fileActionProgress = progress
        scope.launch {
            val result = block()
            dialogState.fileActionProgress = null
            dialogState.fileActionMessage = result.getOrNull() ?: (result.exceptionOrNull()?.message
                ?: ManagementTexts.Files.FILE_ACTION_FAILED.get())
            if (result.isSuccess) {
                onSuccess()
            }
            onRefreshAndClearSelection()
        }
    }

    fun openExternalFile(file: File, fallbackMessage: String = ManagementTexts.Files.COULDN_T_OPEN_FILE.get()) {
        scope.launch {
            val result = openLocalFileExternal(context, file)
            result.exceptionOrNull()?.let { error ->
                dialogState.fileActionMessage = error.message ?: fallbackMessage
            }
        }
    }

    if (dialogState.addMenuOpen) {
        SessionManagementFileAddDialog(
            canPaste = fileClipboard?.entries?.isNotEmpty() == true,
            onDismiss = { dialogState.addMenuOpen = false },
            onCreateFolder = {
                dialogState.addMenuOpen = false
                dialogState.createFolderDialogOpen = true
            },
            onCreateFile = {
                dialogState.addMenuOpen = false
                dialogState.createFileDialogOpen = true
            },
            onUpload = {
                dialogState.addMenuOpen = false
                onRequestUpload()
            },
            onPaste = {
                dialogState.addMenuOpen = false
                val clipboard = fileClipboard ?: return@SessionManagementFileAddDialog
                val targetDirectory = currentPath
                launchAction(
                    progress =
                        when (clipboard.operation) {
                            RemoteFileClipboardOperation.Copy -> ManagementTexts.Files.COPYING_ITEM_S.format(clipboard.entries.size)
                            RemoteFileClipboardOperation.Cut -> ManagementTexts.Files.MOVING_ITEM_S.format(clipboard.entries.size)
                        },
                    onSuccess = {
                        if (clipboard.operation == RemoteFileClipboardOperation.Cut) {
                            onClearClipboard()
                        }
                    },
                ) {
                    when (clipboard.operation) {
                        RemoteFileClipboardOperation.Copy ->
                            copyRemoteEntries(
                                entries = clipboard.entries,
                                targetDirectory = targetDirectory,
                            )

                        RemoteFileClipboardOperation.Cut ->
                            moveRemoteEntries(
                                entries = clipboard.entries,
                                targetDirectory = targetDirectory,
                            )
                    }
                }
            },
        )
    }

    if (dialogState.createFolderDialogOpen) {
        SessionManagementTextInputDialog(
            title = ManagementTexts.Files.NEW_FOLDER.get(),
            label = ManagementTexts.Files.FOLDER_NAME.get(),
            initialValue = "",
            confirmText = ManagementTexts.Files.CREATE.get(),
            onDismiss = { dialogState.createFolderDialogOpen = false },
            onConfirm = { folderName ->
                dialogState.createFolderDialogOpen = false
                launchAction(progress = ManagementTexts.Files.CREATING_FOLDER.get()) {
                    runShellAction(
                        command = "mkdir -p ${quoteShellArg(joinRemotePath(currentPath, folderName))}",
                        successMessage = ManagementTexts.Files.FOLDER_CREATED.get(),
                    )
                }
            },
        )
    }

    if (dialogState.createFileDialogOpen) {
        SessionManagementTextInputDialog(
            title = ManagementTexts.Files.NEW_FILE.get(),
            label = ManagementTexts.Files.FILE_NAME.get(),
            initialValue = "",
            confirmText = ManagementTexts.Files.CREATE.get(),
            onDismiss = { dialogState.createFileDialogOpen = false },
            onConfirm = { fileName ->
                dialogState.createFileDialogOpen = false
                launchAction(progress = ManagementTexts.Files.CREATING_FILE.get()) {
                    runShellAction(
                        command = "touch ${quoteShellArg(joinRemotePath(currentPath, fileName))}",
                        successMessage = ManagementTexts.Files.FILE_CREATED.get(),
                    )
                }
            },
        )
    }

    dialogState.renameTarget?.let { entry ->
        SessionManagementTextInputDialog(
            title = ManagementTexts.Files.RENAME.get(),
            label = ManagementTexts.Files.NEW_NAME.get(),
            initialValue = entry.name,
            confirmText = ManagementTexts.Files.APPLY.get(),
            onDismiss = { dialogState.renameTarget = null },
            onConfirm = { newName ->
                dialogState.renameTarget = null
                launchAction(progress = ManagementTexts.Files.RENAMING.format(entry.name)) {
                    runShellAction(
                        command =
                            "mv ${quoteShellArg(entry.fullPath)} " +
                                quoteShellArg(joinRemotePath(parentRemotePath(entry.fullPath), newName)),
                        successMessage = ManagementTexts.Files.RENAME_COMPLETE.get(),
                    )
                }
            },
        )
    }

    if (dialogState.deleteTargets.isNotEmpty()) {
        SessionManagementFileDeleteDialog(
            targets = dialogState.deleteTargets,
            onDismiss = { dialogState.deleteTargets = emptyList() },
            onConfirm = {
                val targetPaths = dialogState.deleteTargets.map { it.fullPath }
                dialogState.deleteTargets = emptyList()
                launchAction(progress = ManagementTexts.Files.DELETING_ITEM_S.format(targetPaths.size)) {
                    runShellAction(
                        command = "rm -rf ${targetPaths.joinToString(" ") { quoteShellArg(it) }}",
                        successMessage = ManagementTexts.Files.DELETE_COMPLETE.get(),
                    )
                }
            },
        )
    }

    dialogState.selectedFile?.let { entry ->
        val fileKind = classifyRemoteFileKind(entry.name)
        val canPushBack by produceState(
            initialValue = false,
            key1 = entry.fullPath,
        ) {
            value =
                withContext(Dispatchers.IO) {
                    getPreparedLocalFile(context, entry).exists()
                }
        }
        SessionManagementFileActionDialog(
            entry = entry,
            fileKind = fileKind,
            canEdit = fileKind !in BuiltInEditorUnsupportedFileKinds,
            canPushBack = canPushBack,
            onDismiss = {
                dialogState.stopAudioPreview()
                dialogState.selectedFile = null
            },
            onPreview = {
                if (fileKind != RemoteFileKind.Audio) {
                    dialogState.selectedFile = null
                }
                dialogState.fileActionProgress = ManagementTexts.Files.PREPARING_PREVIEW.get()
                scope.launch {
                    val result = prepareRemoteFileForLocalOpen(context, entry)
                    dialogState.fileActionProgress = null
                    result.fold(
                        onSuccess = { localFile ->
                            when (fileKind) {
                                RemoteFileKind.Image -> {
                                    dialogState.imagePreviewState = RemotePreparedFileState(entry, localFile)
                                }

                                RemoteFileKind.Video -> {
                                    dialogState.videoPreviewState = RemotePreparedFileState(entry, localFile)
                                }

                                RemoteFileKind.Audio -> {
                                    dialogState.stopAudioPreview()
                                    val player = MediaPlayer()
                                    dialogState.audioPreviewPlayer = player
                                    player.setOnPreparedListener { preparedPlayer ->
                                        preparedPlayer.start()
                                    }
                                    player.setOnCompletionListener { completedPlayer ->
                                        if (dialogState.audioPreviewPlayer === completedPlayer) {
                                            dialogState.audioPreviewPlayer = null
                                        }
                                        completedPlayer.release()
                                    }
                                    player.setOnErrorListener { failedPlayer, _, _ ->
                                        if (dialogState.audioPreviewPlayer === failedPlayer) {
                                            dialogState.audioPreviewPlayer = null
                                        }
                                        failedPlayer.release()
                                        dialogState.fileActionMessage = ManagementTexts.Files.COULDN_T_PLAY_AUDIO.get()
                                        true
                                    }
                                    runCatching {
                                        player.setDataSource(localFile.absolutePath)
                                        player.prepareAsync()
                                    }.onFailure { error ->
                                        if (dialogState.audioPreviewPlayer === player) {
                                            dialogState.audioPreviewPlayer = null
                                        }
                                        player.release()
                                        dialogState.fileActionMessage =
                                            error.message ?: ManagementTexts.Files.COULDN_T_PLAY_AUDIO.get()
                                    }
                                }

                                RemoteFileKind.Binary -> {
                                    dialogState.binaryPreviewState =
                                        RemoteBinaryPreviewState(
                                            entry = entry,
                                            localFile = localFile,
                                            preview =
                                                withContext(Dispatchers.IO) {
                                                    readBinaryPreview(localFile)
                                                },
                                        )
                                }

                                RemoteFileKind.Text -> {
                                    dialogState.fileDetailEntry = entry
                                }
                            }
                        },
                        onFailure = { error ->
                            dialogState.fileActionMessage = error.message ?: ManagementTexts.Files.COULDN_T_PREPARE_PREVIEW.get()
                        },
                    )
                }
            },
            onOpenExternal = {
                dialogState.stopAudioPreview()
                dialogState.selectedFile = null
                dialogState.fileActionProgress = ManagementTexts.Files.PREPARING_LOCAL_TEMP_FILE.get()
                scope.launch {
                    val result =
                        prepareRemoteFileForLocalOpen(context, entry).mapCatching { file ->
                            openLocalFileExternal(context, file).getOrThrow()
                        }
                    dialogState.fileActionProgress = null
                    result.exceptionOrNull()?.let { error ->
                        dialogState.fileActionMessage = error.message ?: ManagementTexts.Files.COULDN_T_OPEN_FILE.get()
                    }
                }
            },
            onPushBack = {
                dialogState.stopAudioPreview()
                dialogState.selectedFile = null
                dialogState.overwriteConfirmState = RemoteOverwriteConfirmState.PushBack(entry)
            },
            onEdit = {
                dialogState.stopAudioPreview()
                dialogState.selectedFile = null
                dialogState.fileActionProgress = ManagementTexts.Files.LOADING_TEXT_FILE.get()
                scope.launch {
                    val result = loadRemoteTextEditorState(context, entry)
                    dialogState.fileActionProgress = null
                    result.fold(
                        onSuccess = { editorState -> dialogState.textEditorState = editorState },
                        onFailure = { error ->
                            dialogState.fileActionMessage = error.message ?: ManagementTexts.Files.COULDN_T_LOAD_TEXT_FILE.get()
                        },
                    )
                }
            },
            onDetails = {
                dialogState.stopAudioPreview()
                dialogState.selectedFile = null
                dialogState.fileDetailEntry = entry
            },
        )
    }

    dialogState.fileDetailEntry?.let { entry ->
        SessionManagementFileDetailDialog(
            entry = entry,
            onDismiss = { dialogState.fileDetailEntry = null },
        )
    }

    dialogState.textEditorState?.let { editorState ->
        SessionManagementTextEditorDialog(
            state = editorState,
            onDismiss = { dialogState.textEditorState = null },
            onSave = { content ->
                dialogState.textEditorState = null
                launchAction(progress = ManagementTexts.Files.SAVING_PUSHING_BACK.get()) {
                    saveRemoteTextFile(editorState, content)
                }
            },
            onOpenExternal = {
                dialogState.textEditorState = null
                dialogState.fileActionProgress = ManagementTexts.Files.PREPARING_LOCAL_TEMP_FILE.get()
                scope.launch {
                    val result =
                        prepareRemoteFileForLocalOpen(context, editorState.entry).mapCatching { file ->
                            openLocalFileExternal(context, file).getOrThrow()
                        }
                    dialogState.fileActionProgress = null
                    result.exceptionOrNull()?.let { error ->
                        dialogState.fileActionMessage = error.message ?: ManagementTexts.Files.COULDN_T_OPEN_FILE.get()
                    }
                }
            },
        )
    }

    dialogState.imagePreviewState?.let { state ->
        SessionManagementImagePreviewDialog(
            state = state,
            onDismiss = { dialogState.imagePreviewState = null },
            onOpenExternal = {
                dialogState.imagePreviewState = null
                openExternalFile(state.localFile, ManagementTexts.Files.COULDN_T_OPEN_IMAGE.get())
            },
            onPushBack = {
                dialogState.imagePreviewState = null
                dialogState.overwriteConfirmState = RemoteOverwriteConfirmState.PushBack(state.entry)
            },
        )
    }

    dialogState.videoPreviewState?.let { state ->
        SessionManagementVideoPreviewDialog(
            state = state,
            onDismiss = { dialogState.videoPreviewState = null },
            onOpenExternal = {
                dialogState.videoPreviewState = null
                openExternalFile(state.localFile, ManagementTexts.Files.COULDN_T_OPEN_VIDEO.get())
            },
            onPushBack = {
                dialogState.videoPreviewState = null
                dialogState.overwriteConfirmState = RemoteOverwriteConfirmState.PushBack(state.entry)
            },
        )
    }

    dialogState.binaryPreviewState?.let { state ->
        SessionManagementBinaryPreviewDialog(
            state = state,
            onDismiss = { dialogState.binaryPreviewState = null },
            onOpenExternal = {
                dialogState.binaryPreviewState = null
                openExternalFile(state.localFile)
            },
            onPushBack = {
                dialogState.binaryPreviewState = null
                dialogState.overwriteConfirmState = RemoteOverwriteConfirmState.PushBack(state.entry)
            },
        )
    }

    dialogState.overwriteConfirmState?.let { confirmState ->
        SessionManagementOverwriteConfirmDialog(
            state = confirmState,
            onDismiss = { dialogState.overwriteConfirmState = null },
            onConfirm = {
                dialogState.overwriteConfirmState = null
                when (confirmState) {
                    is RemoteOverwriteConfirmState.PushBack -> {
                        launchAction(progress = ManagementTexts.Files.PUSHING_BACK_DEVICE.get()) {
                            pushPreparedLocalFileToDevice(context, confirmState.entry)
                        }
                    }
                }
            },
        )
    }

    dialogState.fileActionProgress?.let { message ->
        SessionManagementProgressDialog(
            title = ManagementTexts.Files.FILES.get(),
            message = message,
            progress = uploadProgressValue,
            detail = uploadProgressDetail,
        )
    }

    dialogState.fileActionMessage?.let { message ->
        SessionManagementMessageDialog(
            title = ManagementTexts.Files.FILES.get(),
            message = message,
            onDismiss = { dialogState.fileActionMessage = null },
        )
    }
}

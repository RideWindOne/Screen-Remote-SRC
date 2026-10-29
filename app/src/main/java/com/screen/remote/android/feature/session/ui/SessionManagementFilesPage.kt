package com.screen.remote.android.feature.session.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.screen.remote.android.core.common.util.FilePickerHelper
import com.screen.remote.android.core.designsystem.component.ClickableBreadcrumb
import com.screen.remote.android.core.designsystem.component.ClickableBreadcrumbItem
import com.screen.remote.android.core.i18n.ManagementTexts
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SessionManagementFileBrowser(
    modifier: Modifier = Modifier,
    state: SessionManagementFileBrowserState,
    dataProvider: SessionManagementDataProvider,
    sessionId: String,
    refreshToken: Int,
    externalAddMenuRequestTick: Int,
    onSelectionModeChanged: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dialogState = remember { SessionManagementFilesDialogState() }

    var localRefreshTick by state.localRefreshTickState
    var currentPath by state.currentPathState
    var fileClipboard by remember { mutableStateOf<RemoteFileClipboard?>(null) }
    var pendingDownloadEntries by remember { mutableStateOf<List<RemoteFileEntry>>(emptyList()) }
    var pendingUploadTargetDirectory by remember { mutableStateOf<String?>(null) }
    var selectedPaths by state.selectedPathsState
    var handledAddMenuRequestTick by remember { mutableIntStateOf(externalAddMenuRequestTick) }
    val fileUploadProgressState = remember { MutableStateFlow<FileUploadProgress?>(null) }
    val fileUploadProgress by fileUploadProgressState.collectAsState()
    var fileSnapshot by state.snapshotState
    var fileSnapshotPath by state.snapshotPathState
    var fileRefreshing by remember { mutableStateOf(true) }
    val isSelectionMode by remember {
        derivedStateOf { selectedPaths.isNotEmpty() }
    }
    val selectedEntries by remember {
        derivedStateOf { fileSnapshot.entries.filter { it.fullPath in selectedPaths } }
    }
    val pathBreadcrumbItems by remember {
        derivedStateOf {
            buildRemotePathBreadcrumb(fileSnapshot.currentPath.ifBlank { currentPath })
                .map { ClickableBreadcrumbItem(label = it.label, value = it.path) }
        }
    }

    LaunchedEffect(currentPath, refreshToken, localRefreshTick) {
        val refreshRequested =
            state.lastExternalRefreshToken?.let { it != refreshToken } == true ||
                state.lastLocalRefreshTick != localRefreshTick
        state.lastExternalRefreshToken = refreshToken
        state.lastLocalRefreshTick = localRefreshTick
        val pathChanged = fileSnapshotPath != currentPath
        val canKeepCurrentContent =
            !pathChanged && fileSnapshot.entries.isNotEmpty() && fileSnapshot.errorMessage == null
        if (pathChanged) {
            fileSnapshotPath = currentPath
            selectedPaths = emptySet()
            fileSnapshot = FileBrowserSnapshot.loading(currentPath)
        } else if (!refreshRequested && !fileSnapshot.isLoading && fileSnapshot.errorMessage == null) {
            fileRefreshing = false
            return@LaunchedEffect
        }
        fileRefreshing = true
        val nextSnapshot =
            dataProvider.loadFileInformation(
                context = context,
                sessionId = sessionId,
                path = currentPath,
                forceRefresh = refreshRequested,
            ) ?: return@LaunchedEffect
        fileRefreshing = false
        if (nextSnapshot.errorMessage != null && canKeepCurrentContent) {
            dialogState.fileActionMessage = nextSnapshot.errorMessage
        } else {
            fileSnapshot = nextSnapshot
        }
    }

    LaunchedEffect(externalAddMenuRequestTick) {
        if (externalAddMenuRequestTick > handledAddMenuRequestTick) {
            dialogState.addMenuOpen = true
            handledAddMenuRequestTick = externalAddMenuRequestTick
        }
    }

    LaunchedEffect(isSelectionMode) {
        onSelectionModeChanged(isSelectionMode)
    }

    BackHandler(enabled = isSelectionMode || currentPath != "/") {
        when {
            isSelectionMode -> {
                selectedPaths = emptySet()
            }

            else -> {
                currentPath = navigateFileBrowserUp(currentPath)
                selectedPaths = emptySet()
            }
        }
    }

    fun refreshCurrentDirectory() {
        localRefreshTick += 1
    }

    fun launchFileAction(
        progress: String,
        onSuccess: () -> Unit = {},
        block: suspend () -> Result<String>,
    ) {
        dialogState.fileActionProgress = progress
        fileUploadProgressState.value = null
        scope.launch {
            val result = block()
            dialogState.fileActionProgress = null
            if (result.isSuccess) {
                fileUploadProgressState.value = null
            }
            dialogState.fileActionMessage = result.getOrNull() ?: (result.exceptionOrNull()?.message
                ?: ManagementTexts.Files.FILE_ACTION_FAILED.get())
            if (result.isSuccess) {
                onSuccess()
            }
            selectedPaths = emptySet()
            refreshCurrentDirectory()
        }
    }

    fun launchFileUploadAction(
        sourceUris: List<Uri>,
        targetDirectory: String,
    ) {
        fileUploadProgressState.value = null
        dialogState.fileActionProgress = ManagementTexts.Files.UPLOADING_FILE_S.format(sourceUris.size)
        scope.launch {
            val result =
                uploadLocalFilesToRemoteDirectory(
                    context = context,
                    sourceUris = sourceUris,
                    targetDirectory = targetDirectory,
                    onProgress = { progress ->
                        fileUploadProgressState.value = progress
                    },
                )
            fileUploadProgressState.value = null
            dialogState.fileActionProgress = null
            dialogState.fileActionMessage = result.getOrNull() ?: (result.exceptionOrNull()?.message
                ?: ManagementTexts.Files.FILE_ACTION_FAILED.get())
            refreshCurrentDirectory()
            selectedPaths = emptySet()
        }
    }

    fun savePendingDownload(destinationUri: Uri?) {
        val entriesToDownload = pendingDownloadEntries
        pendingDownloadEntries = emptyList()
        if (destinationUri != null && entriesToDownload.isNotEmpty()) {
            launchFileAction(
                progress = ManagementTexts.Files.DOWNLOADING_ITEM_S.format(entriesToDownload.size),
            ) {
                downloadRemoteEntriesToDocument(
                    context = context,
                    entries = entriesToDownload,
                    destinationUri = destinationUri,
                )
            }
        }
    }

    val singleFileDownloadLauncher =
        FilePickerHelper.rememberExportFileLauncher(
            mimeType = "*/*",
            initialDirectoryUri = FilePickerHelper.DOWNLOADS_DIRECTORY_URI,
            onResult = ::savePendingDownload,
        )
    val archiveDownloadLauncher =
        FilePickerHelper.rememberExportFileLauncher(
            mimeType = "application/zip",
            initialDirectoryUri = FilePickerHelper.DOWNLOADS_DIRECTORY_URI,
            onResult = ::savePendingDownload,
        )
    val uploadFileLauncher =
        FilePickerHelper.rememberImportMultipleFilesLauncher { sourceUris ->
            val targetDirectory = pendingUploadTargetDirectory
            pendingUploadTargetDirectory = null
            if (sourceUris.isNotEmpty() && targetDirectory != null) {
                launchFileUploadAction(sourceUris = sourceUris, targetDirectory = targetDirectory)
            }
        }
    val uploadProgressValue =
        fileUploadProgress
            ?.let { progress ->
                when {
                    progress.totalBytes > 0L -> progress.uploadedBytes.toFloat() / progress.totalBytes.toFloat()
                    progress.totalFiles > 0 -> progress.fileIndex.toFloat() / progress.totalFiles.toFloat()
                    else -> null
                }
            }?.coerceIn(0f, 1f)
    val uploadProgressDetail = formatUploadProgressDetail(fileUploadProgress)

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SessionManagementCard {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ClickableBreadcrumb(
                        items = pathBreadcrumbItems,
                        modifier =
                            Modifier
                                .weight(1f)
                                .padding(end = 10.dp),
                        onItemClick = { item ->
                            currentPath = item.value
                            selectedPaths = emptySet()
                        },
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                        tonalElevation = 0.dp,
                    ) {
                        Text(
                            text = if (currentPath == "/") ManagementTexts.Files.BACK_SDCARD.get() else ManagementTexts.Files.GO_UP.get(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier =
                                Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable {
                                        currentPath = navigateFileBrowserUp(currentPath)
                                        selectedPaths = emptySet()
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            SessionManagementCard(
                modifier = Modifier.weight(1f),
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    when {
                        fileSnapshot.isLoading -> {
                            SessionManagementFileListSkeleton()
                        }

                        fileSnapshot.errorMessage != null -> {
                            SessionManagementNoteCard(
                                title = ManagementTexts.Files.FOLDER_LOAD_FAILED_TITLE.get(),
                                text = fileSnapshot.errorMessage
                                    ?: ManagementTexts.Files.FOLDER_LOAD_FAILED_MESSAGE.get(),
                            )
                        }

                        fileSnapshot.entries.isEmpty() -> {
                            SessionManagementNoteCard(
                                title = ManagementTexts.Files.FOLDER_EMPTY.get(),
                                text = ManagementTexts.Files.NO_FILES_FOLDERS.get(),
                                modifier =
                                    Modifier
                                        .align(Alignment.TopCenter)
                                        .padding(top = 12.dp)
                                        .fillMaxWidth(),
                            )
                        }

                        else -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(bottom = if (isSelectionMode) 82.dp else 0.dp),
                            ) {
                                itemsIndexed(
                                    items = fileSnapshot.entries,
                                    key = { _, entry -> entry.fullPath },
                                ) { index, entry ->
                                    SessionManagementFileRow(
                                        entry = entry,
                                        selected = entry.fullPath in selectedPaths,
                                        selectionMode = isSelectionMode,
                                        onClick = {
                                            if (isSelectionMode) {
                                                selectedPaths =
                                                    selectedPaths.toMutableSet().apply {
                                                        if (!add(entry.fullPath)) {
                                                            remove(entry.fullPath)
                                                        }
                                                    }
                                            } else if (entry.isDirectory) {
                                                currentPath = entry.fullPath
                                                selectedPaths = emptySet()
                                            } else {
                                                dialogState.selectedFile = entry
                                            }
                                        },
                                        onLongPress = {
                                            selectedPaths = (selectedPaths + entry.fullPath).toSet()
                                        },
                                    )
                                    if (index != fileSnapshot.entries.lastIndex) {
                                        Box(
                                            modifier =
                                                Modifier
                                                    .fillMaxWidth()
                                                    .padding(start = 64.dp, end = 16.dp)
                                                    .background(
                                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                                                    )
                                                    .height(1.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (fileRefreshing) {
                        SessionManagementLoadingBar(modifier = Modifier.align(Alignment.TopCenter))
                    }
                }
            }
        }

        if (isSelectionMode) {
            SessionManagementFilesSelectionBottomBar(
                modifier = Modifier.align(Alignment.BottomCenter),
                onDownload = {
                    val entriesToDownload = selectedEntries.toList()
                    pendingDownloadEntries = entriesToDownload
                    if (entriesToDownload.size == 1 && !entriesToDownload.single().isDirectory) {
                        singleFileDownloadLauncher.launch(entriesToDownload.single().name)
                    } else {
                        archiveDownloadLauncher.launch(buildArchiveDownloadName(entriesToDownload))
                    }
                },
                onCopy = {
                    fileClipboard =
                        RemoteFileClipboard(
                            operation = RemoteFileClipboardOperation.Copy,
                            entries = selectedEntries.toList(),
                        )
                    selectedPaths = emptySet()
                },
                onCut = {
                    fileClipboard =
                        RemoteFileClipboard(
                            operation = RemoteFileClipboardOperation.Cut,
                            entries = selectedEntries.toList(),
                        )
                    selectedPaths = emptySet()
                },
                onRename = {
                    dialogState.renameTarget = selectedEntries.singleOrNull()
                        ?: run {
                            dialogState.fileActionMessage =
                                ManagementTexts.Files.RENAME_ONLY_SUPPORTS_SINGLE_FILE_FOLDER.get()
                            null
                        }
                },
                onDetails = {
                    dialogState.fileDetailEntry = selectedEntries.singleOrNull()
                        ?: run {
                            dialogState.fileActionMessage =
                                ManagementTexts.Files.DETAILS_ONLY_SUPPORTS_SINGLE_FILE_FOLDER.get()
                            null
                        }
                },
                onDelete = {
                    if (selectedEntries.isNotEmpty()) {
                        dialogState.deleteTargets = selectedEntries
                    }
                },
            )
        }
    }

    SessionManagementFilesDialogHost(
        dialogState = dialogState,
        currentPath = currentPath,
        fileClipboard = fileClipboard,
        onClearClipboard = { fileClipboard = null },
        onRequestUpload = {
            pendingUploadTargetDirectory = currentPath
            uploadFileLauncher.launch(arrayOf("*/*"))
        },
        onRefreshAndClearSelection = {
            selectedPaths = emptySet()
            refreshCurrentDirectory()
        },
        uploadProgressValue = uploadProgressValue,
        uploadProgressDetail = uploadProgressDetail,
    )
}

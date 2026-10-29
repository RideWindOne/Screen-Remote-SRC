package com.screen.remote.android.feature.session.ui

import android.annotation.SuppressLint
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import com.screen.remote.android.core.i18n.ManagementTexts
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal val BuiltInEditorUnsupportedFileKinds =
    setOf(RemoteFileKind.Image, RemoteFileKind.Video, RemoteFileKind.Audio)

internal enum class RemoteFileClipboardOperation {
    Copy,
    Cut,
}

internal data class RemoteFileClipboard(
    val operation: RemoteFileClipboardOperation,
    val entries: List<RemoteFileEntry>,
)

@SuppressLint("SdCardPath")
internal class SessionManagementFileBrowserState {
    val currentPathState = mutableStateOf("/sdcard")
    val selectedPathsState = mutableStateOf<Set<String>>(emptySet())
    val snapshotState = mutableStateOf(FileBrowserSnapshot.loading("/sdcard"))
    val snapshotPathState = mutableStateOf("/sdcard")
    val localRefreshTickState = mutableIntStateOf(0)
    var lastExternalRefreshToken: Int? = null
    var lastLocalRefreshTick: Int = 0
    private var prefetchedSnapshot: FileBrowserSnapshot? = null
    private val loadMutex = Mutex()

    suspend fun prefetchSnapshot(
        context: android.content.Context,
        path: String,
    ): FileBrowserSnapshot =
        loadMutex.withLock {
            prefetchedSnapshot
                ?.takeIf { it.currentPath == path }
                ?.let { return@withLock it }
            loadFileBrowserSnapshot(context, path).also { snapshot ->
                if (!snapshot.isLoading && snapshot.errorMessage == null) {
                    prefetchedSnapshot = snapshot
                }
            }
        }

    suspend fun loadSnapshot(
        context: android.content.Context,
        path: String,
        forceRefresh: Boolean = false,
    ): FileBrowserSnapshot =
        loadMutex.withLock {
            if (!forceRefresh) {
                prefetchedSnapshot
                    ?.takeIf { it.currentPath == path }
                    ?.let { snapshot ->
                        prefetchedSnapshot = null
                        return@withLock snapshot
                    }
            }
            loadFileBrowserSnapshot(context, path)
        }
}

internal fun formatUploadProgressDetail(progress: FileUploadProgress?): String? =
    progress?.let {
        ManagementTexts.Files.UPLOADING_FILE_S.format(it.totalFiles) +
            "\n" +
            "${it.fileName} (${formatFileSize(it.fileUploadedBytes)} / ${formatFileSize(it.fileTotalBytes)})" +
            "\n" +
            if (it.totalBytes > 0L) {
                "${formatFileSize(it.uploadedBytes)} / ${formatFileSize(it.totalBytes)}"
            } else {
                "${it.fileIndex} / ${it.totalFiles}"
            }
    }

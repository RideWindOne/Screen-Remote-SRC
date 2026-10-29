package com.screen.remote.android.feature.session.ui

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.core.content.FileProvider
import com.screen.remote.android.core.common.util.compat.readAtMostBytesCompat
import com.screen.remote.android.core.i18n.ManagementTexts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal suspend fun captureDeviceScreenshot(context: Context): Result<File> {
    val connection =
        SessionManagementAdbConnection.current()
            ?: return Result.failure(IllegalStateException(ManagementTexts.Files.NO_ADB_CONNECTION_AVAILABLE.get()))

    return withContext(Dispatchers.IO) {
        runCatching {
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val localDir = File(context.cacheDir, "session-management/screenshots").apply { mkdirs() }
            val localFile = File(localDir, "device_$timestamp.png")
            val remotePath = "/data/local/tmp/scrcpy_mobile_screenshot_$timestamp.png"

            connection.executeShell("rm -f $remotePath", retryOnFailure = false)
            connection.executeShell("screencap -p $remotePath", retryOnFailure = false).getOrThrow()
            connection.pullFile(remotePath, localFile.absolutePath).getOrThrow()
            connection.executeShell("rm -f $remotePath", retryOnFailure = false)

            if (localFile.length() <= 0L) {
                error(ManagementTexts.Files.SCREENSHOT_FILE_EMPTY.get())
            }
            localFile
        }
    }
}

internal fun openImagePreview(
    context: Context,
    file: File,
) {
    runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent =
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "image/png")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        context.startActivity(intent)
    }.onFailure {
        Toast.makeText(context, ManagementTexts.Files.COULDN_T_OPEN_SCREENSHOT_PREVIEW.get(), Toast.LENGTH_SHORT).show()
    }
}

internal suspend fun saveImageToGallery(
    context: Context,
    file: File,
): Result<String> =
    withContext(Dispatchers.IO) {
        runCatching {
            val fileName = file.nameWithoutExtension.ifBlank { "screenshot_${System.currentTimeMillis()}" } + ".png"
            val resolver = context.contentResolver
            val values =
                ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/ScrcpyMobile")
                    }
                }

            val uri =
                resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: error(ManagementTexts.Files.COULDN_T_CREATE_GALLERY_FILE.get())

            resolver.openOutputStream(uri)?.use { output ->
                file.inputStream().use { input -> input.copyTo(output) }
            } ?: error(ManagementTexts.Files.COULDN_T_WRITE_GALLERY_FILE.get())

            ManagementTexts.Files.SCREENSHOT_SAVED_GALLERY.get()
        }
    }

internal suspend fun prepareRemoteFileForLocalOpen(
    context: Context,
    entry: RemoteFileEntry,
): Result<File> {
    val connection =
        SessionManagementAdbConnection.current()
            ?: return Result.failure(IllegalStateException(ManagementTexts.Files.NO_ADB_CONNECTION_AVAILABLE.get()))

    return withContext(Dispatchers.IO) {
        runCatching {
            val localFile = getPreparedLocalFile(context, entry)
            connection.pullFile(entry.fullPath, localFile.absolutePath).getOrThrow()
            localFile
        }
    }
}

internal suspend fun loadRemoteTextEditorState(
    context: Context,
    entry: RemoteFileEntry,
): Result<RemoteTextEditorState> {
    val localFile =
        prepareRemoteFileForLocalOpen(context, entry)
            .getOrElse { error -> return Result.failure(error) }

    return withContext(Dispatchers.IO) {
        runCatching {
            if (!isEditableTextFile(entry.name) && !isLikelyTextContent(localFile)) {
                error(ManagementTexts.Files.FILE_DOESN_T_LOOK_LIKE_TEXT_USE_PREVIEW.get())
            }
            if (localFile.length() > 128 * 1024L) {
                error(ManagementTexts.Files.KEEP_EDITING_RESPONSIVE_BUILT_IN_EDITOR_SUPPORTS_TEXT.get())
            }
            val content = localFile.readText(Charsets.UTF_8)
            RemoteTextEditorState(
                entry = entry,
                localFile = localFile,
                content = content,
            )
        }
    }
}

internal suspend fun saveRemoteTextFile(
    state: RemoteTextEditorState,
    content: String,
): Result<String> {
    val connection =
        SessionManagementAdbConnection.current()
            ?: return Result.failure(IllegalStateException(ManagementTexts.Files.NO_ADB_CONNECTION_AVAILABLE.get()))

    return withContext(Dispatchers.IO) {
        runCatching {
            state.localFile.writeText(content, Charsets.UTF_8)
            connection.pushFile(state.localFile.absolutePath, state.entry.fullPath).getOrThrow()
            ManagementTexts.Files.FILE_SAVED_PUSHED_BACK_DEVICE.get()
        }
    }
}

internal fun openLocalFileExternal(
    context: Context,
    file: File,
): Result<String> =
    runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val mimeType = resolveMimeType(file.name)
        val intent =
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        context.startActivity(Intent.createChooser(intent, ManagementTexts.Files.OPEN_FILE.get()))
        ManagementTexts.Files.OPENED_LOCAL_TEMP_FILE_EXTERNAL_APP.get()
    }

internal suspend fun pushPreparedLocalFileToDevice(
    context: Context,
    entry: RemoteFileEntry,
): Result<String> {
    val connection =
        SessionManagementAdbConnection.current()
            ?: return Result.failure(IllegalStateException(ManagementTexts.Files.NO_ADB_CONNECTION_AVAILABLE.get()))

    return withContext(Dispatchers.IO) {
        runCatching {
            val localFile = getPreparedLocalFile(context, entry)
            require(localFile.exists()) { ManagementTexts.Files.NO_LOCAL_COPY_AVAILABLE_PUSH_BACK.get() }
            connection.pushFile(localFile.absolutePath, entry.fullPath).getOrThrow()
            ManagementTexts.Files.LOCAL_COPY_PUSHED_BACK_DEVICE.get()
        }
    }
}

internal fun getPreparedLocalFile(
    context: Context,
    entry: RemoteFileEntry,
): File {
    val tempDir = File(context.cacheDir, "session-management/files").apply { mkdirs() }
    return File(
        tempDir,
        "${sha256(entry.fullPath.toByteArray()).take(12)}_${entry.name}",
    )
}

internal fun readBinaryPreview(
    file: File,
    maxBytes: Int = 512,
): String {
    val bytes =
        runCatching { file.inputStream().use { input -> readAtMostBytesCompat(input, maxBytes) } }.getOrNull()
            ?: return ManagementTexts.Files.COULDN_T_READ_BINARY_PREVIEW.get()
    if (bytes.isEmpty()) return ManagementTexts.Files.EMPTY_FILE.get()

    return bytes
        .toList()
        .chunked(16)
        .mapIndexed { index, chunk ->
            val address = (index * 16).toString(16).padStart(4, '0')
            val hex = chunk.joinToString(" ") { byte -> "%02X".format(byte.toInt() and 0xFF) }
            "$address  $hex"
        }.joinToString(separator = "\n")
}

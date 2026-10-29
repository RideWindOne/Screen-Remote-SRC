package com.screen.remote.android.feature.session.ui

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.screen.remote.android.core.i18n.ManagementTexts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

internal suspend fun runShellAction(
    command: String,
    successMessage: String,
): Result<String> =
    executeManagementShell(command)
        .map { output ->
            output.trim().ifBlank { successMessage }
        }

internal suspend fun copyRemoteEntries(
    entries: List<RemoteFileEntry>,
    targetDirectory: String,
): Result<String> {
    val command = buildRemoteCopyCommand(entries, targetDirectory)
        .getOrElse { error -> return Result.failure(error) }
    return runShellAction(
        command = command,
        successMessage = ManagementTexts.Files.COPY_COMPLETE.get(),
    )
}

internal suspend fun moveRemoteEntries(
    entries: List<RemoteFileEntry>,
    targetDirectory: String,
): Result<String> {
    val command = buildRemoteMoveCommand(entries, targetDirectory)
        .getOrElse { error -> return Result.failure(error) }
    return runShellAction(
        command = command,
        successMessage = ManagementTexts.Files.MOVE_COMPLETE.get(),
    )
}

internal fun buildRemoteCopyCommand(
    entries: List<RemoteFileEntry>,
    targetDirectory: String,
): Result<String> = buildRemoteTransferCommand(entries, targetDirectory, command = "cp -R")

internal fun buildRemoteMoveCommand(
    entries: List<RemoteFileEntry>,
    targetDirectory: String,
): Result<String> = buildRemoteTransferCommand(entries, targetDirectory, command = "mv")

private fun buildRemoteTransferCommand(
    entries: List<RemoteFileEntry>,
    targetDirectory: String,
    command: String,
): Result<String> =
    runCatching {
        val moving = command == "mv"
        require(entries.isNotEmpty()) {
            if (moving) {
                ManagementTexts.Files.THERE_NO_FILES_MOVE.get()
            } else {
                ManagementTexts.Files.THERE_NO_FILES_COPY.get()
            }
        }
        val normalizedTargetDirectory = normalizeRemotePath(targetDirectory)
        entries.forEach { entry ->
            val normalizedSource = normalizeRemotePath(entry.fullPath)
            require(
                !entry.isDirectory ||
                    (normalizedTargetDirectory != normalizedSource && !normalizedTargetDirectory.startsWith("$normalizedSource/")),
            ) {
                if (moving) {
                    ManagementTexts.Files.FOLDER_CAN_T_BE_MOVED_INTO_ITSELF.get()
                } else {
                    ManagementTexts.Files.FOLDER_CAN_T_BE_COPIED_INTO_ITSELF.get()
                }
            }
        }

        val destinationChecks =
            entries.joinToString(separator = "; ") { entry ->
                val destination = joinRemotePath(normalizedTargetDirectory, entry.name)
                "[ ! -e ${quoteShellArg(destination)} ] || { echo ${
                    quoteShellArg(
                        ManagementTexts.Files.DESTINATION_ALREADY_EXISTS.format(
                            entry.name,
                        ),
                    )
                } >&2; exit 1; }"
            }
        val transferCommands =
            entries.joinToString(separator = "; ") { entry ->
                "$command ${quoteShellArg(entry.fullPath)} ${quoteShellArg(normalizedTargetDirectory)}"
            }
        "$destinationChecks; $transferCommands"
    }

internal suspend fun downloadRemoteEntriesToDocument(
    context: Context,
    entries: List<RemoteFileEntry>,
    destinationUri: Uri,
): Result<String> {
    val connection =
        SessionManagementAdbConnection.current()
            ?: return Result.failure(IllegalStateException(ManagementTexts.Files.NO_ADB_CONNECTION_AVAILABLE.get()))

    return withContext(Dispatchers.IO) {
        runCatching {
            require(entries.isNotEmpty()) {
                ManagementTexts.Files.THERE_NO_FILES_DOWNLOAD.get()
            }
            val resolver = context.contentResolver
            val output =
                resolver.openOutputStream(destinationUri, "w")
                    ?: error(ManagementTexts.Files.COULDN_T_OPEN_DESTINATION_FILE.get())
            if (entries.size == 1 && !entries.single().isDirectory) {
                output.use { destination ->
                    val entry = entries.single()
                    val localFile = getPreparedLocalFile(context, entry)
                    connection.pullFile(entry.fullPath, localFile.absolutePath).getOrThrow()
                    localFile.inputStream().use { input -> input.copyTo(destination) }
                }
            } else {
                ZipOutputStream(output).use { zip ->
                    suspend fun addEntry(
                        entry: RemoteFileEntry,
                        relativePath: String,
                    ) {
                        val zipPath = if (relativePath.isBlank()) entry.name else "$relativePath/${entry.name}"
                        if (entry.isDirectory) {
                            zip.putNextEntry(ZipEntry("$zipPath/"))
                            zip.closeEntry()
                            val snapshot = loadFileBrowserSnapshot(context, entry.fullPath)
                            snapshot.errorMessage?.let(::error)
                            snapshot.entries.forEach { child -> addEntry(child, zipPath) }
                        } else {
                            val localFile = getPreparedLocalFile(context, entry)
                            connection.pullFile(entry.fullPath, localFile.absolutePath).getOrThrow()
                            zip.putNextEntry(ZipEntry(zipPath))
                            localFile.inputStream().use { input -> input.copyTo(zip) }
                            zip.closeEntry()
                        }
                    }
                    entries.forEach { entry -> addEntry(entry, relativePath = "") }
                }
            }
            ManagementTexts.Files.SAVED_ITEM_S.format(entries.size)
        }
    }
}

internal fun buildArchiveDownloadName(entries: List<RemoteFileEntry>): String {
    val nameParts =
        entries
            .take(3)
            .mapNotNull { entry ->
                val sourceName =
                    if (entry.isDirectory) {
                        entry.name
                    } else {
                        entry.name.substringBeforeLast('.', entry.name)
                    }
                sourceName
                    .trim()
                    .replace(Regex("[\\s\\\\/:*?\"<>|]+"), "_")
                    .trim('_')
                    .take(64)
                    .takeIf(String::isNotBlank)
            }
    val baseName = nameParts.joinToString("_").ifBlank { "ScreenRemote_files" }
    val moreSuffix = if (entries.size > 3) "_more" else ""
    return "$baseName$moreSuffix.zip"
}

internal suspend fun uploadLocalFilesToRemoteDirectory(
    context: Context,
    sourceUris: List<Uri>,
    targetDirectory: String,
    onProgress: (FileUploadProgress) -> Unit = {},
): Result<String> {
    val connection =
        SessionManagementAdbConnection.current()
            ?: return Result.failure(IllegalStateException(ManagementTexts.Files.NO_ADB_CONNECTION_AVAILABLE.get()))

    return withContext(Dispatchers.IO) {
        runCatching {
            require(sourceUris.isNotEmpty()) {
                ManagementTexts.Files.NO_FILES_WERE_SELECTED_UPLOAD.get()
            }
            val sources =
                sourceUris.map { uri ->
                    val name = resolveContentDisplayName(context, uri)
                    require(name.isNotBlank() && name != "." && name != ".." && '/' !in name) {
                        ManagementTexts.Files.COULDN_T_DETERMINE_UPLOAD_FILE_NAME.get()
                    }
                    uri to name
                }
            require(sources.map { it.second }.distinct().size == sources.size) {
                ManagementTexts.Files.SELECTED_FILES_CONTAIN_DUPLICATE_NAMES.get()
            }
            val normalizedTarget = normalizeRemotePath(targetDirectory)
            val destinationChecks =
                sources.joinToString(separator = "; ") { (_, name) ->
                    val destination = joinRemotePath(normalizedTarget, name)
                    "[ ! -e ${quoteShellArg(destination)} ] || { echo ${
                        quoteShellArg(
                            ManagementTexts.Files.DESTINATION_ALREADY_EXISTS.format(
                                name,
                            ),
                        )
                    } >&2; exit 1; }"
                }
            executeManagementShell(destinationChecks).getOrThrow()

            val uploadDir = File(context.cacheDir, "session-management/uploads").apply { mkdirs() }
            val localCopies =
                sources.map { (uri, name) ->
                    val localFile = File(uploadDir, "${sha256(uri.toString().toByteArray()).take(12)}_$name")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        localFile.outputStream().use { output -> input.copyTo(output) }
                    } ?: error(ManagementTexts.Files.COULDN_T_READ_FILE.format(name))
                    localFile to name
                }
            val uploadedPaths = mutableListOf<String>()
            val totalBytes = localCopies.sumOf { it.first.length() }
            var completedBytes = 0L

            runCatching {
                localCopies.forEachIndexed { index, (localFile, name) ->
                    val remotePath = joinRemotePath(normalizedTarget, name)
                    val localFileSize = localFile.length()
                    var currentFileUploaded = 0L
                    connection.pushFile(
                        localPath = localFile.absolutePath,
                        remotePath = remotePath,
                        onProgressBytes = { bytes ->
                            currentFileUploaded = (currentFileUploaded + bytes).coerceAtMost(localFileSize)
                            onProgress(
                                FileUploadProgress(
                                    fileIndex = index + 1,
                                    totalFiles = sources.size,
                                    fileName = name,
                                    fileUploadedBytes = currentFileUploaded,
                                    fileTotalBytes = localFileSize,
                                    uploadedBytes = (completedBytes + currentFileUploaded).coerceAtMost(totalBytes),
                                    totalBytes = totalBytes,
                                ),
                            )
                        },
                    ).getOrThrow()
                    currentFileUploaded = localFileSize
                    completedBytes = (completedBytes + localFileSize).coerceAtMost(totalBytes)
                    uploadedPaths += remotePath
                    onProgress(
                        FileUploadProgress(
                            fileIndex = index + 1,
                            totalFiles = localCopies.size,
                            fileName = name,
                            fileUploadedBytes = localFileSize,
                            fileTotalBytes = localFileSize,
                            uploadedBytes = completedBytes,
                            totalBytes = totalBytes,
                        ),
                    )
                }
            }.onFailure {
                if (uploadedPaths.isNotEmpty()) {
                    connection.executeShell(
                        "rm -f ${uploadedPaths.joinToString(" ") { path -> quoteShellArg(path) }}",
                        retryOnFailure = false,
                    )
                }
            }.getOrThrow()
            ManagementTexts.Files.UPLOADED_FILE_S.format(sources.size)
        }
    }
}

private fun resolveContentDisplayName(
    context: Context,
    uri: Uri,
): String =
    context.contentResolver
        .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0 && cursor.moveToFirst()) cursor.getString(index).orEmpty() else ""
        }.orEmpty()

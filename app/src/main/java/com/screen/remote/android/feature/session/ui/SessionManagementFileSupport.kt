package com.screen.remote.android.feature.session.ui

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.MimeTypeMap
import com.screen.remote.android.core.common.util.compat.readAtMostBytesCompat
import com.screen.remote.android.core.i18n.ManagementTexts
import com.screen.remote.android.infrastructure.adb.connection.AdbBridge
import com.screen.remote.android.infrastructure.adb.connection.AdbConnection
import com.screen.remote.android.infrastructure.adb.shell.AdbShellManager
import dadb.AdbShellPacket
import dadb.AdbShellStream
import dadb.ID_CLOSE_STDIN
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal object SessionManagementAdbConnection {
    fun current(): AdbConnection? = AdbBridge.getConnection()
}

internal sealed interface ManagementShellPacket {
    data class Output(val text: String) : ManagementShellPacket

    data class Exit(val code: Int) : ManagementShellPacket
}

internal data class FileUploadProgress(
    val fileIndex: Int,
    val totalFiles: Int,
    val fileName: String,
    val fileUploadedBytes: Long,
    val fileTotalBytes: Long,
    val uploadedBytes: Long,
    val totalBytes: Long,
)

internal class ManagementShellStream(
    private val stream: AdbShellStream,
) {
    fun read(): ManagementShellPacket =
        when (val packet = stream.read()) {
            is AdbShellPacket.StdOut -> ManagementShellPacket.Output(String(packet.payload))
            is AdbShellPacket.StdError -> ManagementShellPacket.Output(String(packet.payload))
            is AdbShellPacket.Exit -> ManagementShellPacket.Exit(packet.payload.firstOrNull()?.toInt() ?: 0)
        }

    fun write(text: String) {
        stream.write(text)
    }

    fun closeInput() {
        stream.write(ID_CLOSE_STDIN)
    }

    fun close() {
        stream.close()
    }
}

internal suspend fun openManagementShellStream(): ManagementShellStream? =
    SessionManagementAdbConnection
        .current()
        ?.openShellStream("")
        ?.let(::ManagementShellStream)

internal suspend fun executeManagementShell(command: String): Result<String> {
    val connection =
        SessionManagementAdbConnection.current()
            ?: return Result.failure(IllegalStateException(ManagementTexts.Files.NO_ADB_CONNECTION_AVAILABLE.get()))

    return AdbShellManager.execute(
        connection = connection,
        command = command,
        retryOnFailure = false,
    )
}

@SuppressLint("SdCardPath")
internal fun navigateFileBrowserUp(path: String): String =
    when (val normalizedPath = normalizeRemotePath(path)) {
        "/" -> "/sdcard"
        "/sdcard" -> "/"
        else -> parentRemotePath(normalizedPath)
    }

internal fun parentRemotePath(path: String): String {
    val normalizedPath = normalizeRemotePath(path)
    return normalizedPath.substringBeforeLast("/", "/").ifBlank { "/" }
}

internal fun joinRemotePath(
    parent: String,
    child: String,
): String =
    when (val normalizedParent = normalizeRemotePath(parent)) {
        "/" -> "/${child.trimStart('/')}"
        else -> "$normalizedParent/${child.trimStart('/')}"
    }

internal data class RemotePathBreadcrumbItem(
    val label: String,
    val path: String,
)

internal fun buildRemotePathBreadcrumb(path: String): List<RemotePathBreadcrumbItem> {
    val normalizedPath = normalizeRemotePath(path)
    if (normalizedPath == "/") {
        return listOf(RemotePathBreadcrumbItem(label = "/", path = "/"))
    }

    val parts = normalizedPath.trim('/').split("/").filter { it.isNotEmpty() }
    val items = mutableListOf(RemotePathBreadcrumbItem(label = "/", path = "/"))
    var currentPath = ""
    parts.forEach { part ->
        currentPath = if (currentPath.isBlank()) "/$part" else "$currentPath/$part"
        items += RemotePathBreadcrumbItem(label = part, path = currentPath)
    }
    return items
}

internal fun normalizeRemotePath(path: String): String {
    val trimmedPath = path.trim()
    if (trimmedPath.isBlank() || trimmedPath == "/") {
        return "/"
    }

    val rootedPath =
        if (trimmedPath.startsWith("/")) {
            trimmedPath
        } else {
            "/$trimmedPath"
        }

    return rootedPath
        .replace(Regex("/{2,}"), "/")
        .trimEnd('/')
        .ifBlank { "/" }
}

internal fun quoteShellArg(value: String): String = "'${value.replace("'", "'\"'\"'")}'"

internal suspend fun loadRemoteFileDetailSnapshot(entry: RemoteFileEntry): RemoteFileDetailSnapshot {
    val connection =
        SessionManagementAdbConnection.current()
            ?: return RemoteFileDetailSnapshot.loading(entry).copy(
                isLoading = false,
                errorMessage = ManagementTexts.Files.NO_ADB_CONNECTION_AVAILABLE_SO_FILE_DETAILS_CAN.get(),
            )

    suspend fun shell(command: String): String =
        connection
            .executeShell(command, retryOnFailure = false)
            .getOrNull()
            ?.trim()
            .orEmpty()

    return runCatching {
        val statOutput =
            shell(
                "stat -c '%A|%U|%G|%s|%y' ${quoteShellArg(entry.fullPath)} 2>/dev/null",
            )
        val sizeBytes =
            shell("stat -c '%s' ${quoteShellArg(entry.fullPath)} 2>/dev/null")
                .lineSequence()
                .map(String::trim)
                .lastOrNull { value -> value.toLongOrNull() != null }
                ?.toLongOrNull()

        val statLine =
            statOutput
                .lineSequence()
                .lastOrNull { line -> line.count { it == '|' } == 4 }

        if (statLine != null) {
            val parts = statLine.split("|", limit = 5)
            val resolvedSizeBytes = sizeBytes ?: parts.getOrNull(3)?.trim()?.toLongOrNull()
            val modified =
                parts
                    .getOrNull(4)
                    ?.substringBefore(".")
                    ?.trim()
                    .orEmpty()

            RemoteFileDetailSnapshot(
                isLoading = false,
                name = entry.name,
                fullPath = entry.fullPath,
                typeLabel = remoteFileTypeLabel(entry),
                permissions = parts.getOrNull(0)?.trim().orEmpty(),
                owner = parts.getOrNull(1)?.trim().orEmpty(),
                group = parts.getOrNull(2)?.trim().orEmpty(),
                sizeLabel = resolvedSizeBytes?.let(::formatFileSize) ?: "--",
                modifiedTime = modified,
            )
        } else {
            val lsOutput = shell("ls -ld ${quoteShellArg(entry.fullPath)}")
            val parsed = parseLsDetailLine(lsOutput, entry)
            parsed?.copy(
                sizeLabel = sizeBytes?.let(::formatFileSize) ?: parsed.sizeLabel,
            ) ?: error(ManagementTexts.Files.COULDN_T_PARSE_FILE_DETAILS.get())
        }
    }.getOrElse { error ->
        RemoteFileDetailSnapshot.loading(entry).copy(
            isLoading = false,
            errorMessage = error.message ?: ManagementTexts.Files.COULDN_T_LOAD_FILE_DETAILS.get(),
        )
    }
}

internal suspend fun loadFileBrowserSnapshot(
    context: Context,
    path: String,
): FileBrowserSnapshot {
    val connection =
        SessionManagementAdbConnection.current()
            ?: return FileBrowserSnapshot.loading(path).copy(
                isLoading = false,
                errorMessage = ManagementTexts.Files.NO_ADB_CONNECTION_AVAILABLE_SO_FOLDER_CAN_T.get(),
            )

    return runCatching {
        val normalizedPath = normalizeRemotePath(path)
        val helperJar = withContext(Dispatchers.IO) { ensureLocalDadbHelperJar(context) }
        val entries =
            connection
                .loadDirectoryWithHelper(
                    path = normalizedPath,
                    localHelperJar = helperJar,
                ).getOrThrow()
                .map { entry ->
                    RemoteFileEntry(
                        name = entry.name,
                        fullPath = joinRemotePath(normalizedPath, entry.name),
                        isDirectory = entry.type == dadb.helper.RemoteFileType.Directory,
                        sizeBytes = entry.sizeBytes.takeUnless { entry.type == dadb.helper.RemoteFileType.Directory },
                        detail =
                            SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
                                .format(Date(entry.modifiedTimeMillis)),
                    )
                }.let(::sortRemoteFileEntries)

        FileBrowserSnapshot(
            isLoading = false,
            currentPath = normalizedPath,
            entries = entries,
        )
    }.getOrElse { error ->
        FileBrowserSnapshot.loading(path).copy(
            isLoading = false,
            errorMessage = error.message ?: ManagementTexts.Files.COULDN_T_LOAD_FOLDER.get(),
        )
    }
}

private fun sortRemoteFileEntries(entries: List<RemoteFileEntry>): List<RemoteFileEntry> =
    entries.sortedWith(compareByDescending<RemoteFileEntry> { it.isDirectory }.thenBy { it.name.lowercase() })

private fun parseLsDetailLine(
    line: String,
    entry: RemoteFileEntry,
): RemoteFileDetailSnapshot? {
    val tokens = line.trim().split(Regex("\\s+"))
    if (tokens.size < 7) return null

    val permissions = tokens.getOrNull(0).orEmpty()
    val owner = tokens.getOrNull(2).orEmpty()
    val group = tokens.getOrNull(3).orEmpty()
    val sizeBytes = tokens.getOrNull(4)?.toLongOrNull()
    val modified =
        when {
            tokens.size >= 7 -> "${tokens[5]} ${tokens[6]}"
            else -> "--"
        }

    return RemoteFileDetailSnapshot(
        isLoading = false,
        name = entry.name,
        fullPath = entry.fullPath,
        typeLabel = remoteFileTypeLabel(entry),
        permissions = permissions,
        owner = owner,
        group = group,
        sizeLabel = sizeBytes?.let(::formatFileSize) ?: "--",
        modifiedTime = modified,
    )
}

internal fun resolveMimeType(fileName: String): String {
    val extension = fileName.substringAfterLast('.', "").lowercase(Locale.getDefault())
    if (extension.isBlank()) return "*/*"

    return when (extension) {
        "txt", "log", "md", "json", "xml", "html", "htm", "css", "js", "kt", "java", "py", "sh", "yaml", "yml",
        "ini", "conf", "properties",
            -> "text/plain"

        else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: "*/*"
    }
}

internal fun isEditableTextFile(fileName: String): Boolean {
    val extension = fileName.substringAfterLast('.', "").lowercase(Locale.getDefault())
    return extension in
        setOf(
            "txt",
            "log",
            "md",
            "markdown",
            "json",
            "json5",
            "xml",
            "html",
            "htm",
            "css",
            "js",
            "ts",
            "tsx",
            "jsx",
            "kt",
            "kts",
            "java",
            "groovy",
            "gradle",
            "py",
            "sh",
            "bash",
            "zsh",
            "yaml",
            "yml",
            "ini",
            "conf",
            "config",
            "properties",
            "prop",
            "toml",
            "csv",
            "tsv",
            "sql",
            "c",
            "h",
            "cpp",
            "hpp",
            "rs",
            "go",
            "php",
            "rb",
            "swift",
            "dart",
            "lua",
            "smali",
        )
}

internal enum class RemoteFileKind {
    Text,
    Image,
    Video,
    Audio,
    Binary,
}

internal fun remoteFileTypeLabel(entry: RemoteFileEntry): String {
    if (entry.isDirectory) return ManagementTexts.Files.FOLDER.get()
    return when (classifyRemoteFileKind(entry.name)) {
        RemoteFileKind.Text -> ManagementTexts.Files.TEXT_FILE.get()
        RemoteFileKind.Image -> ManagementTexts.Files.IMAGE_FILE.get()
        RemoteFileKind.Video -> ManagementTexts.Files.VIDEO_FILE.get()
        RemoteFileKind.Audio -> ManagementTexts.Files.AUDIO_FILE.get()
        RemoteFileKind.Binary -> ManagementTexts.Files.FILE.get()
    }
}

internal fun classifyRemoteFileKind(fileName: String): RemoteFileKind {
    val extension = fileName.substringAfterLast('.', "").lowercase(Locale.getDefault())
    return when (extension) {
        "png", "jpg", "jpeg", "gif", "webp", "bmp", "heic" -> RemoteFileKind.Image
        "mp4", "mkv", "webm", "mov", "3gp", "avi" -> RemoteFileKind.Video
        "mp3", "wav", "ogg", "m4a", "flac", "aac" -> RemoteFileKind.Audio
        else -> if (isEditableTextFile(fileName)) RemoteFileKind.Text else RemoteFileKind.Binary
    }
}

internal fun isLikelyTextContent(file: File): Boolean {
    val bytes =
        runCatching { file.inputStream().use { input -> readAtMostBytesCompat(input, 2048) } }.getOrNull()
            ?: return false
    if (bytes.isEmpty()) return true

    val controlCount =
        bytes.count { byte ->
            val value = byte.toInt() and 0xFF
            value == 0 || (value < 0x09) || (value in 0x0E..0x1F)
        }
    return controlCount <= (bytes.size / 20).coerceAtLeast(1)
}

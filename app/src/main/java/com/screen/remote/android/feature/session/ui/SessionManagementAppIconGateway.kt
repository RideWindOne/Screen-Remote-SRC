package com.screen.remote.android.feature.session.ui

import android.content.Context
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.snapshots.Snapshot
import com.screen.remote.android.core.common.util.compat.putIfAbsentCompat
import com.screen.remote.android.core.i18n.ManagementTexts
import com.screen.remote.android.infrastructure.adb.connection.AdbConnection
import dadb.helper.RemoteAppField
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal suspend fun warmCachedAppPresentations(
    context: Context,
    entries: List<AppInventoryEntry>,
    packageNameOnlyMode: Boolean,
): List<String> =
    withContext(Dispatchers.IO) {
        if (packageNameOnlyMode) {
            return@withContext emptyList()
        }

        entries
            .filterNot(SessionManagementAppCache::hasValidIcon)
            .mapNotNull { entry ->
                if (!SessionManagementAppCache.iconMetadataMatches(entry)) {
                    return@mapNotNull null
                }
                val iconFile = getAppIconFile(context, entry.packageName)
                if (!iconFile.exists()) {
                    return@mapNotNull null
                }
                val bitmap = runCatching { BitmapFactory.decodeFile(iconFile.absolutePath) }.getOrNull()
                    ?: return@mapNotNull null
                SessionManagementAppCache.updateIcon(entry.packageName, bitmap)
                entry.packageName
            }
    }

internal suspend fun warmAndPrefetchAppPresentations(
    context: Context,
    entries: List<AppInventoryEntry>,
) {
    warmCachedAppPresentations(context, entries, packageNameOnlyMode = false)
    val missingIconApps = entries.filterNot(SessionManagementAppCache::hasValidIcon)
    if (missingIconApps.isEmpty()) return

    val helperJar = withContext(Dispatchers.IO) { ensureLocalDadbHelperJar(context) }
    prefetchAppIconsWithHelper(context, missingIconApps, helperJar)
}

internal suspend fun prefetchAppIconsWithHelper(
    context: Context,
    entries: List<AppInventoryEntry>,
    helperJar: File,
    onChunkApplied: suspend (List<String>) -> Unit = {},
): Int =
    withContext(Dispatchers.IO) {
        val helperGateway = AppIconHelperGateway.current(helperJar) ?: return@withContext 0
        val allUpdatedMetadata = linkedMapOf<String, AppIconCacheMetadata>()
        entries
            .chunked(APP_HELPER_BATCH_SIZE)
            .chunked(APP_HELPER_CONCURRENCY)
            .sumOf { wave ->
                coroutineScope {
                    wave
                        .map { chunk ->
                            async {
                                runCatching {
                                    prefetchAppIconChunkWithHelper(
                                        context = context,
                                        helperGateway = helperGateway,
                                        chunk = chunk,
                                    )
                                }.onFailure { error ->
                                    if (error is CancellationException) throw error
                                    com.screen.remote.android.core.common.manager.LogManager.w(
                                        com.screen.remote.android.core.common.LogTags.ADB_CONNECTION,
                                        "App icon helper batch failed for ${chunk.size} apps. reason=${error.message}",
                                    )
                                }.getOrNull()
                            }
                        }.awaitAll()
                        .filterNotNull()
                        .sumOf { result ->
                            if (result.updatedMetadata.isNotEmpty()) {
                                SessionManagementAppCache.updateIconMetadataBatch(
                                    entries = result.updatedMetadata,
                                )
                                allUpdatedMetadata.putAll(result.updatedMetadata)
                                withContext(Dispatchers.Main) {
                                    onChunkApplied(result.updatedPackages)
                                }
                            }
                            result.fetchedCount
                        }
                }
            }.also {
                if (allUpdatedMetadata.isNotEmpty()) {
                    SessionManagementAppCache.persistIconMetadata(context)
                }
            }
    }

internal suspend fun prefetchAppIconChunkWithHelper(
    context: Context,
    helperGateway: AppIconHelperGateway,
    chunk: List<AppInventoryEntry>,
): AppIconChunkResult {
    val result = helperGateway.loadIconBatch(chunk.map(AppInventoryEntry::packageName))

    val updatedMetadata = linkedMapOf<String, AppIconCacheMetadata>()
    val updatedPackages = mutableListOf<String>()

    result.entries.forEach { remoteIcon ->
        updatedMetadata[remoteIcon.packageName] =
            AppIconCacheMetadata(
                versionCode = remoteIcon.versionCode,
                versionName = remoteIcon.versionName,
                lastUpdateTime = remoteIcon.lastUpdateTime,
                renderSizePx = APP_ICON_RENDER_SIZE_PX,
                renderRevision = APP_ICON_RENDER_REVISION,
            )
        sanitizeAppTitle(remoteIcon.label, remoteIcon.packageName)
            .takeIf(String::isNotBlank)
            ?.let { title -> SessionManagementAppCache.updateAppTitle(remoteIcon.packageName, title) }
        updatedPackages += remoteIcon.packageName

        val imageBytes = remoteIcon.imageBytes
        val iconFile = getAppIconFile(context, remoteIcon.packageName)
        iconFile.parentFile?.mkdirs()
        iconFile.writeBytes(imageBytes)
        val bitmap =
            BitmapFactory.decodeByteArray(
                imageBytes,
                0,
                imageBytes.size,
            )
        SessionManagementAppCache.updateIcon(remoteIcon.packageName, bitmap)
    }

    return AppIconChunkResult(
        fetchedCount = updatedPackages.size,
        updatedMetadata = updatedMetadata,
        updatedPackages = updatedPackages,
    )
}
internal fun loadLocalInstalledApps(context: Context): List<LocalInstalledApp> {
    val packageManager = context.packageManager
    return packageManager
        .getInstalledApplications(0)
        .asSequence()
        .mapNotNull { applicationInfo ->
            val apkPaths =
                collectInstalledApkPaths(
                    sourceDir = applicationInfo.sourceDir,
                    splitSourceDirs = applicationInfo.splitSourceDirs,
                )
            if (apkPaths.isEmpty()) {
                return@mapNotNull null
            }
            LocalInstalledApp(
                label = applicationInfo.loadLabel(packageManager).toString().ifBlank { applicationInfo.packageName },
                packageName = applicationInfo.packageName,
                apkPaths = apkPaths,
                isSystemApp = applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0,
            )
        }.sortedWith(
            compareBy<LocalInstalledApp> { it.label.lowercase(Locale.getDefault()) }
                .thenBy { it.packageName },
        ).toList()
}

internal fun collectInstalledApkPaths(
    sourceDir: String?,
    splitSourceDirs: Array<String>?,
    isFile: (String) -> Boolean = { path -> File(path).isFile },
): List<String> =
    (listOfNotNull(sourceDir) + splitSourceDirs.orEmpty())
        .distinct()
        .filter(isFile)

@Volatile
private var cachedLocalDadbHelperJar: File? = null

internal fun ensureLocalDadbHelperJar(context: Context): File {
    cachedLocalDadbHelperJar?.takeIf { it.isFile && it.length() > 0L }?.let { return it }
    val helperDir = File(context.filesDir, "dadb-helpers").apply { mkdirs() }
    val helperFile = File(helperDir, DADB_HELPER_ASSET_NAME)
    if (!helperFile.isFile || helperFile.length() == 0L) {
        context.assets.open(DADB_HELPER_ASSET_NAME).use { input ->
            helperFile.outputStream().use { output -> input.copyTo(output) }
        }
    }
    return helperFile.also { cachedLocalDadbHelperJar = it }
}

internal class AppIconHelperGateway(
    private val connection: AdbConnection,
    private val helperJar: File,
) {
    suspend fun loadIconBatch(packageNames: List<String>) =
        connection
            .loadAppIconBatchWithHelper(
                packageNames = packageNames,
                localHelperJar = helperJar,
            ).getOrThrow()

    companion object {
        fun current(helperJar: File): AppIconHelperGateway? =
            SessionManagementAdbConnection
                .current()
                ?.let { connection -> AppIconHelperGateway(connection, helperJar) }

    }
}

internal fun sha256(bytes: ByteArray): String =
    MessageDigest
        .getInstance("SHA-256")
        .digest(bytes)
        .joinToString(separator = "") { byte -> "%02x".format(byte) }

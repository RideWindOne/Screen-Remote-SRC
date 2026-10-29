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

internal fun resolveAppListTitle(
    entry: AppInventoryEntry,
    packageNameOnlyMode: Boolean,
): String {
    if (packageNameOnlyMode) {
        return entry.packageName
    }
    return SessionManagementAppCache.appTitle(entry.packageName, entry.appTitle)
}

internal fun sanitizeAppTitle(
    rawTitle: String?,
    packageName: String,
): String {
    val title = rawTitle?.trim().orEmpty()
    if (title.isBlank()) return ""
    if (title == packageName) return ""
    val isLikelyPathLike =
        title.startsWith("package:") ||
            title.endsWith(".apk") ||
            title.contains("/") &&
            (title.contains("base.apk=") || title.contains(".apk"))
    if (isLikelyPathLike) {
        if (title.contains("=")) {
            val suffixAfterEquals = title.substringAfterLast("=").trim()
            return suffixAfterEquals.takeIf { it.isNotBlank() && it != packageName } ?: ""
        }
        return ""
    }
    return title
}

internal object SessionManagementAppCache {
    private var activeScopeKey: String? = null
    private var iconIndexPrepared = false
    private var snapshot: AppInventorySnapshot? = null
    private val filteredSnapshots = mutableMapOf<Set<AppListFilter>, AppInventorySnapshot>()
    private val detailCache = mutableMapOf<String, AppDetailSnapshot>()
    private val detailLoadMutexes = mutableMapOf<String, Mutex>()
    private val iconCache = mutableMapOf<String, Bitmap?>()
    private val iconMetadataCache = mutableMapOf<String, AppIconCacheMetadata>()
    private val titleCache = mutableMapOf<String, String>()
    private var iconHelperUnavailableReason: String? = null
    private var iconHelperDiagnosticsCaptured = false
    private var pipelineComplete = false
    private val revisionState = mutableIntStateOf(0)
    private val json =
        Json {
            ignoreUnknownKeys = true
            prettyPrint = false
        }

    fun selectScope(scopeKey: String) {
        synchronized(this) {
            if (activeScopeKey == scopeKey) return
            activeScopeKey = scopeKey
            snapshot = null
            filteredSnapshots.clear()
            detailCache.clear()
            detailLoadMutexes.clear()
            titleCache.clear()
            iconHelperUnavailableReason = null
            iconHelperDiagnosticsCaptured = false
            pipelineComplete = false
            bumpRevision()
        }
    }

    fun releaseScope(scopeKey: String) {
        synchronized(this) {
            if (activeScopeKey != scopeKey) return
            activeScopeKey = null
            snapshot = null
            filteredSnapshots.clear()
            detailCache.clear()
            detailLoadMutexes.clear()
            titleCache.clear()
            iconHelperUnavailableReason = null
            iconHelperDiagnosticsCaptured = false
            pipelineComplete = false
            bumpRevision()
        }
    }

    suspend fun prepareForSession(
        context: Context,
        scopeKey: String,
    ) {
        selectScope(scopeKey)
        val shouldLoad =
            synchronized(this) {
                !iconIndexPrepared
            }
        if (!shouldLoad) return

        val indexSnapshot = withContext(Dispatchers.IO) { readIconIndex(context) }
        synchronized(this) {
            if (!iconIndexPrepared) {
                indexSnapshot?.let { snapshot ->
                    iconMetadataCache.putAll(snapshot.entries)
                }
                iconIndexPrepared = true
            }
        }
    }

    fun snapshot(): AppInventorySnapshot? =
        synchronized(this) {
            snapshot
        }

    fun filteredSnapshot(filters: Set<AppListFilter>): AppInventorySnapshot? =
        synchronized(this) {
            filteredSnapshots[filters]
        }

    fun revision(): Int = revisionState.intValue

    fun isPipelineComplete(scopeKey: String): Boolean =
        synchronized(this) {
            activeScopeKey == scopeKey && pipelineComplete
        }

    fun isActiveScope(scopeKey: String): Boolean =
        synchronized(this) {
            activeScopeKey == scopeKey
        }

    fun markPipelineComplete(scopeKey: String) {
        synchronized(this) {
            if (activeScopeKey == scopeKey) {
                pipelineComplete = true
                bumpRevision()
            }
        }
    }

    fun markPipelineLoading(scopeKey: String) {
        synchronized(this) {
            if (activeScopeKey == scopeKey) {
                pipelineComplete = false
                bumpRevision()
            }
        }
    }

    fun updateSnapshot(value: AppInventorySnapshot) {
        synchronized(this) {
            snapshot = value
            value.apps.forEach { entry ->
                titleCache.putIfAbsentCompat(entry.packageName, entry.appTitle)
            }
            bumpRevision()
        }
    }

    fun updateFilteredSnapshot(
        filters: Set<AppListFilter>,
        value: AppInventorySnapshot,
    ) {
        synchronized(this) {
            value.apps.forEach { entry ->
                if (!iconMetadataMatchesLocked(entry)) {
                    iconCache.remove(entry.packageName)
                }
            }
            filteredSnapshots[filters.toSet()] = value
            snapshot = value
            value.apps.forEach { entry ->
                titleCache.putIfAbsentCompat(entry.packageName, entry.appTitle)
            }
            bumpRevision()
        }
    }

    fun replaceFilteredSnapshotAfterRefresh(
        filters: Set<AppListFilter>,
        value: AppInventorySnapshot,
    ) {
        synchronized(this) {
            filteredSnapshots.clear()
            detailCache.clear()
            value.apps.forEach { entry ->
                if (!iconMetadataMatchesLocked(entry)) {
                    iconCache.remove(entry.packageName)
                }
            }
            filteredSnapshots[filters.toSet()] = value
            snapshot = value
            value.apps.forEach { entry ->
                titleCache.putIfAbsentCompat(entry.packageName, entry.appTitle)
            }
            bumpRevision()
        }
    }

    fun cachedAppDetail(packageName: String): AppDetailSnapshot? =
        synchronized(this) {
            detailCache[packageName]
        }

    fun detailLoadMutex(packageName: String): Mutex =
        synchronized(this) {
            detailLoadMutexes.getOrPut(packageName) { Mutex() }
        }

    fun updateAppDetail(snapshot: AppDetailSnapshot) {
        synchronized(this) {
            detailCache[snapshot.packageName] = snapshot
            if (snapshot.appTitle.isNotBlank()) {
                titleCache[snapshot.packageName] = snapshot.appTitle
            }
            bumpRevision()
        }
    }

    fun updateAppDetails(snapshots: List<AppDetailSnapshot>) {
        synchronized(this) {
            snapshots.forEach { snapshot ->
                detailCache[snapshot.packageName] = snapshot
                if (snapshot.appTitle.isNotBlank()) {
                    titleCache[snapshot.packageName] = snapshot.appTitle
                }
            }
            bumpRevision()
        }
    }

    fun appTitle(
        packageName: String,
        fallback: String,
    ): String =
        synchronized(this) {
            sanitizeAppTitle(titleCache[packageName], packageName)
                .ifBlank { sanitizeAppTitle(fallback, packageName).ifBlank { guessAppTitle(packageName) } }
        }

    fun updateAppTitle(
        packageName: String,
        title: String,
    ) {
        synchronized(this) {
            if (title.isNotBlank() && titleCache[packageName] != title) {
                titleCache[packageName] = title
                bumpRevision()
            }
        }
    }

    private fun bumpRevision() {
        Snapshot.withMutableSnapshot {
            revisionState.intValue += 1
        }
    }

    fun cachedIcon(packageName: String): Bitmap? =
        synchronized(this) {
            iconCache[packageName]
        }

    fun hasValidIcon(entry: AppInventoryEntry): Boolean =
        synchronized(this) {
            iconCache[entry.packageName] != null && iconMetadataMatchesLocked(entry)
        }

    fun updateIcon(
        packageName: String,
        icon: Bitmap?,
    ) {
        synchronized(this) {
            iconCache[packageName] = icon
            bumpRevision()
        }
    }

    fun iconMetadataMatches(entry: AppInventoryEntry): Boolean =
        synchronized(this) {
            iconMetadataMatchesLocked(entry)
        }

    private fun iconMetadataMatchesLocked(entry: AppInventoryEntry): Boolean =
        iconMetadataCache[entry.packageName]?.matches(entry) == true

    private fun readIconIndex(context: Context): AppIconIndexSnapshot? {
        val file = getIconIndexFile(context)
        if (!file.exists()) return null
        return runCatching {
            json.decodeFromString<AppIconIndexSnapshot>(file.readText())
        }.getOrNull()
    }

    private fun writeIconIndex(context: Context) {
        val file = getIconIndexFile(context)
        file.parentFile?.mkdirs()
        file.writeText(
            json.encodeToString(
                AppIconIndexSnapshot(
                    entries = iconMetadataCache.toSortedMap(),
                ),
            ),
        )
    }

    fun updateIconMetadataBatch(
        entries: Map<String, AppIconCacheMetadata>,
    ) {
        synchronized(this) {
            iconMetadataCache.putAll(entries)
        }
    }

    fun persistIconMetadata(context: Context) {
        synchronized(this) {
            writeIconIndex(context)
        }
    }
}
internal fun getAppIconFile(
    context: Context,
    packageName: String,
): File {
    val iconDir =
        File(
            context.filesDir,
            com.screen.remote.android.core.common.constants.FilePathConstants.APP_ICONS_DIR,
        )
    if (!iconDir.exists()) {
        iconDir.mkdirs()
    }
    return File(iconDir, "${sanitizeAppIconFileName(packageName)}.webp")
}

internal fun getIconIndexFile(context: Context): File =
    File(
        File(context.filesDir, com.screen.remote.android.core.common.constants.FilePathConstants.APP_ICONS_DIR),
        "index.json",
    )
internal fun sanitizeAppIconFileName(packageName: String): String = packageName.replace(':', '_')


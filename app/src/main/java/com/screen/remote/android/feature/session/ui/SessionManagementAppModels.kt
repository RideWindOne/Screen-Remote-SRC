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

internal data class AppInventoryEntry(
    val packageName: String,
    val appTitle: String,
    val isSystemApp: Boolean,
    val apkPath: String,
    val isEnabled: Boolean,
    val versionCode: Long = 0L,
    val versionName: String = "",
    val lastUpdateTime: Long = 0L,
    val apkSizeBytes: Long? = null,
)

internal data class LocalInstalledApp(
    val label: String,
    val packageName: String,
    val apkPaths: List<String>,
    val isSystemApp: Boolean,
)

internal data class AppInventorySnapshot(
    val isLoading: Boolean,
    val apps: List<AppInventoryEntry>,
    val shizukuInstalled: Boolean,
    val errorMessage: String? = null,
) {
    val packages: List<String>
        get() = apps.map { it.packageName }

    companion object {
        fun loading(): AppInventorySnapshot =
            AppInventorySnapshot(
                isLoading = true,
                apps = emptyList(),
                shizukuInstalled = false,
            )
    }
}

internal enum class AppListFilter(
    private val text: com.screen.remote.android.core.i18n.TextPair,
) {
    ShowSystemApps(ManagementTexts.Apps.SHOW_SYSTEM_APPS),
    ShowUserApps(ManagementTexts.Apps.SHOW_USER_APPS),
    ShowEnabledApps(ManagementTexts.Apps.SHOW_ENABLED_APPS),
    ShowDisabledApps(ManagementTexts.Apps.SHOW_DISABLED_APPS),
    ;

    val label: String
        get() = text.get()

    companion object {
        val defaultSelection: Set<AppListFilter> =
            setOf(
                ShowUserApps,
                ShowEnabledApps,
            )
    }
}

internal enum class AppListSort(
    val text: com.screen.remote.android.core.i18n.TextPair,
) {
    Title(ManagementTexts.Apps.SORT_BY_APP_NAME),
    Package(ManagementTexts.Apps.SORT_BY_PACKAGE),
    EnabledState(ManagementTexts.Apps.SORT_BY_ENABLED_STATE),
    Size(ManagementTexts.Apps.SORT_BY_SIZE),
}

internal val AppListSort.label: String
    get() = text.get()

internal data class AppListSortSelection(
    val sort: AppListSort = AppListSort.Title,
    val ascending: Boolean = true,
) {
    fun select(selectedSort: AppListSort): AppListSortSelection =
        if (sort == selectedSort) {
            copy(ascending = !ascending)
        } else {
            AppListSortSelection(sort = selectedSort, ascending = true)
        }
}

@Serializable
internal data class AppIconCacheMetadata(
    val versionCode: Long,
    val versionName: String,
    val lastUpdateTime: Long,
    val renderSizePx: Int,
    val renderRevision: Int,
)

internal const val APP_ICON_RENDER_SIZE_PX = 96
internal const val APP_ICON_RENDER_REVISION = 3

internal fun AppIconCacheMetadata.matches(entry: AppInventoryEntry): Boolean =
    entry.lastUpdateTime > 0L &&
        renderSizePx == APP_ICON_RENDER_SIZE_PX &&
        renderRevision == APP_ICON_RENDER_REVISION &&
        versionCode == entry.versionCode &&
        versionName == entry.versionName &&
        lastUpdateTime == entry.lastUpdateTime

@Serializable
internal data class AppIconIndexSnapshot(
    val entries: Map<String, AppIconCacheMetadata> = emptyMap(),
)
internal data class AppDetailSnapshot(
    val isLoading: Boolean,
    val appTitle: String,
    val packageName: String,
    val apkSize: String,
    val versionName: String,
    val versionCode: String,
    val nativeAbis: String,
    val uid: String,
    val isEnabled: Boolean,
    val isSystemApp: Boolean,
    val minSdk: String,
    val targetSdk: String,
    val apkPath: String,
    val firstInstallTime: String,
    val lastUpdateTime: String,
    val errorMessage: String? = null,
    val fieldErrors: Map<String, String> = emptyMap(),
) {
    companion object {
        fun loading(packageName: String): AppDetailSnapshot =
            AppDetailSnapshot(
                isLoading = true,
                appTitle = guessAppTitle(packageName),
                packageName = packageName,
                apkSize = "",
                versionName = "",
                versionCode = "",
                nativeAbis = "",
                uid = "",
                isEnabled = true,
                isSystemApp = false,
                minSdk = "",
                targetSdk = "",
                apkPath = "",
                firstInstallTime = "",
                lastUpdateTime = "",
            )

        fun loading(entry: AppInventoryEntry): AppDetailSnapshot =
            AppDetailSnapshot(
                isLoading = true,
                appTitle = resolveAppListTitle(entry, packageNameOnlyMode = false),
                packageName = entry.packageName,
                apkSize = entry.apkSizeBytes?.let(::formatAppSize).orEmpty(),
                versionName = entry.versionName,
                versionCode = entry.versionCode.takeIf { it > 0L }?.toString().orEmpty(),
                nativeAbis = "",
                uid = "",
                isEnabled = entry.isEnabled,
                isSystemApp = entry.isSystemApp,
                minSdk = "",
                targetSdk = "",
                apkPath = entry.apkPath,
                firstInstallTime = "",
                lastUpdateTime = formatAppTimestamp(entry.lastUpdateTime),
            )
    }
}
internal data class RemoteAppPresentation(
    val title: String,
    val icon: Bitmap?,
)

internal const val DADB_HELPER_ASSET_NAME = "dadb-helper.jar"
internal const val APP_HELPER_BATCH_SIZE = 50
internal const val APP_HELPER_CONCURRENCY = 3

internal data class AppIconChunkResult(
    val fetchedCount: Int,
    val updatedMetadata: Map<String, AppIconCacheMetadata>,
    val updatedPackages: List<String>,
)

internal suspend fun loadCachedAppPresentation(
    context: Context,
    entry: AppInventoryEntry,
    packageNameOnlyMode: Boolean,
): RemoteAppPresentation =
    withContext(Dispatchers.IO) {
        val resolvedTitle =
            if (packageNameOnlyMode) {
                entry.packageName
            } else {
                SessionManagementAppCache.appTitle(entry.packageName, entry.appTitle)
            }

        if (packageNameOnlyMode) {
            return@withContext RemoteAppPresentation(
                title = resolvedTitle,
                icon = SessionManagementAppCache.cachedIcon(entry.packageName),
            )
        }

        val cachedIcon = SessionManagementAppCache.cachedIcon(entry.packageName)
        if (cachedIcon != null && SessionManagementAppCache.iconMetadataMatches(entry)) {
            return@withContext RemoteAppPresentation(
                title = resolvedTitle,
                icon = cachedIcon,
            )
        }

        val iconFile = getAppIconFile(context, entry.packageName)
        val bitmap =
            if (SessionManagementAppCache.iconMetadataMatches(entry) && iconFile.exists()) {
                runCatching { BitmapFactory.decodeFile(iconFile.absolutePath) }.getOrNull()
            } else {
                null
            }
        if (bitmap != null) {
            SessionManagementAppCache.updateIcon(entry.packageName, bitmap)
        }

        RemoteAppPresentation(
            title = resolvedTitle,
            icon = bitmap,
        )
    }

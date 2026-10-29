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

internal suspend fun loadAppInventorySnapshot(
    context: Context,
    includeSystemApps: Boolean,
): AppInventorySnapshot {
    return runCatching {
        val remoteApps =
            queryAppDataWithHelper(
                context = context,
                includeUser = true,
                includeSystem = includeSystemApps,
                includeEnabled = true,
                includeDisabled = true,
                fields = setOf("list"),
            )
        val apps = remoteApps.map(::remoteAppDataToInventoryEntry)
        AppInventorySnapshot(
            isLoading = false,
            apps = apps,
            shizukuInstalled = apps.any { it.packageName == "moe.shizuku.privileged.api" },
        )
    }.getOrElse { error ->
        if (error is CancellationException) throw error
        AppInventorySnapshot.loading().copy(
            isLoading = false,
            errorMessage = error.message ?: ManagementTexts.Apps.APP_LIST_LOAD_FAILED.get(),
        )
    }
}

internal suspend fun queryAppDataWithHelper(
    context: Context,
    includeUser: Boolean,
    includeSystem: Boolean,
    includeEnabled: Boolean,
    includeDisabled: Boolean,
    fields: Set<String>,
    packageNames: Set<String> = emptySet(),
): List<dadb.helper.RemoteAppData> {
    val connection =
        SessionManagementAdbConnection.current()
            ?: error(ManagementTexts.Apps.NO_CONNECTION_FOR_APP_LIST.get())
    val helperJar = withContext(Dispatchers.IO) { ensureLocalDadbHelperJar(context) }
    val requestFields = fields.toSet()
    val primaryResult =
        connection
            .loadAppsWithHelper(
                includeUser = includeUser,
                includeSystem = includeSystem,
                includeEnabled = includeEnabled,
                includeDisabled = includeDisabled,
                fields = requestFields,
                packageNames = packageNames,
                localHelperJar = helperJar,
            )
    return primaryResult.getOrElse { error ->
        if (error is CancellationException) throw error
        throw error
    }
        .also { apps ->
            val partialFailures = apps.count { it.errors.isNotEmpty() }
            if (partialFailures > 0) {
                com.screen.remote.android.core.common.manager.LogManager.w(
                    com.screen.remote.android.core.common.LogTags.ADB_CONNECTION,
                    "App data helper completed with partial failures for $partialFailures of ${apps.size} apps",
                )
            }
        }
}

internal fun remoteAppDataToInventoryEntry(
    app: dadb.helper.RemoteAppData,
    fallback: AppInventoryEntry? = null,
): AppInventoryEntry =
    AppInventoryEntry(
        packageName = app.packageName,
        appTitle =
            app.valueOrFallback(
                field = RemoteAppField.Label,
                value = sanitizeAppTitle(app.label, app.packageName),
                missingValue = "",
                fallbackValue = fallback?.appTitle,
            ).ifBlank { guessAppTitle(app.packageName) },
        isSystemApp =
            app.valueOrFallback(RemoteAppField.SystemApp, app.systemApp, false, fallback?.isSystemApp),
        apkPath =
            app.valueOrFallback(RemoteAppField.SourceDir, app.sourceDir, "", fallback?.apkPath),
        isEnabled =
            app.valueOrFallback(RemoteAppField.Enabled, app.enabled, false, fallback?.isEnabled),
        versionCode =
            app.valueOrFallback(RemoteAppField.VersionCode, app.versionCode, 0L, fallback?.versionCode),
        versionName =
            app.valueOrFallback(RemoteAppField.VersionName, app.versionName, "", fallback?.versionName),
        lastUpdateTime =
            app.valueOrFallback(RemoteAppField.LastUpdateTime, app.lastUpdateTime, 0L, fallback?.lastUpdateTime),
        apkSizeBytes =
            app.valueOrFallback(
                field = RemoteAppField.ApkSizeBytes,
                value = app.apkSizeBytes.takeIf { it > 0L },
                missingValue = null,
                fallbackValue = fallback?.apkSizeBytes,
            ),
    )

internal fun remoteAppDataToDetailSnapshot(
    app: dadb.helper.RemoteAppData,
    fallback: AppDetailSnapshot? = null,
): AppDetailSnapshot =
    AppDetailSnapshot(
        isLoading = false,
        appTitle =
            app.valueOrFallback(
                field = RemoteAppField.Label,
                value = sanitizeAppTitle(app.label, app.packageName),
                missingValue = "",
                fallbackValue = fallback?.appTitle,
            ).ifBlank { guessAppTitle(app.packageName) },
        packageName = app.packageName,
        apkSize =
            app.valueOrFallback(
                RemoteAppField.ApkSizeBytes,
                app.apkSizeBytes.takeIf { it > 0L }?.let(::formatAppSize).orEmpty(),
                "",
                fallback?.apkSize,
            ),
        versionName =
            app.valueOrFallback(RemoteAppField.VersionName, app.versionName, "", fallback?.versionName),
        versionCode =
            app.valueOrFallback(
                RemoteAppField.VersionCode,
                app.versionCode.toString(),
                "",
                fallback?.versionCode,
            ),
        nativeAbis =
            app.valueOrFallback(
                RemoteAppField.NativeAbis,
                app.nativeAbis.replace(",", ", "),
                "",
                fallback?.nativeAbis,
            ),
        uid =
            app.valueOrFallback(RemoteAppField.Uid, app.uid.toString(), "", fallback?.uid),
        isEnabled =
            app.valueOrFallback(RemoteAppField.Enabled, app.enabled, false, fallback?.isEnabled),
        isSystemApp =
            app.valueOrFallback(RemoteAppField.SystemApp, app.systemApp, false, fallback?.isSystemApp),
        minSdk =
            app.valueOrFallback(
                RemoteAppField.MinSdk,
                app.minSdk.takeIf { it > 0 }?.toString().orEmpty(),
                "",
                fallback?.minSdk,
            ),
        targetSdk =
            app.valueOrFallback(
                RemoteAppField.TargetSdk,
                app.targetSdk.takeIf { it > 0 }?.toString().orEmpty(),
                "",
                fallback?.targetSdk,
            ),
        apkPath =
            app.valueOrFallback(RemoteAppField.SourceDir, app.sourceDir, "", fallback?.apkPath),
        firstInstallTime =
            app.valueOrFallback(
                RemoteAppField.FirstInstallTime,
                formatAppTimestamp(app.firstInstallTime),
                "",
                fallback?.firstInstallTime,
            ),
        lastUpdateTime =
            app.valueOrFallback(
                RemoteAppField.LastUpdateTime,
                formatAppTimestamp(app.lastUpdateTime),
                "",
                fallback?.lastUpdateTime,
            ),
        fieldErrors =
            app.fieldResults.mapNotNull { (field, result) ->
                when (result.status) {
                    dadb.helper.RemoteAppFieldStatus.Value -> null
                    dadb.helper.RemoteAppFieldStatus.Missing -> field.wireName to ""
                    dadb.helper.RemoteAppFieldStatus.Error -> field.wireName to result.errorReason.orEmpty()
                }
            }.toMap(),
    )

internal fun <T> dadb.helper.RemoteAppData.valueOrFallback(
    field: RemoteAppField,
    value: T,
    missingValue: T,
    fallbackValue: T?,
): T =
    when {
        hasValue(field) -> value
        isMissing(field) -> missingValue
        else -> fallbackValue ?: missingValue
    }

internal suspend fun loadAppDetailsWithHelper(
    context: Context,
    apps: List<AppInventoryEntry>,
    includeUser: Boolean,
    includeSystem: Boolean,
    includeEnabled: Boolean,
    includeDisabled: Boolean,
): List<dadb.helper.RemoteAppData> =
    coroutineScope {
        apps
            .chunked(APP_HELPER_BATCH_SIZE)
            .chunked(APP_HELPER_CONCURRENCY)
            .flatMap { wave ->
                val waveResults =
                    wave
                        .map { chunk ->
                            async {
                                runCatching {
                                    queryAppDataWithHelper(
                                        context = context,
                                        includeUser = includeUser,
                                        includeSystem = includeSystem,
                                        includeEnabled = includeEnabled,
                                        includeDisabled = includeDisabled,
                                        fields = setOf("details"),
                                        packageNames = chunk.mapTo(linkedSetOf(), AppInventoryEntry::packageName),
                                    )
                                }.onFailure { error ->
                                    if (error is CancellationException) throw error
                                    com.screen.remote.android.core.common.manager.LogManager.w(
                                        com.screen.remote.android.core.common.LogTags.ADB_CONNECTION,
                                        "App detail helper batch failed for ${chunk.size} apps. reason=${error.message}",
                                    )
                                }.getOrDefault(emptyList())
                            }
                        }.awaitAll()
                        .flatten()
                if (waveResults.isNotEmpty()) {
                    SessionManagementAppCache.updateAppDetails(
                        waveResults.map { app ->
                            remoteAppDataToDetailSnapshot(
                                app = app,
                                fallback = SessionManagementAppCache.cachedAppDetail(app.packageName),
                            )
                        },
                    )
                }
                waveResults
            }
    }

internal val sessionManagementAppPipelineMutex = Mutex()

/**
 * The single entry point for application data. Results are deliberately published in three
 * stages: publish the basic package inventory first, then load icons and full details concurrently.
 */
internal suspend fun loadSessionManagementAppData(
    context: Context,
    scopeKey: String,
    selectedFilters: Set<AppListFilter>,
    forceRefresh: Boolean = false,
) {
    sessionManagementAppPipelineMutex.withLock {
        SessionManagementAppCache.prepareForSession(context, scopeKey)
        if (!forceRefresh) {
            SessionManagementAppCache.filteredSnapshot(selectedFilters)?.let { cached ->
                SessionManagementAppCache.updateSnapshot(cached)
                SessionManagementAppCache.markPipelineComplete(scopeKey)
                return@withLock
            }
        }
        SessionManagementAppCache.markPipelineLoading(scopeKey)
        val includeUser = AppListFilter.ShowUserApps in selectedFilters
        val includeSystem = AppListFilter.ShowSystemApps in selectedFilters
        val includeEnabled = AppListFilter.ShowEnabledApps in selectedFilters
        val includeDisabled = AppListFilter.ShowDisabledApps in selectedFilters
        if ((!includeUser && !includeSystem) || (!includeEnabled && !includeDisabled)) {
            SessionManagementAppCache.updateFilteredSnapshot(
                selectedFilters,
                AppInventorySnapshot(false, emptyList(), shizukuInstalled = false),
            )
            SessionManagementAppCache.markPipelineComplete(scopeKey)
            return@withLock
        }

        val inventoryResult =
            runCatching {
                queryAppDataWithHelper(
                    context = context,
                    includeUser = includeUser,
                    includeSystem = includeSystem,
                    includeEnabled = includeEnabled,
                    includeDisabled = includeDisabled,
                    fields = setOf("list"),
                )
            }
        val inventoryApps = inventoryResult.getOrElse { error ->
            if (error is CancellationException) throw error
            val previousSnapshot = SessionManagementAppCache.snapshot().takeIf { forceRefresh }
            SessionManagementAppCache.updateSnapshot(
                (previousSnapshot ?: AppInventorySnapshot.loading()).copy(
                    isLoading = false,
                    errorMessage = error.message ?: ManagementTexts.Apps.APP_LIST_LOAD_FAILED.get(),
                ),
            )
            SessionManagementAppCache.markPipelineComplete(scopeKey)
            return@withLock
        }
        if (!SessionManagementAppCache.isActiveScope(scopeKey)) return@withLock

        val apps = inventoryApps.map(::remoteAppDataToInventoryEntry)
        val refreshedSnapshot =
            AppInventorySnapshot(
                isLoading = false,
                apps = apps,
                shizukuInstalled = apps.any { it.packageName == "moe.shizuku.privileged.api" },
            )
        if (forceRefresh) {
            SessionManagementAppCache.replaceFilteredSnapshotAfterRefresh(selectedFilters, refreshedSnapshot)
        } else {
            SessionManagementAppCache.updateFilteredSnapshot(selectedFilters, refreshedSnapshot)
        }

        val detailApps =
            coroutineScope {
                val iconJob =
                    async {
                        runCatching { warmAndPrefetchAppPresentations(context, apps) }
                            .onFailure { error -> if (error is CancellationException) throw error }
                    }
                val detailJob =
                    async {
                        loadAppDetailsWithHelper(
                            context = context,
                            apps = apps,
                            includeUser = includeUser,
                            includeSystem = includeSystem,
                            includeEnabled = includeEnabled,
                            includeDisabled = includeDisabled,
                        )
                    }
                iconJob.await()
                detailJob.await()
            }
        if (!SessionManagementAppCache.isActiveScope(scopeKey)) return@withLock

        if (detailApps.isNotEmpty()) {
            val detailsByPackage = detailApps.associateBy(dadb.helper.RemoteAppData::packageName)
            val detailedApps =
                apps.map { entry ->
                    detailsByPackage[entry.packageName]
                        ?.let { app -> remoteAppDataToInventoryEntry(app, fallback = entry) }
                        ?: entry
                }
            SessionManagementAppCache.updateFilteredSnapshot(
                selectedFilters,
                AppInventorySnapshot(
                    isLoading = false,
                    apps = detailedApps,
                    shizukuInstalled = detailedApps.any { it.packageName == "moe.shizuku.privileged.api" },
                ),
            )
        }
        SessionManagementAppCache.markPipelineComplete(scopeKey)
    }
}

internal fun formatAppTimestamp(timestamp: Long): String =
    timestamp.takeIf { it > 0L }?.let {
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(it))
    }.orEmpty()

internal fun guessAppTitle(packageName: String): String {
    val normalized = packageName.substringBefore(':')
    val exactPredefined =
        mapOf(
            "moe.shizuku.privileged.api" to "Shizuku",
            "me.piebridge.brevent" to "Brevent",
            "com.catchingnow.icebox" to "Ice Box",
        )
    exactPredefined[normalized]?.let { return it }

    val key = normalized.substringAfterLast('.').lowercase(Locale.getDefault())
    val predefined =
        mapOf(
            "android" to ManagementTexts.Apps.ANDROID_SYSTEM.get(),
            "settings" to ManagementTexts.Apps.SETTINGS_APP.get(),
            "systemui" to ManagementTexts.Apps.SYSTEM_UI.get(),
            "vending" to "Google Play Store",
            "documentsui" to ManagementTexts.Apps.DOCUMENTS.get(),
            "packageinstaller" to ManagementTexts.Apps.PACKAGE_INSTALLER.get(),
            "launcher" to ManagementTexts.Apps.LAUNCHER.get(),
            "oneuihome" to ManagementTexts.Apps.ONE_UI_HOME.get(),
            "permissioncontroller" to ManagementTexts.Apps.PERMISSION_CONTROLLER.get(),
            "bluetooth" to ManagementTexts.Apps.BLUETOOTH.get(),
            "phone" to ManagementTexts.Apps.PHONE.get(),
            "contacts" to ManagementTexts.Apps.CONTACTS.get(),
            "camera" to ManagementTexts.Apps.CAMERA.get(),
            "gallery" to ManagementTexts.Apps.GALLERY.get(),
            "music" to ManagementTexts.Apps.MUSIC.get(),
            "video" to ManagementTexts.Apps.VIDEO.get(),
        )

    predefined[key]?.let { return it }

    val genericSuffixes =
        setOf(
            "app",
            "apps",
            "api",
            "android",
            "cn",
            "com",
            "client",
            "core",
            "debug",
            "helper",
            "impl",
            "io",
            "main",
            "me",
            "mobile",
            "net",
            "org",
            "privileged",
            "release",
            "service",
            "services",
            "tv",
            "ui",
        )
    val meaningfulToken =
        normalized
            .split(Regex("[._-]+"))
            .asReversed()
            .firstOrNull { token ->
                val lower = token.lowercase(Locale.getDefault())
                token.isNotBlank() && token.length > 2 && lower !in genericSuffixes
            }

    val lastToken = normalized.substringAfterLast('.').ifBlank { normalized }
    val fallback =
        meaningfulToken
            ?: lastToken.takeIf { token ->
                token.lowercase(Locale.getDefault()) !in genericSuffixes && token.length > 2
            }
            ?: normalized
    return fallback.replaceFirstChar { char ->
        if (char.isLowerCase()) {
            char.titlecase(Locale.getDefault())
        } else {
            char.toString()
        }
    }
}
internal suspend fun loadAppDetailSnapshot(
    context: Context,
    entry: AppInventoryEntry,
): AppDetailSnapshot {
    val loadMutex = SessionManagementAppCache.detailLoadMutex(entry.packageName)
    return loadMutex.withLock {
        val cachedDetail = SessionManagementAppCache.cachedAppDetail(entry.packageName)
        cachedDetail?.takeIf { it.fieldErrors.isEmpty() }?.let { cached ->
            return@withLock cached
        }

        runCatching {
            val app =
                queryAppDataWithHelper(
                    context = context,
                    includeUser = true,
                    includeSystem = true,
                    includeEnabled = true,
                    includeDisabled = true,
                    fields = setOf("list", "details"),
                    packageNames = setOf(entry.packageName),
                ).firstOrNull()
                    ?: error("Helper returned no app data for ${entry.packageName}")
            remoteAppDataToDetailSnapshot(
                app = app,
                fallback = cachedDetail ?: AppDetailSnapshot.loading(entry).copy(isLoading = false),
            ).also(SessionManagementAppCache::updateAppDetail)
        }.getOrElse { error ->
            if (error is CancellationException) throw error
            AppDetailSnapshot.loading(entry).copy(
                isLoading = false,
                errorMessage = error.message ?: ManagementTexts.Apps.APP_DETAILS_LOAD_FAILED.get(),
            )
        }
    }
}

internal fun parseAppDetailFields(text: String): Map<String, String> {
    val supportedKeys = setOf("versionName", "minSdk", "targetSdk", "firstInstallTime", "lastUpdateTime")
    return Regex("""(?:^|\s)([A-Za-z]+)=([^\s]+)""", setOf(RegexOption.MULTILINE))
        .findAll(text)
        .map { match -> match.groupValues[1] to match.groupValues[2] }
        .filter { (key, _) -> key in supportedKeys }
        .toMap()
}

internal fun formatAppSize(bytes: Long): String {
    val mb = bytes / 1024.0 / 1024.0
    if (mb < 1024.0) {
        return String.format(Locale.US, "%.2f M", mb)
    }
    return String.format(Locale.US, "%.2f G", mb / 1024.0)
}

internal fun runningPackagesFromProcessNames(processNames: Iterable<String>): Set<String> =
    processNames
        .asSequence()
        .map { it.substringBefore(':').trim() }
        .filter { packageName ->
            packageName.contains('.') &&
                packageName.none(Char::isWhitespace) &&
                packageName.all { character -> character.isLetterOrDigit() || character == '.' || character == '_' }
        }.toSet()

internal suspend fun loadRunningAppPackages(context: Context): Result<Set<String>> {
    val connection =
        SessionManagementAdbConnection.current()
            ?: return Result.failure(IllegalStateException(ManagementTexts.Apps.NO_ADB_CONNECTION_AVAILABLE.get()))
    return runCatching {
        val helperJar = withContext(Dispatchers.IO) { ensureLocalDadbHelperJar(context) }
        connection
            .loadProcessesWithHelper(localHelperJar = helperJar)
            .getOrThrow()
            .map { it.name }
            .let(::runningPackagesFromProcessNames)
    }
}

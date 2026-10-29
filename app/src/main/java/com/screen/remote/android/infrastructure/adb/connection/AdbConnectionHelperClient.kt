package com.screen.remote.android.infrastructure.adb.connection

import com.screen.remote.android.core.common.LogTags
import com.screen.remote.android.core.common.manager.LogManager
import com.screen.remote.android.core.common.manager.LogManager.dManagement
import dadb.Dadb
import dadb.helper.RemoteAppData
import dadb.helper.RemoteAppIconBatchData
import dadb.helper.RemoteDeviceSnapshot
import dadb.helper.RemoteDirectoryEntry
import dadb.helper.RemoteHelperFileState
import dadb.helper.RemoteProcessEntry
import dadb.helper.RemoteScreenshotStream
import dadb.helper.RemoteTouchStream
import dadb.helper.injectRemoteTextWithHelper
import dadb.helper.loadAppIconBatchWithHelper
import dadb.helper.loadAppsWithHelper
import dadb.helper.loadDeviceSnapshotWithHelper
import dadb.helper.loadDirectoryWithHelper
import dadb.helper.loadProcessesWithHelper
import dadb.helper.openRemoteScreenshotStreamWithHelper
import dadb.helper.openRemoteTouchStreamWithHelper
import dadb.helper.prepareRemoteDadbHelper
import java.io.File
import java.net.SocketTimeoutException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal class AdbConnectionHelperClient(
    private val dadbProvider: () -> Dadb,
    private val streamingDadbProvider: suspend () -> Dadb,
    private val packageName: String = com.screen.remote.android.BuildConfig.APPLICATION_ID,
) {
    suspend fun openRemoteScreenshotStream(
        localHelperJar: File,
        maxSize: Int,
        jpegQuality: Int,
        forceDisplaySurface: Boolean = false,
    ): Result<RemoteScreenshotStream> = withContext(Dispatchers.IO) {
        runCatching {
            streamingDadbProvider().openRemoteScreenshotStreamWithHelper(
                localHelperJar = localHelperJar,
                maxSize = maxSize,
                jpegQuality = jpegQuality,
                forceDisplaySurface = forceDisplaySurface,
            )
        }
    }

    suspend fun openRemoteTouchStream(localHelperJar: File): Result<RemoteTouchStream> = withContext(Dispatchers.IO) {
        runCatching {
            streamingDadbProvider().openRemoteTouchStreamWithHelper(
                localHelperJar = localHelperJar,
            )
        }
    }

    suspend fun injectRemoteText(
        localHelperJar: File,
        text: String,
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            streamingDadbProvider().injectRemoteTextWithHelper(
                text = text,
                localHelperJar = localHelperJar,
            )
            true
        }
    }

    suspend fun prepareDadbHelper(localHelperJar: File): Result<RemoteHelperFileState> = withContext(Dispatchers.IO) {
        dManagement(LogTags.ADB_CONNECTION) { "helper preparation jar=${localHelperJar.absolutePath}" }
        runCatching {
            dadbProvider().prepareRemoteDadbHelper(localHelperJar, packageName = packageName)
        }.onFailure { error ->
            LogManager.e(
                LogTags.ADB_CONNECTION,
                "Helper preparation failed: ${error.message}",
                error,
            )
        }
    }

    suspend fun loadDirectoryWithHelper(
        path: String,
        localHelperJar: File,
    ): Result<List<RemoteDirectoryEntry>> = withContext(Dispatchers.IO) {
        dManagement(LogTags.ADB_CONNECTION) {
            "helper directory request: path=$path jar=${localHelperJar.absolutePath}"
        }
        runCatching {
            dadbProvider().loadDirectoryWithHelper(
                path = path,
                localHelperJar = localHelperJar,
                packageName = packageName,
            )
        }.onFailure { error ->
            logHelperRequestFailure(
                operation = "directory",
                detail = "path=$path",
                error = error,
            )
        }
    }

    suspend fun loadProcessesWithHelper(localHelperJar: File): Result<List<RemoteProcessEntry>> =
        withContext(Dispatchers.IO) {
            dManagement(LogTags.ADB_CONNECTION) {
                "helper process request: jar=${localHelperJar.absolutePath}"
            }
            runCatching {
                dadbProvider().loadProcessesWithHelper(
                    localHelperJar = localHelperJar,
                    packageName = packageName,
                )
            }.onFailure { error ->
                logHelperRequestFailure(
                    operation = "process",
                    detail = "jar=${localHelperJar.absolutePath}",
                    error = error,
                )
            }
        }

    private fun logHelperRequestFailure(
        operation: String,
        detail: String,
        error: Throwable,
    ) {
        val levelMessage = "Helper $operation request failed ($detail): ${error.message}"
        if (error is SocketTimeoutException) {
            LogManager.w(LogTags.ADB_CONNECTION, "$levelMessage (timeout, retry later)")
        } else {
            LogManager.w(LogTags.ADB_CONNECTION, levelMessage)
        }
    }

    suspend fun loadAppIconBatchWithHelper(
        packageNames: List<String>,
        localHelperJar: File,
    ): Result<RemoteAppIconBatchData> = withContext(Dispatchers.IO) {
        dManagement(LogTags.ADB_CONNECTION) {
            "helper batch icon request: count=${packageNames.size} jar=${localHelperJar.absolutePath}"
        }
        runCatching {
            dadbProvider().loadAppIconBatchWithHelper(
                packageNames = packageNames,
                localHelperJar = localHelperJar,
                packageName = packageName,
            )
        }.onFailure { error ->
            LogManager.e(
                LogTags.ADB_CONNECTION,
                "Helper batch icon request failed count=${packageNames.size}: ${error.message}",
            )
        }
    }

    suspend fun loadAppsWithHelper(
        includeUser: Boolean,
        includeSystem: Boolean,
        includeEnabled: Boolean,
        includeDisabled: Boolean,
        fields: Set<String>,
        packageNames: Set<String> = emptySet(),
        localHelperJar: File,
    ): Result<List<RemoteAppData>> = withContext(Dispatchers.IO) {
        dManagement(LogTags.ADB_CONNECTION) {
            "helper app data request: user=$includeUser system=$includeSystem enabled=$includeEnabled disabled=$includeDisabled fields=${
                fields.sorted().joinToString(",")
            }"
        }
        runCatching {
            dadbProvider().loadAppsWithHelper(
                includeUser = includeUser,
                includeSystem = includeSystem,
                includeEnabled = includeEnabled,
                includeDisabled = includeDisabled,
                fields = fields,
                packageNames = packageNames,
                localHelperJar = localHelperJar,
                packageName = packageName,
            )
        }.onFailure { error ->
            LogManager.e(
                LogTags.ADB_CONNECTION,
                "Helper app data request failed: ${error.message}",
                error,
            )
        }
    }

    suspend fun loadDeviceSnapshotWithHelper(localHelperJar: File): Result<RemoteDeviceSnapshot> =
        withContext(Dispatchers.IO) {
            dManagement(LogTags.ADB_CONNECTION) {
                "helper device snapshot request"
            }
            runCatching {
                dadbProvider().loadDeviceSnapshotWithHelper(
                    localHelperJar = localHelperJar,
                    packageName = packageName,
                )
            }.onFailure { error ->
                LogManager.e(
                    LogTags.ADB_CONNECTION,
                    "Helper device snapshot request failed: ${error.message}",
                    error,
                )
            }
        }
}

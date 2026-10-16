package com.screen.remote.android.infrastructure.adb.connection

import android.content.Context
import com.screen.remote.android.core.common.LogTags
import com.screen.remote.android.core.common.manager.LogManager
import com.screen.remote.android.core.i18n.AdbTexts
import com.screen.remote.android.infrastructure.scrcpy.connection.AdbStreamSocket
import com.screen.remote.android.infrastructure.scrcpy.session.model.AdbIssue
import com.screen.remote.android.infrastructure.scrcpy.session.model.AdbIssueKind
import com.screen.remote.android.infrastructure.scrcpy.session.model.ForwardRemovalTrigger
import com.screen.remote.android.infrastructure.scrcpy.session.model.ReconnectIssue
import com.screen.remote.android.infrastructure.scrcpy.session.model.ReconnectIssueKind
import com.screen.remote.android.infrastructure.scrcpy.session.model.SessionEvent
import com.screen.remote.android.infrastructure.scrcpy.session.runtime.SessionContext
import dadb.AdbConnectException
import dadb.AdbShellStream
import dadb.Dadb
import dadb.DadbRoute
import dadb.DadbSession
import dadb.helper.RemoteAppData
import dadb.helper.RemoteAppIconBatchData
import dadb.helper.RemoteDeviceSnapshot
import dadb.helper.RemoteDirectoryEntry
import dadb.helper.RemoteHelperFileState
import dadb.helper.RemoteProcessEntry
import dadb.helper.RemoteScreenshotStream
import dadb.helper.RemoteTouchStream
import java.io.File
import java.net.Socket
import java.net.SocketTimeoutException
import java.nio.charset.StandardCharsets
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * ADB 连接封装
 * 负责单个设备的 ADB 能力入口和会话级协作者装配
 */
class AdbConnection(
    val deviceId: String,
    val host: String,
    val port: Int,
    private val dadb: DadbSession,
    var deviceInfo: DeviceInfo,
    private var sessionContext: SessionContext? = null,
    private val passwordHolder: AtomicReference<String> = AtomicReference(""),
) {
    private val transportDisconnectNotified = AtomicBoolean(false)
    private val forcePrimaryStreaming = AtomicBoolean(false)
    private val streamingForwardRegistryMutex = Mutex()

    @Volatile
    private var streamingForwardRegistry: AdbConnectionForwardRegistry? = null

    @Volatile
    private var cachedDisplayInfo: AdbDisplayInfo? = null

    @Volatile
    private var cachedCandidatePreflight: AdbCandidatePreflight? = null

    private val shellExecutor = AdbConnectionShellExecutor(
        dadb = dadb,
        deviceId = deviceId,
    )

    private val forwardRegistry = AdbConnectionForwardRegistry(
        dadb = dadb,
        deviceId = deviceId,
        sessionContextProvider = { sessionContext },
    )

    private val helperClient = AdbConnectionHelperClient(
        dadbProvider = { dadb },
        streamingDadbProvider = { streamingDadb() },
    )

    suspend fun verify(): Result<String> =
        AdbConnectionVerifier.verifyDadb(
            dadb,
            deviceId,
            sessionContext = sessionContext,
        )

    suspend fun verifyWithoutSessionEvents(): Result<String> =
        AdbConnectionVerifier.verifyDadb(
            dadb,
            deviceId,
            sessionContext = null,
        )

    fun supportsDelayedAck(): Boolean = if (forcePrimaryStreaming.get()) {
        false
    } else {
        dadb.routeIfReady(DadbRoute.STREAMING)?.supportsFeature(Dadb.FEATURE_DELAYED_ACK) == true
    }

    private fun shouldFallbackToPrimaryStreaming(error: Throwable): Boolean {
        if (forcePrimaryStreaming.get()) {
            return true
        }
        var cursor: Throwable? = error
        while (cursor != null) {
            if (cursor is SocketTimeoutException) {
                return true
            }
            val message = cursor.message.orEmpty().lowercase()
            if (message.contains("connection handshake failed") || message.contains("could not create the streaming adb connection")) {
                return true
            }
            cursor = cursor.cause
        }
        return false
    }

    private fun markStreamingFallback(error: Throwable) {
        if (forcePrimaryStreaming.compareAndSet(false, true)) {
            LogManager.w(
                LogTags.ADB_CONNECTION,
                "Streaming ADB not available, fallback to primary connection: ${error.message}",
            )
        }
    }

    fun bindSessionContext(sessionContext: SessionContext?) {
        this.sessionContext = sessionContext
    }

    fun setShellPassword(password: String) {
        passwordHolder.set(password)
    }

    fun clearShellPassword() {
        passwordHolder.set("")
    }

    fun handleTransportDisconnected(reason: String) {
        if (!transportDisconnectNotified.compareAndSet(false, true)) {
            return
        }

        sessionContext?.emit(
            SessionEvent.AdbDisconnected(
                AdbIssue(
                    kind = AdbIssueKind.ConnectionDisconnected,
                    detail = reason,
                ),
            ),
        )
        sessionContext?.emit(
            SessionEvent.RequestReconnect(
                ReconnectIssue(
                    kind = ReconnectIssueKind.RuntimeError,
                    detail = reason,
                ),
            ),
        )
    }

    fun isConnected(): Boolean = runBlocking {
        executeShell("echo 1", retryOnFailure = false).isSuccess
    }

    suspend fun executeShell(
        command: String,
        retryOnFailure: Boolean = true,
        useShellPassword: Boolean = false,
    ): Result<String> = shellExecutor.execute(command, retryOnFailure, useShellPassword)

    suspend fun executeShellAsync(command: String) {
        shellExecutor.executeAsync(command)
    }

    fun getCachedDisplayInfo(): AdbDisplayInfo? = cachedDisplayInfo

    fun getCachedCandidatePreflight(): AdbCandidatePreflight? = cachedCandidatePreflight

    suspend fun refreshCandidatePreflight(purpose: AdbConnectionPurpose): Result<AdbCandidatePreflight> = executeShell(
        buildAdbCandidatePreflightCommand(purpose), retryOnFailure = false
    ).mapCatching(::parseAdbCandidatePreflight).map { preflight ->
        val merged = cachedCandidatePreflight?.merge(preflight) ?: preflight
        cachedCandidatePreflight = merged
        merged.displayInfo?.let { displayInfo -> cachedDisplayInfo = displayInfo }
        merged
    }

    suspend fun refreshDisplayInfo(): Result<AdbDisplayInfo> =
        executeShell(READ_ADB_DISPLAY_INFO_COMMAND, retryOnFailure = false).mapCatching(::parseAdbDisplayInfo)
            .onSuccess { displayInfo ->
                cachedDisplayInfo = displayInfo
                cachedCandidatePreflight = cachedCandidatePreflight?.copy(displayInfo = displayInfo)
            }

    fun markCompatibleScrcpyServerAvailable() {
        cachedCandidatePreflight =
            cachedCandidatePreflight?.copy(hasCompatibleScrcpyServer = true) ?: AdbCandidatePreflight(
                buildFingerprint = "",
                displayInfo = cachedDisplayInfo,
                hasCompatibleScrcpyServer = true,
            )
    }

    suspend fun openShellStream(command: String): AdbShellStream? = shellExecutor.openStream(command)

    suspend fun openStreamingShellStream(command: String): AdbShellStream? {
        val streamingDadb = runCatching { streamingDadb() }.getOrElse { error ->
            LogManager.e(
                LogTags.ADB_CONNECTION, "Waiting for ADB delayed-ACK secondary link failed: ${error.message}", error
            )
            return null
        }
        return AdbConnectionShellExecutor(
            dadb = streamingDadb,
            deviceId = deviceId,
        ).openStream(command)
    }

    suspend fun openLocalAbstractSocket(socketName: String): Result<Socket> = withContext(Dispatchers.IO) {
        runCatching {
            val streamingDadb = streamingDadb()
            AdbStreamSocket(
                adbStream = streamingDadb.open("localabstract:$socketName"),
                streamLabel = socketName,
            )
        }
    }

    suspend fun executeService(destination: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            dadb.open(destination).use { stream ->
                stream.source.readString(StandardCharsets.UTF_8).trim()
            }
        }
    }

    suspend fun openRemoteScreenshotStream(
        localHelperJar: File,
        maxSize: Int,
        jpegQuality: Int,
        forceDisplaySurface: Boolean = false,
    ): Result<RemoteScreenshotStream> = helperClient.openRemoteScreenshotStream(
        localHelperJar, maxSize, jpegQuality, forceDisplaySurface
    )

    suspend fun openRemoteTouchStream(localHelperJar: File): Result<RemoteTouchStream> =
        helperClient.openRemoteTouchStream(localHelperJar)

    suspend fun injectRemoteText(
        localHelperJar: File,
        text: String,
    ): Result<Boolean> = helperClient.injectRemoteText(localHelperJar, text)

    suspend fun restartTcpip(port: Int): Result<String> = executeService("tcpip:$port")

    suspend fun setupPortForward(
        localPort: Int,
        remotePort: Int,
    ): Result<Boolean> = forwardRegistry.setupPortForward(localPort, remotePort)

    suspend fun setupAdbForward(
        localPort: Int,
        socketName: String,
    ): Result<Boolean> = streamingForwardRegistry().setupAdbForward(localPort, socketName)

    suspend fun checkAdbForward(localPort: Int): Boolean = streamingForwardRegistry?.checkAdbForward(localPort) ?: false

    fun isAdbForwardRunning(localPort: Int): Boolean = streamingForwardRegistry?.isAdbForwardRunning(localPort) == true

    suspend fun removeAdbForward(
        localPort: Int,
        trigger: ForwardRemovalTrigger = ForwardRemovalTrigger.Unknown,
    ): Result<Boolean> = streamingForwardRegistry().removeAdbForward(localPort, trigger)

    suspend fun pushFile(
        localPath: String,
        remotePath: String,
        onProgressBytes: (Long) -> Unit = {},
    ): Result<Boolean> = AdbFileOperations.pushFile(dadb, localPath, remotePath, onProgressBytes)

    /**
     * 从输入流直接推送文件（跳过本地缓存，提升上传速度）
     */
    suspend fun pushStream(
        inputStream: java.io.InputStream,
        remotePath: String,
        fileSize: Long,
        lastModified: Long = System.currentTimeMillis(),
        onProgressBytes: (Long) -> Unit = {},
    ): Result<Boolean> = AdbFileOperations.pushStream(dadb, inputStream, remotePath, fileSize, lastModified, onProgressBytes)

    suspend fun pullFile(
        remotePath: String,
        localPath: String,
    ): Result<Boolean> = AdbFileOperations.pullFile(dadb, remotePath, localPath)

    suspend fun installApk(apkPath: String): Result<Boolean> = AdbFileOperations.installApk(dadb, apkPath)

    suspend fun installApks(apkPaths: List<String>): Result<Boolean> = AdbFileOperations.installApks(dadb, apkPaths)

    suspend fun pushScrcpyServer(
        context: Context,
        scrcpyServerPath: String = "/data/local/tmp/scrcpy-server.jar",
    ): Result<Boolean> = runCatching { streamingDadb() }.fold(
        onSuccess = { streamingDadb ->
            AdbFileOperations.pushScrcpyServer(streamingDadb, context, scrcpyServerPath)
        },
        onFailure = { error -> Result.failure(error) },
    )

    suspend fun prepareDadbHelper(localHelperJar: File): Result<RemoteHelperFileState> =
        helperClient.prepareDadbHelper(localHelperJar)

    suspend fun loadDirectoryWithHelper(
        path: String,
        localHelperJar: File,
    ): Result<List<RemoteDirectoryEntry>> = helperClient.loadDirectoryWithHelper(path, localHelperJar)

    suspend fun loadProcessesWithHelper(localHelperJar: File): Result<List<RemoteProcessEntry>> =
        helperClient.loadProcessesWithHelper(localHelperJar)

    suspend fun loadAppIconBatchWithHelper(
        packageNames: List<String>,
        localHelperJar: File,
    ): Result<RemoteAppIconBatchData> = helperClient.loadAppIconBatchWithHelper(packageNames, localHelperJar)

    suspend fun loadAppsWithHelper(
        includeUser: Boolean,
        includeSystem: Boolean,
        includeEnabled: Boolean,
        includeDisabled: Boolean,
        fields: Set<String>,
        packageNames: Set<String> = emptySet(),
        localHelperJar: File,
    ): Result<List<RemoteAppData>> = helperClient.loadAppsWithHelper(
        includeUser, includeSystem, includeEnabled, includeDisabled, fields, packageNames, localHelperJar
    )

    suspend fun loadDeviceSnapshotWithHelper(localHelperJar: File): Result<RemoteDeviceSnapshot> =
        helperClient.loadDeviceSnapshotWithHelper(localHelperJar)

    suspend fun detectEncoders(
        context: Context,
        skipPush: Boolean = false,
    ): Result<EncoderDetectionResult> {
        val streamingDadb = runCatching { streamingDadb() }.getOrElse { error ->
            return Result.failure(error)
        }
        val streamingShellExecutor = AdbConnectionShellExecutor(
            dadb = streamingDadb,
            deviceId = deviceId,
        )
        val result = AdbEncoderDetector.detectEncoders(
            streamingDadb,
            context,
            streamingShellExecutor::openStream,
            skipPush,
        )

        return result
    }

    fun close() {
        val failures = listOfNotNull(
            runCatching { forwardRegistry.closeAll() }.exceptionOrNull(),
            runCatching { streamingForwardRegistry?.closeAll() }.exceptionOrNull(),
            runCatching { dadb.close() }.exceptionOrNull(),
        )
        if (failures.isEmpty()) {
            LogManager.d(LogTags.ADB_CONNECTION, "ADB connection closed: $deviceId")
        } else {
            val first = failures.first()
            LogManager.e(
                LogTags.ADB_CONNECTION,
                "${failures.size} resource release failed when closing ADB connection: ${first.message}",
                first,
            )
        }
    }

    private suspend fun streamingForwardRegistry(): AdbConnectionForwardRegistry =
        streamingForwardRegistryMutex.withLock {
            streamingForwardRegistry ?: AdbConnectionForwardRegistry(
                dadb = streamingDadb(),
                deviceId = deviceId,
                sessionContextProvider = { sessionContext },
            ).also { streamingForwardRegistry = it }
        }

    private suspend fun streamingDadb(): Dadb = withContext(Dispatchers.IO) {
        if (forcePrimaryStreaming.get()) {
            return@withContext dadb.route(DadbRoute.PRIMARY)
        }
        try {
            dadb.route(DadbRoute.STREAMING)
        } catch (error: AdbConnectException) {
            if (shouldFallbackToPrimaryStreaming(error)) {
                markStreamingFallback(error)
                dadb.route(DadbRoute.PRIMARY)
            } else {
                throw error
            }
        } catch (error: Exception) {
            if (shouldFallbackToPrimaryStreaming(error)) {
                markStreamingFallback(error)
                dadb.route(DadbRoute.PRIMARY)
            } else {
                throw error
            }
        }
    }
}

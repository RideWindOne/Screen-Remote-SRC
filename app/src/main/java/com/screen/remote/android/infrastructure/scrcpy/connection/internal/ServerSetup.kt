package com.screen.remote.android.infrastructure.scrcpy.connection.internal

import com.screen.remote.android.core.common.AppConstants
import com.screen.remote.android.core.common.LogTags
import com.screen.remote.android.core.common.manager.LogManager
import com.screen.remote.android.core.domain.model.CodecCatalog
import com.screen.remote.android.core.domain.model.CodecMediaType
import com.screen.remote.android.core.domain.model.ScrcpyOptions
import com.screen.remote.android.core.domain.model.ScrcpyTunnelMode
import com.screen.remote.android.core.i18n.SessionTexts
import com.screen.remote.android.infrastructure.adb.connection.AdbConnection
import com.screen.remote.android.infrastructure.media.codec.CodecSelector
import com.screen.remote.android.infrastructure.scrcpy.connection.ConnectionLifecycle
import com.screen.remote.android.infrastructure.scrcpy.protocol.ScrcpyProtocol
import com.screen.remote.android.infrastructure.scrcpy.session.model.AdbIssue
import com.screen.remote.android.infrastructure.scrcpy.session.model.AdbIssueKind
import com.screen.remote.android.infrastructure.scrcpy.session.model.ServerIssue
import com.screen.remote.android.infrastructure.scrcpy.session.model.ServerIssueKind
import com.screen.remote.android.infrastructure.scrcpy.session.model.ServerPushContext
import com.screen.remote.android.infrastructure.scrcpy.session.model.ServerStartContext
import com.screen.remote.android.infrastructure.scrcpy.session.model.SessionEvent
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/**
 * Server 设置逻辑 - 负责 Forward 设置、Server 推送和启动
 */

/**
 * 设置 Forward 和推送服务器
 */
internal suspend fun ConnectionLifecycle.setupForwardAndPushServer(
    connection: AdbConnection,
    socketName: String,
    localPort: Int,
    tunnelMode: ScrcpyTunnelMode,
    onServerAvailable: (suspend () -> Unit)? = null,
) = coroutineScope {
    val pushTargetPath = AppConstants.SCRCPY_SERVER_PATH

    val forwardJob =
        if (tunnelMode == ScrcpyTunnelMode.ADB_FORWARD) {
            // 推送 Forward 设置中事件
            sessionContext.emit(SessionEvent.ForwardSetting)
            async {
                connection.setupAdbForward(localPort, socketName).getOrElse { error ->
                    // 推送 ADB 断开事件（forward 失败通常意味着 ADB 连接有问题）
                    sessionContext.emit(
                        SessionEvent.AdbDisconnected(
                            AdbIssue(
                                kind = AdbIssueKind.ForwardSetupFailed,
                                detail = "Forward failed: ${error.message}",
                            ),
                        ),
                    )
                    throw Exception("Forward failed: ${error.message}", error)
                }
            }
        } else {
            null
        }

    // 推送 Server 推送中事件
    sessionContext.emit(
        SessionEvent.ServerPushing(
            ServerPushContext(targetPath = pushTargetPath),
        ),
    )

    var pushDurationMs = -1L
    val pushJob =
        async {
            val pushStartTime = System.currentTimeMillis()
            if (!connection.hasRemoteScrcpyServer()) {
                connection.pushScrcpyServer(context).getOrElse { error ->
                    throw Exception("Push failed: ${error.message}", error)
                }
                connection.markCompatibleScrcpyServerAvailable()
            }
            pushDurationMs = System.currentTimeMillis() - pushStartTime
            onServerAvailable?.invoke()
        }

    val setupJobs = mutableListOf<kotlinx.coroutines.Deferred<*>>()
    setupJobs.add(pushJob)
    forwardJob?.let {
        setupJobs.add(it)
    }

    try {
        kotlinx.coroutines.joinAll(*setupJobs.toTypedArray())
        sessionContext.emit(
            SessionEvent.ServerPushed(
                ServerPushContext(
                    targetPath = pushTargetPath,
                    durationMs = pushDurationMs,
                ),
            ),
        )
    } catch (e: Exception) {
        val forwardFailedForReal =
            runCatching { forwardJob?.await() }.isFailure

        val pushFailed = runCatching { pushJob.await() }.isFailure

        if (pushFailed && !forwardFailedForReal) {
            sessionContext.emit(
                SessionEvent.ServerPushFailed(
                    ServerIssue(
                        kind = ServerIssueKind.PushFailed,
                        detail = e.message ?: "Unknown error",
                    ),
                ),
            )
        }
        throw e
    }
}

private suspend fun AdbConnection.hasRemoteScrcpyServer(): Boolean =
    getCachedCandidatePreflight()?.hasCompatibleScrcpyServer ?: probeRemoteScrcpyServer()

private suspend fun AdbConnection.probeRemoteScrcpyServer(): Boolean =
    runCatching {
        executeShell(
            "if [ -s '${AppConstants.SCRCPY_SERVER_PATH}' ] && " +
                $$"[ \"$(sha256sum '$${AppConstants.SCRCPY_SERVER_PATH}' 2>/dev/null | cut -d' ' -f1)\" = " +
                "'${AppConstants.SCRCPY_SERVER_SHA256}' ]; then echo 1; else echo 0; fi",
            retryOnFailure = false,
        )
            .getOrNull()
            ?.trim() == "1"
    }.getOrDefault(false)

/**
 * 启动 Scrcpy 服务器
 */
internal suspend fun ConnectionLifecycle.startScrcpyServer(
    connection: AdbConnection,
    scid: Int,
    options: ScrcpyOptions,
    waitForReady: Boolean = true,
) {
    // 推送 Server 启动事件
    sessionContext.emit(SessionEvent.ServerStarting)

    val command = buildScrcpyCommand(scid, options)

    LogManager.d(LogTags.ADB_CONNECTION, "${SessionTexts.LABEL_EXECUTE_COMMAND.english}: $command")
    val stream =
        connection.openStreamingShellStream(command) ?: run {
            sessionContext.emit(
                SessionEvent.ServerFailed(
                    ServerIssue(
                        kind = ServerIssueKind.StartFailed,
                        detail = "Failed to start server",
                    ),
                ),
            )
            throw Exception("Failed to start server")
        }

    shellMonitor.setShellStream(stream)

    if (!waitForReady) {
        return
    }

    val serverReady = shellMonitor.waitForServerReady(timeoutMs = 10000)
    if (!serverReady) {
        sessionContext.emit(
            SessionEvent.ServerFailed(
                ServerIssue(
                    kind = ServerIssueKind.StartupTimeout,
                    detail = "scrcpy-server startup timed out or failed",
                ),
            ),
        )
        throw Exception("scrcpy-server startup timed out or failed")
    }

    completeScrcpyServerStartup(scid)
}

internal fun ConnectionLifecycle.completeScrcpyServerStartup(scid: Int) {
    shellMonitor.startMonitor()
    sessionContext.emit(SessionEvent.ServerStarted(ServerStartContext(scid = scid)))
}

/**
 * 构建 Scrcpy 命令（从会话配置读取参数）
 */
internal fun buildScrcpyCommand(
    scid: Int,
    options: ScrcpyOptions,
): String {
    val config = options.config
    val videoEncoder = options.getFinalVideoEncoder()
    val videoCodec = resolveVideoCodec(options, videoEncoder)

    val scidHex = String.format("%08x", scid)
    val params =
        mutableListOf(
            "scid=$scidHex",
        )

    // 仅传递与 scrcpy-server 默认值不同的参数，避免 /proc/<pid>/cmdline 超过部分设备（如三星 Android 11）约 256 字节的栈缓冲区限制。
    if (config.maxSize > 0) {
        params.add("max_size=${config.maxSize}")
    }
    if (config.videoBitRate != 8_000_000) {
        params.add("video_bit_rate=${config.videoBitRate}")
    }
    if (config.maxFps > 0) {
        params.add("max_fps=${config.maxFps}")
    }
    if (videoCodec != CodecCatalog.DEFAULT_VIDEO_CODEC) {
        params.add("video_codec=$videoCodec")
    }
    if (config.stayAwake) {
        params.add("stay_awake=true")
    }
    if (config.powerOffOnClose && config.cleanupOnDisconnect) {
        params.add("power_off_on_close=true")
    }

    params.add("tunnel_forward=true")

    if (config.newDisplayEnabled) {
        params.add("new_display=${config.newDisplay.trim()}")
        if (!config.virtualDisplaySystemDecorations) {
            params.add("vd_system_decorations=false")
        }
        if (config.preserveVirtualDisplayContent) {
            params.add("vd_destroy_content=false")
        }
    } else if (config.displayId > 0) {
        params.add("display_id=${config.displayId}")
    }

    if (config.showTouches) {
        params.add("show_touches=true")
    }

    if (!config.clipboardSync) {
        params.add("clipboard_autosync=false")
    }

    if (!config.cleanupOnDisconnect) {
        params.add("cleanup=false")
    }

    if (config.ignoreVideoEncoderConstraints) {
        params.add("ignore_video_encoder_constraints=true")
    }

    videoEncoder.takeIf { it.isNotBlank() }?.let { encoder ->
        params.add("video_encoder=$encoder")
    }

    if (config.enableAudio) {
        val audioCodec = resolveAudioCodec(options, options.getFinalAudioEncoder())
        if (audioCodec != CodecCatalog.DEFAULT_AUDIO_CODEC) {
            params.add("audio_codec=$audioCodec")
        }
        if (config.audioBitRate != 128_000) {
            params.add("audio_bit_rate=${config.audioBitRate}")
        }
        options.getFinalAudioEncoder().takeIf { it.isNotBlank() && audioCodec != "raw" }?.let { encoder ->
            params.add("audio_encoder=$encoder")
        }
    } else {
        params.add("audio=false")
    }

    buildVideoCodecOptions(config.codecOptions)?.let { codecOptions ->
        params.add("video_codec_options=$codecOptions")
    }

    return ScrcpyProtocol.buildScrcpyServerCommand(*params.toTypedArray())
}

internal fun resolveVideoCodec(
    options: ScrcpyOptions,
    videoEncoder: String,
): String {
    val capabilityCache = options.capabilityCache
    val selectedCodec = CodecCatalog.normalizedName(CodecMediaType.VIDEO, capabilityCache.selectedVideoCodec)
    if (selectedCodec != null &&
        (videoEncoder.isBlank() || capabilityCache.remoteVideoEncoders.any { it.name == videoEncoder && it.codec == selectedCodec })
    ) {
        return selectedCodec
    }
    if (videoEncoder.isBlank()) {
        return selectedCodec ?: CodecCatalog.DEFAULT_VIDEO_CODEC
    }

    return capabilityCache.remoteVideoEncoders.firstOrNull { it.name == videoEncoder }?.codec
        ?: CodecSelector.inferVideoCodecFromName(videoEncoder).ifBlank { CodecCatalog.DEFAULT_VIDEO_CODEC }
}

internal fun resolveAudioCodec(
    options: ScrcpyOptions,
    audioEncoder: String,
): String {
    val capabilityCache = options.capabilityCache
    val selectedCodec = CodecCatalog.normalizedName(CodecMediaType.AUDIO, capabilityCache.selectedAudioCodec)
    if (selectedCodec == "raw" ||
        (selectedCodec != null &&
            (audioEncoder.isBlank() || capabilityCache.remoteAudioEncoders.any { it.name == audioEncoder && it.codec == selectedCodec }))
    ) {
        return selectedCodec
    }
    if (audioEncoder.isBlank()) return selectedCodec ?: CodecCatalog.DEFAULT_AUDIO_CODEC

    return capabilityCache.remoteAudioEncoders.firstOrNull { it.name == audioEncoder }?.codec
        ?: CodecSelector.inferAudioCodecFromName(audioEncoder).ifBlank { CodecCatalog.DEFAULT_AUDIO_CODEC }
}

internal fun buildVideoCodecOptions(userCodecOptions: String): String? =
    userCodecOptions
        .split(',')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .takeIf { it.isNotEmpty() }
        ?.joinToString(",")

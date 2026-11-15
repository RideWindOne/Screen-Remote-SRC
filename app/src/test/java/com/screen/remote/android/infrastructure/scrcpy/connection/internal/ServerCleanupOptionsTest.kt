package com.screen.remote.android.infrastructure.scrcpy.connection.internal

import com.screen.remote.android.core.domain.model.ConnectionCandidate
import com.screen.remote.android.core.domain.model.ConnectionTransport
import com.screen.remote.android.core.domain.model.DeviceCapabilityCache
import com.screen.remote.android.core.domain.model.ScrcpyConfig
import com.screen.remote.android.core.domain.model.ScrcpyOptions
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerCleanupOptionsTest {
    @Test
    fun `power off on close is disabled when cleanup is disabled`() {
        val command = buildScrcpyCommand(scid = 1, options = options(cleanup = false, powerOff = true))

        assertFalse(command.contains("power_off_on_close=true"))
        assertTrue(command.contains("cleanup=false"))
    }

    @Test
    fun `power off on close is enabled when cleanup is enabled`() {
        val command = buildScrcpyCommand(scid = 1, options = options(cleanup = true, powerOff = true))

        assertTrue(command.contains("power_off_on_close=true"))
    }

    @Test
    fun `default scrcpy options are omitted to keep app_process cmdline compact`() {
        val command =
            buildScrcpyCommand(
                scid = 0x1ca3fe48,
                options =
                    ScrcpyOptions(
                        sessionId = "session",
                        connectionCandidates = listOf(ConnectionCandidate(ConnectionTransport.TCP, "device", 5555)),
                        config =
                            ScrcpyConfig(
                                videoBitRate = 40_000_000,
                                maxFps = 15,
                                clipboardSync = false,
                                cleanupOnDisconnect = false,
                                enableAudio = false,
                            ),
                        capabilityCache =
                            DeviceCapabilityCache(
                                selectedVideoCodec = "h264",
                                selectedVideoEncoder = "OMX.Exynos.AVC.Encoder",
                            ),
                    ),
            )

        val appProcessCmdline = command.substringAfter("app_process ")
        assertFalse(command.contains("log_level="))
        assertFalse(command.contains("stay_awake="))
        assertFalse(command.contains("power_off_on_close="))
        assertFalse(command.contains("send_device_meta="))
        assertFalse(command.contains("send_stream_meta="))
        assertFalse(command.contains("send_frame_meta="))
        assertFalse(command.contains("send_dummy_byte="))
        assertFalse(command.contains("display_id="))
        assertFalse(command.contains("video_codec="))
        assertTrue(
            "Expected app_process cmdline < 256 bytes, got ${appProcessCmdline.length + "app_process ".length}: $appProcessCmdline",
            "app_process $appProcessCmdline".toByteArray(Charsets.UTF_8).size < 256,
        )
    }

    private fun options(
        cleanup: Boolean,
        powerOff: Boolean,
    ) = ScrcpyOptions(
        sessionId = "session",
        connectionCandidates = listOf(ConnectionCandidate(ConnectionTransport.TCP, "device", 5555)),
        config =
            ScrcpyConfig(
                cleanupOnDisconnect = cleanup,
                powerOffOnClose = powerOff,
            ),
    )
}

package com.screen.remote.android.infrastructure.scrcpy.connection.internal

import com.screen.remote.android.core.domain.model.ConnectionCandidate
import com.screen.remote.android.core.domain.model.ConnectionTransport
import com.screen.remote.android.core.domain.model.DeviceCapabilityCache
import com.screen.remote.android.core.domain.model.ScrcpyConfig
import com.screen.remote.android.core.domain.model.ScrcpyOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoCodecOptionsTest {
    @Test
    fun `empty codec options are omitted`() {
        assertNull(buildVideoCodecOptions(""))
    }

    @Test
    fun `explicit user codec options are normalized and preserved`() {
        assertEquals(
            "video-qp-max:int=32,bitrate-mode=2,custom-key=7",
            buildVideoCodecOptions(" video-qp-max:int=32, bitrate-mode=2,custom-key=7 "),
        )
    }

    @Test
    fun `mtk encoder does not receive automatic codec options`() {
        val command =
            buildScrcpyCommand(
                scid = 1,
                options = options(videoEncoder = "c2.mtk.avc.encoder"),
            )

        assertTrue(command.contains("video_encoder=c2.mtk.avc.encoder"))
        assertFalse(command.contains("video_codec_options="))
    }

    @Test
    fun `default command keeps scrcpy downsize on error behavior`() {
        val command = buildScrcpyCommand(scid = 1, options = options())

        assertFalse(command.contains("downsize_on_error="))
    }

    private fun options(videoEncoder: String = "") =
        ScrcpyOptions(
            sessionId = "session",
            connectionCandidates = listOf(ConnectionCandidate(ConnectionTransport.TCP, "device", 5555)),
            config = ScrcpyConfig(),
            capabilityCache =
                DeviceCapabilityCache(
                    selectedVideoCodec = "h264",
                    selectedVideoEncoder = videoEncoder,
                ),
        )
}

package com.screen.remote.android.infrastructure.scrcpy.connection

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.io.EOFException

class VideoCodecHeaderTest {
    @Test
    fun `maps every scrcpy video wire id`() {
        assertEquals("h264", videoCodecFromId(0x68323634))
        assertEquals("h265", videoCodecFromId(0x68323635))
        assertEquals("av1", videoCodecFromId(0x00617631))
        assertEquals("vp8", videoCodecFromId(0x00767038))
        assertEquals("vp9", videoCodecFromId(0x00767039))
    }

    @Test
    fun `unknown video wire id is rejected`() {
        assertNull(videoCodecFromId(0x12345678))
    }

    @Test
    fun `truncated metadata field reports its protocol stage`() {
        val error =
            assertThrows(EOFException::class.java) {
                DataInputStream(ByteArrayInputStream(byteArrayOf(0x68, 0x32))).readVideoMetadataInt("codec_id")
            }

        assertEquals("video:codec_id EOF before complete 4-byte field", error.message)
    }
}

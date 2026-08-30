package com.screen.remote.android.infrastructure.media.video

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoDecoderSurfaceControllerTest {
    @Test
    fun `codec output configuration races remain deferred`() {
        assertTrue(
            IllegalStateException("codec was not configured for an output surface")
                .isDeferredSurfaceSwitchFailure(),
        )
        assertTrue(
            IllegalStateException("setOutputSurface called during start()")
                .isDeferredSurfaceSwitchFailure(),
        )
    }

    @Test
    fun `unexpected surface failures remain actionable`() {
        assertFalse(IllegalStateException("codec has been released").isDeferredSurfaceSwitchFailure())
    }
}

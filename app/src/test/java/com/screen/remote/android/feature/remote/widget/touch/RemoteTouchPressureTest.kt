package com.screen.remote.android.feature.remote.widget.touch

import com.screen.remote.android.infrastructure.scrcpy.connection.TouchAction
import org.junit.Assert.assertEquals
import org.junit.Test

class RemoteTouchPressureTest {
    @Test
    fun `active virtual fingers use full pressure`() {
        assertEquals(1f, remoteFingerPressure(TouchAction.ACTION_DOWN))
        assertEquals(1f, remoteFingerPressure(TouchAction.ACTION_MOVE))
    }

    @Test
    fun `released virtual finger uses zero pressure`() {
        assertEquals(0f, remoteFingerPressure(TouchAction.ACTION_UP))
    }

    @Test
    fun `maps touch coordinates accurately to device resolution`() {
        val point =
            calculateRemoteTouchPoint(
                rawX = 100f,
                rawY = 200f,
                viewWidth = 1000,
                viewHeight = 2000,
                deviceWidth = 1080,
                deviceHeight = 2400,
            )
        assertEquals(108, point.x)
        assertEquals(240, point.y)
    }

    @Test
    fun `coordinates are clamped to valid screen bounds`() {
        val pointLeftEdge =
            calculateRemoteTouchPoint(
                rawX = -10f,
                rawY = 0f,
                viewWidth = 1000,
                viewHeight = 2000,
                deviceWidth = 1080,
                deviceHeight = 2400,
            )
        assertEquals(0, pointLeftEdge.x)

        val pointRightEdge =
            calculateRemoteTouchPoint(
                rawX = 1100f,
                rawY = 2500f,
                viewWidth = 1000,
                viewHeight = 2000,
                deviceWidth = 1080,
                deviceHeight = 2400,
            )
        assertEquals(1079, pointRightEdge.x)
        assertEquals(2399, pointRightEdge.y)
    }

    @Test
    fun `zero or negative dimensions safely fallback to zero without crashing`() {
        val point =
            calculateRemoteTouchPoint(
                rawX = 50f,
                rawY = 50f,
                viewWidth = 0,
                viewHeight = 0,
                deviceWidth = 0,
                deviceHeight = 0,
            )
        assertEquals(0, point.x)
        assertEquals(0, point.y)
    }

    @Test
    fun `flips horizontal touch coordinates in mirror mode`() {
        val normalPoint =
            calculateRemoteTouchPoint(
                rawX = 100f,
                rawY = 200f,
                viewWidth = 1000,
                viewHeight = 2000,
                deviceWidth = 1080,
                deviceHeight = 2400,
                isMirrorMode = false,
            )
        assertEquals(108, normalPoint.x)
        assertEquals(240, normalPoint.y)

        val mirroredPoint =
            calculateRemoteTouchPoint(
                rawX = 100f,
                rawY = 200f,
                viewWidth = 1000,
                viewHeight = 2000,
                deviceWidth = 1080,
                deviceHeight = 2400,
                isMirrorMode = true,
            )
        // maxX is 1079, xClamped is 108 -> mirrored x is 1079 - 108 = 971
        assertEquals(971, mirroredPoint.x)
        assertEquals(240, mirroredPoint.y)
    }

    @Test
    fun `mirror mode coordinates are clamped properly on boundaries`() {
        val pointLeftEdgeMirrored =
            calculateRemoteTouchPoint(
                rawX = -10f,
                rawY = 0f,
                viewWidth = 1000,
                viewHeight = 2000,
                deviceWidth = 1080,
                deviceHeight = 2400,
                isMirrorMode = true,
            )
        // rawX -10 -> xClamped 0 -> mirrored x = 1079 - 0 = 1079
        assertEquals(1079, pointLeftEdgeMirrored.x)

        val pointRightEdgeMirrored =
            calculateRemoteTouchPoint(
                rawX = 1100f,
                rawY = 2500f,
                viewWidth = 1000,
                viewHeight = 2000,
                deviceWidth = 1080,
                deviceHeight = 2400,
                isMirrorMode = true,
            )
        // rawX 1100 -> xClamped 1079 -> mirrored x = 1079 - 1079 = 0
        assertEquals(0, pointRightEdgeMirrored.x)
        assertEquals(2399, pointRightEdgeMirrored.y)
    }
}

package com.screen.remote.android.feature.session.ui

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

class SessionCardForegroundColorTest {

    @Test
    fun `dark background uses white foreground`() {
        assertEquals(Color.White, cardForegroundColor(getCardColorByIndex(0)))
    }

    @Test
    fun `light yellow background uses dark foreground`() {
        val yellow = Color(0xFFFFBE0B)
        assertEquals(Color(0xFF1C1C1E), cardForegroundColor(yellow))
    }

    @Test
    fun `light teal background has luminance below threshold and keeps white foreground`() {
        assertEquals(Color.White, cardForegroundColor(Color(0xFF4ECDC4)))
    }

    @Test
    fun `borderline luminance keeps white foreground`() {
        assertEquals(Color.White, cardForegroundColor(Color(0xFF808080)))
    }
}

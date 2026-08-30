package com.screen.remote.android.infrastructure.scrcpy.client

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScrcpyClientReconnectPolicyTest {
    @Test
    fun `detached USB device stops the current automatic reconnect loop`() {
        assertTrue(isPermanentReconnectError("USB device not found: usb:serial"))
    }

    @Test
    fun `missing input injection permission requires user action`() {
        assertTrue(isPermanentReconnectError("Injecting input events requires the INJECT_EVENTS permission"))
        assertTrue(isPermanentReconnectError("Enable USB debugging (Security Settings) and reboot"))
    }

    @Test
    fun `transient network failures remain retryable`() {
        assertFalse(isPermanentReconnectError("Failed to connect to 192.168.1.2:5555"))
        assertFalse(isPermanentReconnectError("Connection handshake failed"))
    }
}

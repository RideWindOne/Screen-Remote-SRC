package com.screen.remote.android.infrastructure.scrcpy.controller

import com.screen.remote.android.core.common.manager.SessionIssueTracker
import com.screen.remote.android.infrastructure.scrcpy.protocol.ScrcpyProtocol
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.DataInputStream
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.atomic.AtomicReference

class ScrcpyControllerWakeUpTest {
    @Test
    fun `wakeUpScreen sends KEYCODE_WAKEUP without injecting touch events and preserves subsequent touch input`() =
        runBlocking {
            val controlSocket = AtomicReference<Socket?>()
            ServerSocket(0).use { server ->
                val clientSocket = Socket("127.0.0.1", server.localPort)
                controlSocket.set(clientSocket)

                server.accept().use { remote ->
                    remote.soTimeout = 2_000
                    val controller =
                        ScrcpyController(
                            getDeviceId = { "test-device" },
                            getControlSocket = controlSocket::get,
                            clearControlSocket = { controlSocket.set(null) },
                            localPort = server.localPort,
                            onClipboardReceived = {},
                            issueTracker = SessionIssueTracker(),
                        )
                    controller.start(deviceId = "test-device", gameMode = false)

                    try {
                        val wakeResult = controller.wakeUpScreen()
                        assertTrue(wakeResult.isSuccess)
                        assertEquals(true, wakeResult.getOrNull())

                        val touchResult =
                            controller.sendTouchEvent(
                                action = 0,
                                pointerId = 1L,
                                x = 120,
                                y = 240,
                                screenWidth = 720,
                                screenHeight = 1280,
                                pressure = 1.0f,
                            )
                        assertTrue(touchResult.isSuccess)

                        val input = DataInputStream(remote.getInputStream())

                        // 1. KEYCODE_WAKEUP DOWN
                        assertEquals(ScrcpyProtocol.MSG_TYPE_INJECT_KEYCODE, input.readUnsignedByte())
                        assertEquals(0, input.readUnsignedByte())
                        assertEquals(224, input.readInt())
                        assertEquals(0, input.readInt())
                        assertEquals(0, input.readInt())

                        // 2. KEYCODE_WAKEUP UP
                        assertEquals(ScrcpyProtocol.MSG_TYPE_INJECT_KEYCODE, input.readUnsignedByte())
                        assertEquals(1, input.readUnsignedByte())
                        assertEquals(224, input.readInt())
                        assertEquals(0, input.readInt())
                        assertEquals(0, input.readInt())

                        // 3. Subsequent normal touch event arrives untouched
                        assertEquals(ScrcpyProtocol.MSG_TYPE_INJECT_TOUCH_EVENT, input.readUnsignedByte())
                        assertEquals(0, input.readUnsignedByte())
                        assertEquals(1L, input.readLong())
                        assertEquals(120, input.readInt())
                        assertEquals(240, input.readInt())
                        assertEquals(720, input.readUnsignedShort())
                        assertEquals(1280, input.readUnsignedShort())
                    } finally {
                        controller.stop()
                        controlSocket.getAndSet(null)?.close()
                    }
                }
            }
        }

    @Test
    fun `wakeUpScreen fails when control socket is unavailable`() =
        runBlocking {
            val controller =
                ScrcpyController(
                    getDeviceId = { "test-device" },
                    getControlSocket = { null },
                    clearControlSocket = {},
                    localPort = 27183,
                    onClipboardReceived = {},
                    issueTracker = SessionIssueTracker(),
                )

            val result = controller.wakeUpScreen()
            assertTrue(result.isFailure)
        }
}

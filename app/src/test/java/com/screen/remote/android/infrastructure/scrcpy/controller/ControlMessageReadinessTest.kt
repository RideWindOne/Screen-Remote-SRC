package com.screen.remote.android.infrastructure.scrcpy.controller

import com.screen.remote.android.core.common.manager.SessionIssueTracker
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.DataInputStream
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.atomic.AtomicReference

class ControlMessageReadinessTest {
    @Test
    fun `non-droppable message waits for a transiently unavailable control socket`() {
        val controlSocket = AtomicReference<Socket?>()
        val transport =
            ScrcpyControllerTransport(
                getControlSocket = controlSocket::get,
                clearControlSocket = { controlSocket.set(null) },
                localPort = 27183,
                onClipboardReceived = {},
                issueTracker = SessionIssueTracker(),
                setControlThreadPriority = {},
                onControlSocketUnavailable = {},
            )

        ServerSocket(0).use { server ->
            transport.start(deviceId = "test-device", gameMode = false)
            try {
                transport.enqueueKey(action = 0, keyCode = 4, repeat = 0, metaState = 0).getOrThrow()
                Thread.sleep(100)

                controlSocket.set(Socket("127.0.0.1", server.localPort))
                server.accept().use { remote ->
                    remote.soTimeout = 2_000
                    val input = DataInputStream(remote.getInputStream())
                    assertEquals(0, input.readUnsignedByte())
                    assertEquals(0, input.readUnsignedByte())
                    assertEquals(4, input.readInt())
                    assertEquals(0, input.readInt())
                    assertEquals(0, input.readInt())
                    transport.stop()
                    controlSocket.getAndSet(null)?.close()
                }
            } finally {
                transport.stop()
                controlSocket.getAndSet(null)?.close()
            }
        }
    }
}

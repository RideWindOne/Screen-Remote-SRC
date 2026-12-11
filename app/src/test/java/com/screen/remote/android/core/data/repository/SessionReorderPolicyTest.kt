package com.screen.remote.android.core.data.repository

import com.screen.remote.android.core.domain.model.ConnectionTransport
import org.junit.Assert.assertEquals
import org.junit.Test

class SessionReorderPolicyTest {
    @Test
    fun `reorders full session list according to target ids`() {
        val sessions = listOf(session("s1"), session("s2"), session("s3"), session("s4"))

        val reordered = reorderSessionsByIds(sessions, listOf("s3", "s1", "s4", "s2"))

        assertEquals(listOf("s3", "s1", "s4", "s2"), reordered.map(SessionData::id))
    }

    @Test
    fun `reordering a filtered group subset preserves non-visible session slots`() {
        val sessions = listOf(session("a"), session("b"), session("c"), session("d"), session("e"))

        // Visible group subset was [b, d, e] at slots [1, 3, 4], reordered to [e, b, d]
        val reordered = reorderSessionsByIds(sessions, listOf("e", "b", "d"))

        assertEquals(listOf("a", "e", "c", "b", "d"), reordered.map(SessionData::id))
    }

    @Test
    fun `ignores ids deleted concurrently during drag`() {
        val sessions = listOf(session("s1"), session("s3"))

        val reordered = reorderSessionsByIds(sessions, listOf("s3", "s2", "s1"))

        assertEquals(listOf("s3", "s1"), reordered.map(SessionData::id))
    }

    @Test
    fun `preserves sessions added concurrently outside ordered ids`() {
        val sessions = listOf(session("s1"), session("s2"), session("s3"))

        val reordered = reorderSessionsByIds(sessions, listOf("s2", "s1"))

        assertEquals(listOf("s2", "s1", "s3"), reordered.map(SessionData::id))
    }

    @Test
    fun `deduplicates repeated ids in ordered input`() {
        val sessions = listOf(session("s1"), session("s2"), session("s3"))

        val reordered = reorderSessionsByIds(sessions, listOf("s3", "s3", "s1", "s2", "s1"))

        assertEquals(listOf("s3", "s1", "s2"), reordered.map(SessionData::id))
    }

    @Test
    fun `returns original list when fewer than two valid ids match`() {
        val sessions = listOf(session("s1"), session("s2"))

        assertEquals(sessions, reorderSessionsByIds(sessions, listOf("s1")))
        assertEquals(sessions, reorderSessionsByIds(sessions, listOf("s1", "missing")))
        assertEquals(listOf(sessions.first()), reorderSessionsByIds(listOf(sessions.first()), listOf("s1", "s2")))
    }

    private fun session(id: String): SessionData =
        SessionData(
            id = id,
            name = id,
            connectionCandidates =
                listOf(
                    ConnectionCandidateData(
                        transport = ConnectionTransport.TCP.name,
                        host = "192.168.1.2",
                        port = 5555,
                    ),
                ),
            color = "BLUE",
        )
}

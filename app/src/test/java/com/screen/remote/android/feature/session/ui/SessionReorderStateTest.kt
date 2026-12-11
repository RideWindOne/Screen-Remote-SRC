package com.screen.remote.android.feature.session.ui

import com.screen.remote.android.core.data.repository.ConnectionCandidateData
import com.screen.remote.android.core.data.repository.SessionData
import com.screen.remote.android.core.domain.model.ConnectionTransport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionReorderStateTest {
    @Test
    fun `moveSessionItem moves item cleanly and ignores out-of-bounds indices`() {
        val items = listOf("a", "b", "c", "d")

        assertEquals(listOf("b", "c", "a", "d"), moveSessionItem(items, 0, 2))
        assertEquals(listOf("a", "d", "b", "c"), moveSessionItem(items, 3, 1))
        assertEquals(items, moveSessionItem(items, 1, 1))
        assertEquals(items, moveSessionItem(items, -1, 2))
        assertEquals(items, moveSessionItem(items, 1, 10))
    }

    @Test
    fun `resolveSessionReorderStep swaps downward only after crossing neighbor midpoint`() {
        val visible =
            listOf(
                VisibleSessionItemBounds(index = 0, key = "s1", offset = 0, size = 120),
                VisibleSessionItemBounds(index = 1, key = "s2", offset = 136, size = 120),
                VisibleSessionItemBounds(index = 2, key = "s3", offset = 272, size = 120),
            )

        assertNull(resolveSessionReorderStep(draggingKey = "s1", draggingOffsetPx = 130f, visibleItems = visible))

        val step = resolveSessionReorderStep(draggingKey = "s1", draggingOffsetPx = 140f, visibleItems = visible)
        assertEquals(SessionReorderStep(fromIndex = 0, toIndex = 1, offsetCompensationPx = -136f), step)
    }

    @Test
    fun `resolveSessionReorderStep swaps upward only after crossing previous midpoint`() {
        val visible =
            listOf(
                VisibleSessionItemBounds(index = 0, key = "s1", offset = 0, size = 120),
                VisibleSessionItemBounds(index = 1, key = "s2", offset = 136, size = 120),
            )

        assertNull(resolveSessionReorderStep(draggingKey = "s2", draggingOffsetPx = -130f, visibleItems = visible))

        val step = resolveSessionReorderStep(draggingKey = "s2", draggingOffsetPx = -140f, visibleItems = visible)
        assertEquals(SessionReorderStep(fromIndex = 1, toIndex = 0, offsetCompensationPx = 136f), step)
    }

    @Test
    fun `resolveSessionReorderStep returns null at list boundaries`() {
        val visible =
            listOf(
                VisibleSessionItemBounds(index = 0, key = "s1", offset = 0, size = 120),
                VisibleSessionItemBounds(index = 1, key = "s2", offset = 136, size = 120),
            )

        assertNull(resolveSessionReorderStep(draggingKey = "s1", draggingOffsetPx = -150f, visibleItems = visible))
        assertNull(resolveSessionReorderStep(draggingKey = "s2", draggingOffsetPx = 150f, visibleItems = visible))
    }

    @Test
    fun `resolveSessionEdgeAutoScrollDelta scrolls proportionally near edges and respects scroll bounds`() {
        val topDelta =
            resolveSessionEdgeAutoScrollDelta(
                itemTopPx = 32f,
                itemBottomPx = 152f,
                viewportStartPx = 0f,
                viewportEndPx = 800f,
                edgeZonePx = 64f,
                maxStepPx = 16f,
                canScrollBackward = true,
                canScrollForward = true,
            )
        assertEquals(-8f, topDelta, 0.001f)

        val blockedTopDelta =
            resolveSessionEdgeAutoScrollDelta(
                itemTopPx = 0f,
                itemBottomPx = 120f,
                viewportStartPx = 0f,
                viewportEndPx = 800f,
                edgeZonePx = 64f,
                maxStepPx = 16f,
                canScrollBackward = false,
                canScrollForward = true,
            )
        assertEquals(0f, blockedTopDelta, 0.001f)

        val bottomDelta =
            resolveSessionEdgeAutoScrollDelta(
                itemTopPx = 680f,
                itemBottomPx = 800f,
                viewportStartPx = 0f,
                viewportEndPx = 800f,
                edgeZonePx = 64f,
                maxStepPx = 16f,
                canScrollBackward = true,
                canScrollForward = true,
            )
        assertEquals(16f, bottomDelta, 0.001f)

        val middleDelta =
            resolveSessionEdgeAutoScrollDelta(
                itemTopPx = 200f,
                itemBottomPx = 320f,
                viewportStartPx = 0f,
                viewportEndPx = 800f,
                edgeZonePx = 64f,
                maxStepPx = 16f,
                canScrollBackward = true,
                canScrollForward = true,
            )
        assertEquals(0f, middleDelta, 0.001f)
    }

    @Test
    fun `reconcileDisplayedSessions holds committed order without flicker until source catches up`() {
        val staleSource = listOf(session("s1", "One"), session("s2", "Two"), session("s3", "Three"))
        val pendingOrder = listOf("s3", "s1", "s2")

        val waiting =
            reconcileDisplayedSessions(
                sourceSessions = staleSource,
                currentDisplayed = staleSource,
                draggingId = null,
                pendingCommittedOrderIds = pendingOrder,
            )
        assertEquals(pendingOrder, waiting.sessions.map(SessionData::id))
        assertEquals(pendingOrder, waiting.remainingPendingOrderIds)

        val updatedSource = listOf(session("s3", "Three"), session("s1", "One"), session("s2", "Two"))
        val settled =
            reconcileDisplayedSessions(
                sourceSessions = updatedSource,
                currentDisplayed = waiting.sessions,
                draggingId = null,
                pendingCommittedOrderIds = pendingOrder,
            )
        assertEquals(pendingOrder, settled.sessions.map(SessionData::id))
        assertNull(settled.remainingPendingOrderIds)
    }

    @Test
    fun `reconcileDisplayedSessions clears pending order immediately when session membership changes`() {
        val groupBSessions = listOf(session("s4"), session("s5"))
        val result =
            reconcileDisplayedSessions(
                sourceSessions = groupBSessions,
                currentDisplayed = listOf(session("s2"), session("s1")),
                draggingId = null,
                pendingCommittedOrderIds = listOf("s2", "s1"),
            )

        assertEquals(listOf("s4", "s5"), result.sessions.map(SessionData::id))
        assertNull(result.remainingPendingOrderIds)
    }

    @Test
    fun `reconcileDisplayedSessions keeps drag order while refreshing session fields`() {
        val currentDrag = listOf(session("s2", "Old 2"), session("s1", "Old 1"))
        val refreshedSource = listOf(session("s1", "New 1"), session("s2", "New 2"), session("s3", "New 3"))

        val result =
            reconcileDisplayedSessions(
                sourceSessions = refreshedSource,
                currentDisplayed = currentDrag,
                draggingId = "s2",
                pendingCommittedOrderIds = null,
            )

        assertEquals(listOf("s2", "s1", "s3"), result.sessions.map(SessionData::id))
        assertEquals("New 2", result.sessions[0].name)
        assertEquals("New 1", result.sessions[1].name)
        assertTrue(result.remainingPendingOrderIds == null)
    }

    private fun session(
        id: String,
        name: String = id,
    ): SessionData =
        SessionData(
            id = id,
            name = name,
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

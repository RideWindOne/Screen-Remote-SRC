package com.screen.remote.android.feature.session.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.screen.remote.android.core.common.manager.HapticFeedbackManager
import com.screen.remote.android.core.data.repository.SessionData
import kotlinx.coroutines.delay

internal data class VisibleSessionItemBounds(
    val index: Int,
    val key: String,
    val offset: Int,
    val size: Int,
)

internal data class SessionReorderStep(
    val fromIndex: Int,
    val toIndex: Int,
    val offsetCompensationPx: Float,
)

internal data class ReconciledSessionOrder(
    val sessions: List<SessionData>,
    val remainingPendingOrderIds: List<String>?,
)

internal fun <T> moveSessionItem(
    items: List<T>,
    fromIndex: Int,
    toIndex: Int,
): List<T> {
    if (fromIndex !in items.indices || toIndex !in items.indices || fromIndex == toIndex) return items
    return items.toMutableList().apply {
        add(toIndex, removeAt(fromIndex))
    }
}

internal fun resolveSessionReorderStep(
    draggingKey: String,
    draggingOffsetPx: Float,
    visibleItems: List<VisibleSessionItemBounds>,
): SessionReorderStep? {
    val current = visibleItems.firstOrNull { it.key == draggingKey } ?: return null
    val draggedCenterY = current.offset + draggingOffsetPx + current.size / 2f

    if (draggingOffsetPx > 0f) {
        val next = visibleItems.firstOrNull { it.index == current.index + 1 } ?: return null
        val nextCenterY = next.offset + next.size / 2f
        if (draggedCenterY > nextCenterY) {
            return SessionReorderStep(
                fromIndex = current.index,
                toIndex = next.index,
                offsetCompensationPx = -(next.offset - current.offset).toFloat(),
            )
        }
    } else if (draggingOffsetPx < 0f) {
        val previous = visibleItems.firstOrNull { it.index == current.index - 1 } ?: return null
        val previousCenterY = previous.offset + previous.size / 2f
        if (draggedCenterY < previousCenterY) {
            return SessionReorderStep(
                fromIndex = current.index,
                toIndex = previous.index,
                offsetCompensationPx = (current.offset - previous.offset).toFloat(),
            )
        }
    }
    return null
}

internal fun resolveSessionEdgeAutoScrollDelta(
    itemTopPx: Float,
    itemBottomPx: Float,
    viewportStartPx: Float,
    viewportEndPx: Float,
    edgeZonePx: Float,
    maxStepPx: Float,
    canScrollBackward: Boolean,
    canScrollForward: Boolean,
): Float {
    if (edgeZonePx <= 0f || maxStepPx <= 0f) return 0f

    val topPenetration = (viewportStartPx + edgeZonePx) - itemTopPx
    if (topPenetration > 0f && canScrollBackward) {
        val fraction = (topPenetration / edgeZonePx).coerceIn(0f, 1f)
        return -(maxStepPx * fraction)
    }

    val bottomPenetration = itemBottomPx - (viewportEndPx - edgeZonePx)
    if (bottomPenetration > 0f && canScrollForward) {
        val fraction = (bottomPenetration / edgeZonePx).coerceIn(0f, 1f)
        return maxStepPx * fraction
    }

    return 0f
}

internal fun reconcileDisplayedSessions(
    sourceSessions: List<SessionData>,
    currentDisplayed: List<SessionData>,
    draggingId: String?,
    pendingCommittedOrderIds: List<String>?,
): ReconciledSessionOrder {
    val sourceById = sourceSessions.associateBy(SessionData::id)

    if (draggingId != null) {
        if (draggingId !in sourceById) {
            return ReconciledSessionOrder(sessions = sourceSessions, remainingPendingOrderIds = null)
        }
        val refreshed =
            buildList(sourceSessions.size) {
                val seen = HashSet<String>(sourceSessions.size)
                currentDisplayed.forEach { existing ->
                    val latest = sourceById[existing.id]
                    if (latest != null && seen.add(latest.id)) {
                        add(latest)
                    }
                }
                sourceSessions.forEach { session ->
                    if (seen.add(session.id)) {
                        add(session)
                    }
                }
            }
        return ReconciledSessionOrder(sessions = refreshed, remainingPendingOrderIds = pendingCommittedOrderIds)
    }

    if (pendingCommittedOrderIds != null) {
        val sourceIds = sourceSessions.map(SessionData::id)
        if (sourceIds == pendingCommittedOrderIds) {
            return ReconciledSessionOrder(sessions = sourceSessions, remainingPendingOrderIds = null)
        }
        if (sourceIds.size == pendingCommittedOrderIds.size && sourceIds.toSet() == pendingCommittedOrderIds.toSet()) {
            val ordered = pendingCommittedOrderIds.mapNotNull(sourceById::get)
            return ReconciledSessionOrder(sessions = ordered, remainingPendingOrderIds = pendingCommittedOrderIds)
        }
        return ReconciledSessionOrder(sessions = sourceSessions, remainingPendingOrderIds = null)
    }

    return ReconciledSessionOrder(sessions = sourceSessions, remainingPendingOrderIds = null)
}

@Stable
internal class SessionListDragState(
    private val lazyListState: LazyListState,
    private val hapticFeedback: HapticFeedback,
    private val edgeAutoScrollZonePx: Float,
    private val maxAutoScrollStepPx: Float,
    private val sourceSessionsProvider: () -> List<SessionData>,
    private val onCommitOrderProvider: () -> (List<String>) -> Unit,
) {
    private var dragSessions by mutableStateOf<List<SessionData>>(emptyList())

    var draggingSessionId by mutableStateOf<String?>(null)
        private set

    var draggingOffsetPx by mutableFloatStateOf(0f)
        private set

    var pendingCommittedOrderIds by mutableStateOf<List<String>?>(null)
        private set

    private var initialDragOrderIds: List<String> = emptyList()

    val isAnyDragging: Boolean
        get() = draggingSessionId != null

    fun displayedSessions(sourceSessions: List<SessionData>): List<SessionData> =
        reconcileDisplayedSessions(
            sourceSessions = sourceSessions,
            currentDisplayed = if (draggingSessionId != null) dragSessions else sourceSessions,
            draggingId = draggingSessionId,
            pendingCommittedOrderIds = pendingCommittedOrderIds,
        ).sessions

    fun syncSourceSessions(sourceSessions: List<SessionData>) {
        val reconciled =
            reconcileDisplayedSessions(
                sourceSessions = sourceSessions,
                currentDisplayed = if (draggingSessionId != null) dragSessions else sourceSessions,
                draggingId = draggingSessionId,
                pendingCommittedOrderIds = pendingCommittedOrderIds,
            )
        if (draggingSessionId != null) {
            dragSessions = reconciled.sessions
            if (dragSessions.none { it.id == draggingSessionId }) {
                draggingSessionId = null
                draggingOffsetPx = 0f
                initialDragOrderIds = emptyList()
                dragSessions = emptyList()
            }
        }
        pendingCommittedOrderIds = reconciled.remainingPendingOrderIds
    }

    fun clearPendingCommit() {
        pendingCommittedOrderIds = null
    }

    fun startDrag(sessionId: String) {
        val currentList = displayedSessions(sourceSessionsProvider())
        if (currentList.size < 2) return
        if (currentList.none { it.id == sessionId }) return
        pendingCommittedOrderIds = null
        dragSessions = currentList
        initialDragOrderIds = currentList.map(SessionData::id)
        draggingSessionId = sessionId
        draggingOffsetPx = 0f
        performHaptic(HapticFeedbackType.LongPress)
    }

    fun dragBy(deltaY: Float) {
        val activeId = draggingSessionId ?: return
        draggingOffsetPx += deltaY
        applyReorderStepIfNeeded(activeId)
    }

    fun finishDrag() {
        if (draggingSessionId == null) return
        val finalOrderIds = dragSessions.map(SessionData::id)
        val changed = finalOrderIds != initialDragOrderIds
        draggingSessionId = null
        draggingOffsetPx = 0f
        initialDragOrderIds = emptyList()
        dragSessions = emptyList()
        if (changed) {
            pendingCommittedOrderIds = finalOrderIds
            onCommitOrderProvider().invoke(finalOrderIds)
        }
    }

    fun cancelDrag() {
        if (draggingSessionId == null) return
        draggingSessionId = null
        draggingOffsetPx = 0f
        initialDragOrderIds = emptyList()
        dragSessions = emptyList()
        pendingCommittedOrderIds = null
    }

    suspend fun performEdgeAutoScrollTick() {
        val activeId = draggingSessionId ?: return
        val layoutInfo = lazyListState.layoutInfo
        val currentItem =
            layoutInfo.visibleItemsInfo.firstOrNull { it.key == activeId } ?: return
        val itemTop = currentItem.offset + draggingOffsetPx
        val itemBottom = itemTop + currentItem.size
        val scrollDelta =
            resolveSessionEdgeAutoScrollDelta(
                itemTopPx = itemTop,
                itemBottomPx = itemBottom,
                viewportStartPx = layoutInfo.viewportStartOffset.toFloat(),
                viewportEndPx = layoutInfo.viewportEndOffset.toFloat(),
                edgeZonePx = edgeAutoScrollZonePx,
                maxStepPx = maxAutoScrollStepPx,
                canScrollBackward = lazyListState.canScrollBackward,
                canScrollForward = lazyListState.canScrollForward,
            )
        if (scrollDelta == 0f) return

        val consumed = lazyListState.scrollBy(scrollDelta)
        if (consumed != 0f) {
            draggingOffsetPx += consumed
            applyReorderStepIfNeeded(activeId)
        }
    }

    private fun applyReorderStepIfNeeded(activeId: String) {
        val workingIndex = dragSessions.indexOfFirst { it.id == activeId }
        if (workingIndex < 0) return

        val visibleBounds =
            lazyListState.layoutInfo.visibleItemsInfo.mapNotNull { info ->
                val key = info.key as? String ?: return@mapNotNull null
                VisibleSessionItemBounds(
                    index = info.index,
                    key = key,
                    offset = info.offset,
                    size = info.size,
                )
            }
        val currentBounds = visibleBounds.firstOrNull { it.key == activeId } ?: return
        // Wait for Compose layout to reflect the previous swap before evaluating another step.
        if (currentBounds.index != workingIndex) return

        val step =
            resolveSessionReorderStep(
                draggingKey = activeId,
                draggingOffsetPx = draggingOffsetPx,
                visibleItems = visibleBounds,
            ) ?: return

        val preserveTopAnchor = step.fromIndex == 0 || step.toIndex == 0
        val firstVisibleIndex = lazyListState.firstVisibleItemIndex
        val firstVisibleOffset = lazyListState.firstVisibleItemScrollOffset

        dragSessions = moveSessionItem(dragSessions, step.fromIndex, step.toIndex)
        draggingOffsetPx += step.offsetCompensationPx
        if (preserveTopAnchor) {
            lazyListState.requestScrollToItem(firstVisibleIndex, firstVisibleOffset)
        }
        performHaptic(HapticFeedbackType.TextHandleMove)
    }

    private fun performHaptic(type: HapticFeedbackType) {
        if (HapticFeedbackManager.isEnabled) {
            hapticFeedback.performHapticFeedback(type)
        }
    }
}

@Composable
internal fun rememberSessionListDragState(
    lazyListState: LazyListState,
    sessions: List<SessionData>,
    onReorderCommit: (List<String>) -> Unit,
): SessionListDragState {
    val hapticFeedback = LocalHapticFeedback.current
    val density = LocalDensity.current
    val edgeAutoScrollZonePx = remember(density) { with(density) { 64.dp.toPx() } }
    val maxAutoScrollStepPx = remember(density) { with(density) { 14.dp.toPx() } }
    val currentSessions by rememberUpdatedState(sessions)
    val currentOnReorderCommit by rememberUpdatedState(onReorderCommit)

    val state =
        remember(lazyListState, hapticFeedback, edgeAutoScrollZonePx, maxAutoScrollStepPx) {
            SessionListDragState(
                lazyListState = lazyListState,
                hapticFeedback = hapticFeedback,
                edgeAutoScrollZonePx = edgeAutoScrollZonePx,
                maxAutoScrollStepPx = maxAutoScrollStepPx,
                sourceSessionsProvider = { currentSessions },
                onCommitOrderProvider = { currentOnReorderCommit },
            )
        }

    LaunchedEffect(sessions) {
        state.syncSourceSessions(sessions)
    }

    LaunchedEffect(state.pendingCommittedOrderIds) {
        if (state.pendingCommittedOrderIds != null) {
            delay(1_000L)
            state.clearPendingCommit()
        }
    }

    LaunchedEffect(state.draggingSessionId) {
        if (state.draggingSessionId == null) return@LaunchedEffect
        while (state.draggingSessionId != null) {
            withFrameMillis { }
            state.performEdgeAutoScrollTick()
        }
    }

    return state
}

@Composable
internal fun SessionDragHandle(
    sessionId: String,
    enabled: Boolean,
    isDragging: Boolean,
    tint: Color,
    contentDescription: String,
    onDragStart: () -> Unit,
    onDragDelta: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentEnabled by rememberUpdatedState(enabled)
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDragDelta by rememberUpdatedState(onDragDelta)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val currentOnDragCancel by rememberUpdatedState(onDragCancel)

    Box(
        modifier =
            modifier
                .size(32.dp)
                .pointerInput(sessionId) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (!currentEnabled) return@awaitEachGesture
                        down.consume()
                        var initialDeltaY = 0f
                        val dragChange =
                            awaitTouchSlopOrCancellation(down.id) { change, over ->
                                change.consume()
                                initialDeltaY = over.y
                            }
                        if (dragChange != null) {
                            currentOnDragStart()
                            if (initialDeltaY != 0f) {
                                currentOnDragDelta(initialDeltaY)
                            }
                            val finished =
                                drag(dragChange.id) { change ->
                                    val deltaY = change.positionChange().y
                                    change.consume()
                                    if (deltaY != 0f) {
                                        currentOnDragDelta(deltaY)
                                    }
                                }
                            if (finished) {
                                currentOnDragEnd()
                            } else {
                                currentOnDragCancel()
                            }
                        }
                    }
                },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Default.DragHandle,
            contentDescription = contentDescription,
            tint =
                tint.copy(
                    alpha =
                        when {
                            isDragging -> 1f
                            enabled -> 0.78f
                            else -> 0.4f
                        },
                ),
            modifier = Modifier.size(20.dp),
        )
    }
}

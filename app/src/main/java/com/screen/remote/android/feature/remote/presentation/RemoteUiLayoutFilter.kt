package com.screen.remote.android.feature.remote.presentation

import com.screen.remote.android.feature.remote.model.RemoteUiLayoutBounds
import com.screen.remote.android.feature.remote.model.RemoteUiLayoutLabelSource
import com.screen.remote.android.feature.remote.model.RemoteUiLayoutNode
import com.screen.remote.android.feature.remote.model.RemoteUiLayoutNodeKind

private val IGNORED_RESOURCE_NAMES =
    setOf(
        "navigationbarbackground",
        "statusbarbackground",
        "navigationbarframe",
        "navbarbackground",
    )
private val IGNORED_CLASS_NAMES =
    setOf(
        "navigationbarbackground",
        "statusbarbackground",
    )

internal fun shouldRender(node: RemoteUiLayoutNode): Boolean {
    if (!node.visibleToUser || !node.bounds.hasArea()) {
        return false
    }

    if (shouldIgnoreSystemNode(node)) {
        return false
    }

    val hasSemanticContent =
        node.label.isNotBlank() ||
            node.text.isNotBlank() ||
            node.contentDescription.isNotBlank()
    val isInterestingLeaf =
        node.isLeaf &&
            node.kind in
            setOf(
                RemoteUiLayoutNodeKind.TEXT,
                RemoteUiLayoutNodeKind.BUTTON,
                RemoteUiLayoutNodeKind.TOGGLE,
            )
    val isUsefulImageLeaf =
        node.isLeaf &&
            node.kind == RemoteUiLayoutNodeKind.IMAGE &&
            node.bounds.width in 16..160 &&
            node.bounds.height in 16..160
    val isInteractiveLeaf =
        node.isLeaf &&
            (node.clickable || node.focusable || node.checkable || node.scrollable)
    val isSemanticContainer =
        node.kind == RemoteUiLayoutNodeKind.CONTAINER &&
            node.hasInputDescendant &&
            (node.hasTextDescendant || node.hasButtonDescendant)
    val isLabeledInteractiveContainer =
        node.kind == RemoteUiLayoutNodeKind.CONTAINER &&
            node.label.isNotBlank() &&
            (node.clickable || node.focusable)
    val isCustomCheckContainer =
        node.kind == RemoteUiLayoutNodeKind.CONTAINER &&
            node.clickable &&
            looksLikeCheckableContainer(node)

    return when {
        node.kind == RemoteUiLayoutNodeKind.INPUT -> true
        node.kind == RemoteUiLayoutNodeKind.TOGGLE -> true
        isSemanticContainer -> true
        isLabeledInteractiveContainer -> true
        isCustomCheckContainer -> true
        hasSemanticContent && node.kind != RemoteUiLayoutNodeKind.CONTAINER -> true
        isInterestingLeaf -> true
        isUsefulImageLeaf -> true
        isInteractiveLeaf -> true
        else -> false
    }
}

internal fun shouldIgnoreSystemNode(node: RemoteUiLayoutNode): Boolean {
    val resourceName =
        node.resourceId
            .substringAfterLast('/')
            .substringAfterLast(':')
            .trim()
            .lowercase()

    if (resourceName in IGNORED_RESOURCE_NAMES) {
        return true
    }

    if (shouldIgnoreDecorativeIndicatorNode(node, resourceName)) {
        return true
    }

    val shortClassName = node.className.substringAfterLast('.').lowercase()
    return shortClassName in IGNORED_CLASS_NAMES
}

internal fun shouldIgnoreDecorativeIndicatorNode(
    node: RemoteUiLayoutNode,
    resourceName: String,
): Boolean {
    if (node.kind != RemoteUiLayoutNodeKind.IMAGE) {
        return false
    }
    if (node.text.isNotBlank() || node.contentDescription.isNotBlank()) {
        return false
    }
    if (!node.isLeaf) {
        return false
    }

    val looksLikeCheckIndicator =
        resourceName.contains("confirm") ||
            resourceName.contains("check") ||
            resourceName.contains("tick")

    val isSmallIndicator = node.bounds.width <= 80 && node.bounds.height <= 80
    return looksLikeCheckIndicator && isSmallIndicator
}

internal fun postProcess(nodes: List<RemoteUiLayoutNode>): List<RemoteUiLayoutNode> {
    val sorted =
        nodes.sortedWith(
            compareByDescending<RemoteUiLayoutNode> { nodePriority(it) }
                .thenByDescending { it.bounds.area() },
        )

    val kept = mutableListOf<RemoteUiLayoutNode>()
    sorted.forEach { candidate ->
        if (kept.none { existing -> isRedundant(candidate, existing) }) {
            kept += candidate
        }
    }
    return kept.sortedByDescending { it.bounds.area() }
}

internal fun isRedundant(
    candidate: RemoteUiLayoutNode,
    existing: RemoteUiLayoutNode,
): Boolean {
    val overlapRatio = overlapOverSmallerArea(candidate.bounds, existing.bounds)
    if (overlapRatio < 0.88f) {
        return false
    }

    val candidateNormalized = normalizeForComparison(candidate.label)
    val existingNormalized = normalizeForComparison(existing.label)
    if (candidateNormalized.isNotBlank() && candidateNormalized == existingNormalized) {
        return true
    }

    if (existing.kind == RemoteUiLayoutNodeKind.CONTAINER &&
        candidate.kind == RemoteUiLayoutNodeKind.CONTAINER &&
        existing.label.isBlank() &&
        candidate.label.isBlank() &&
        candidate.bounds.area() <= existing.bounds.area()
    ) {
        return true
    }

    if (
        existing.labelSource == RemoteUiLayoutLabelSource.TEXT &&
        candidate.labelSource != RemoteUiLayoutLabelSource.TEXT &&
        candidate.kind != RemoteUiLayoutNodeKind.TOGGLE
    ) {
        return true
    }

    return existing.kind in setOf(RemoteUiLayoutNodeKind.TEXT, RemoteUiLayoutNodeKind.INPUT) &&
        candidate.kind in setOf(
        RemoteUiLayoutNodeKind.BUTTON,
        RemoteUiLayoutNodeKind.IMAGE,
        RemoteUiLayoutNodeKind.OTHER
    )
}

internal fun overlapOverSmallerArea(
    a: RemoteUiLayoutBounds,
    b: RemoteUiLayoutBounds,
): Float {
    val intersectionLeft = maxOf(a.left, b.left)
    val intersectionTop = maxOf(a.top, b.top)
    val intersectionRight = minOf(a.right, b.right)
    val intersectionBottom = minOf(a.bottom, b.bottom)
    if (intersectionRight <= intersectionLeft || intersectionBottom <= intersectionTop) {
        return 0f
    }

    val intersectionArea =
        (intersectionRight - intersectionLeft).toLong() * (intersectionBottom - intersectionTop).toLong()
    val smallerArea = minOf(a.area(), b.area()).coerceAtLeast(1L)
    return intersectionArea.toFloat() / smallerArea.toFloat()
}

internal fun normalizeForComparison(label: String): String = label.lowercase().replace(WHITESPACE_REGEX, "").trim()

internal fun nodePriority(node: RemoteUiLayoutNode): Int {
    val sourceScore =
        when (node.labelSource) {
            RemoteUiLayoutLabelSource.TEXT -> 40
            RemoteUiLayoutLabelSource.CONTENT_DESCRIPTION -> 30
            RemoteUiLayoutLabelSource.RESOURCE_ID -> 20
            RemoteUiLayoutLabelSource.FALLBACK -> 10
        }
    val kindScore =
        when (node.kind) {
            RemoteUiLayoutNodeKind.INPUT -> 12
            RemoteUiLayoutNodeKind.TOGGLE -> 11
            RemoteUiLayoutNodeKind.BUTTON -> 10
            RemoteUiLayoutNodeKind.TEXT -> 7
            RemoteUiLayoutNodeKind.IMAGE -> 3
            RemoteUiLayoutNodeKind.OTHER -> 2
            RemoteUiLayoutNodeKind.CONTAINER -> 1
        }
    return sourceScore + kindScore
}

internal fun inferViewportBounds(nodes: List<RemoteUiLayoutNode>): RemoteUiLayoutBounds {
    if (nodes.isEmpty()) {
        return RemoteUiLayoutBounds(0, 0, 1, 1)
    }
    return RemoteUiLayoutBounds(
        left = nodes.minOf { it.bounds.left },
        top = nodes.minOf { it.bounds.top },
        right = nodes.maxOf { it.bounds.right },
        bottom = nodes.maxOf { it.bounds.bottom },
    )
}

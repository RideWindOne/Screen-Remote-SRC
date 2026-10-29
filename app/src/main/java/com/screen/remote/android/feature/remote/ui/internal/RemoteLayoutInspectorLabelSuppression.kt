package com.screen.remote.android.feature.remote.ui.internal

import com.screen.remote.android.feature.remote.model.RemoteUiLayoutLabelSource
import com.screen.remote.android.feature.remote.model.RemoteUiLayoutNode
import com.screen.remote.android.feature.remote.model.RemoteUiLayoutNodeKind
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

internal fun shouldSuppressNodeLabel(
    node: RemoteUiLayoutNode,
    allNodes: List<RemoteUiLayoutNode>,
): Boolean {
    if (node.kind in setOf(RemoteUiLayoutNodeKind.TEXT, RemoteUiLayoutNodeKind.INPUT)) {
        return false
    }

    if (node.labelSource == RemoteUiLayoutLabelSource.TEXT) {
        return false
    }

    val sameComponentHasPrimaryLabel =
        node.componentKey != null &&
            allNodes.any { other ->
                other !== node &&
                    other.componentKey == node.componentKey &&
                    other.label.isNotBlank() &&
                    other.labelSource != RemoteUiLayoutLabelSource.RESOURCE_ID
            }

    if (sameComponentHasPrimaryLabel) {
        return true
    }

    val hasNearbyPrimaryTextLabel =
        node.kind == RemoteUiLayoutNodeKind.IMAGE &&
            node.labelSource == RemoteUiLayoutLabelSource.RESOURCE_ID &&
            allNodes.any { other ->
                other !== node &&
                    other.kind == RemoteUiLayoutNodeKind.TEXT &&
                    other.label.isNotBlank() &&
                    other.labelSource != RemoteUiLayoutLabelSource.RESOURCE_ID &&
                    other.packageName == node.packageName &&
                    (
                        (
                            horizontalOverlapRatio(node, other) >= 0.4f &&
                                verticalGap(node, other) in 0..80 &&
                                isLikelyNodeSpecificStackedTextLabel(node, other)
                            ) ||
                            (verticalOverlapRatio(node, other) >= 0.4f && horizontalGap(node, other) in 0..80)
                        )
            }

    if (hasNearbyPrimaryTextLabel) {
        return true
    }

    val hasLargerResourceNamedSiblingInSameComponent =
        node.componentKey != null &&
            node.labelSource == RemoteUiLayoutLabelSource.RESOURCE_ID &&
            allNodes.any { other ->
                other !== node &&
                    other.componentKey == node.componentKey &&
                    other.label.isNotBlank() &&
                    other.labelSource == RemoteUiLayoutLabelSource.RESOURCE_ID &&
                    (
                        other.bounds.area() > node.bounds.area() ||
                            (
                                other.bounds.area() == node.bounds.area() &&
                                    other.bounds.width > node.bounds.width
                                ) ||
                            (
                                other.bounds.area() == node.bounds.area() &&
                                    other.bounds.width == node.bounds.width &&
                                    other.resourceId < node.resourceId
                                )
                        )
            }

    if (hasLargerResourceNamedSiblingInSameComponent) {
        return true
    }

    val isGroupContainerLabel =
        node.labelSource == RemoteUiLayoutLabelSource.RESOURCE_ID &&
            node.kind == RemoteUiLayoutNodeKind.CONTAINER &&
            (
                node.resourceId.lowercase().contains("layout_") ||
                    node.resourceId.lowercase().contains("_group") ||
                    node.resourceId.lowercase().contains("container")
                ) &&
            allNodes.any { other ->
                other !== node &&
                    other.packageName == node.packageName &&
                    other.kind == RemoteUiLayoutNodeKind.TEXT &&
                    other.label.isNotBlank() &&
                    containsBounds(node, other)
            }

    if (isGroupContainerLabel) {
        return true
    }

    if (node.kind == RemoteUiLayoutNodeKind.IMAGE && node.labelSource == RemoteUiLayoutLabelSource.RESOURCE_ID) {
        val overlappedLabeledNode =
            allNodes.any { other ->
                other !== node &&
                    other.label.isNotBlank() &&
                    other.labelSource != RemoteUiLayoutLabelSource.RESOURCE_ID &&
                    other.packageName == node.packageName &&
                    other.bounds.area() >= node.bounds.area() &&
                    overlapOverSmallerArea(node, other) >= 0.6f
            }
        if (overlappedLabeledNode) {
            return true
        }
    }

    val hasAdjacentTextLabel = allNodes.any { other ->
        other !== node &&
            other.kind == RemoteUiLayoutNodeKind.TEXT &&
            other.label.isNotBlank() &&
            other.packageName == node.packageName &&
            verticalOverlapRatio(node, other) >= 0.6f &&
            horizontalGap(node, other) in 0..36
    }

    if (hasAdjacentTextLabel) {
        return true
    }

    val hasStackedTextLabel = allNodes.any { other ->
        other !== node &&
            other.kind == RemoteUiLayoutNodeKind.TEXT &&
            other.label.isNotBlank() &&
            other.labelSource != RemoteUiLayoutLabelSource.RESOURCE_ID &&
            other.packageName == node.packageName &&
            horizontalOverlapRatio(node, other) >= 0.6f &&
            verticalGap(node, other) in 0..48 &&
            isLikelyNodeSpecificStackedTextLabel(node, other)
    }

    if (hasStackedTextLabel) {
        return true
    }

    val hasLabeledAncestor = allNodes.any { other ->
        other !== node &&
            other.label.isNotBlank() &&
            other.labelSource != RemoteUiLayoutLabelSource.RESOURCE_ID &&
            other.packageName == node.packageName &&
            other.bounds.area() >= node.bounds.area() &&
            containsBounds(other, node)
    }

    if (hasLabeledAncestor) {
        return true
    }

    val hasLabeledOverlap = allNodes.any { other ->
        other !== node &&
            other.label.isNotBlank() &&
            other.labelSource != RemoteUiLayoutLabelSource.RESOURCE_ID &&
            other.packageName == node.packageName &&
            other.bounds.area() >= node.bounds.area() &&
            overlapOverSmallerArea(node, other) >= 0.88f
    }

    return hasLabeledOverlap
}

private fun isLikelyNodeSpecificStackedTextLabel(
    node: RemoteUiLayoutNode,
    textNode: RemoteUiLayoutNode,
): Boolean {
    val maxTextWidth = max(node.bounds.width, 1) * 1.5f
    if (textNode.bounds.width > maxTextWidth.roundToInt()) {
        return false
    }

    val nodeCenterX = (node.bounds.left + node.bounds.right) / 2f
    val textCenterX = (textNode.bounds.left + textNode.bounds.right) / 2f
    val maxCenterOffset = max(node.bounds.width, 1) * 0.25f
    return abs(nodeCenterX - textCenterX) <= maxCenterOffset
}

private fun verticalOverlapRatio(
    a: RemoteUiLayoutNode,
    b: RemoteUiLayoutNode,
): Float {
    val intersectionTop = maxOf(a.bounds.top, b.bounds.top)
    val intersectionBottom = minOf(a.bounds.bottom, b.bounds.bottom)
    if (intersectionBottom <= intersectionTop) {
        return 0f
    }
    val intersectionHeight = intersectionBottom - intersectionTop
    val smallerHeight = minOf(a.bounds.height, b.bounds.height).coerceAtLeast(1)
    return intersectionHeight.toFloat() / smallerHeight.toFloat()
}

private fun horizontalGap(
    a: RemoteUiLayoutNode,
    b: RemoteUiLayoutNode,
): Int =
    when {
        b.bounds.left >= a.bounds.right -> b.bounds.left - a.bounds.right
        a.bounds.left >= b.bounds.right -> a.bounds.left - b.bounds.right
        else -> 0
    }

private fun verticalGap(
    a: RemoteUiLayoutNode,
    b: RemoteUiLayoutNode,
): Int =
    when {
        b.bounds.top >= a.bounds.bottom -> b.bounds.top - a.bounds.bottom
        a.bounds.top >= b.bounds.bottom -> a.bounds.top - b.bounds.bottom
        else -> 0
    }

private fun horizontalOverlapRatio(
    a: RemoteUiLayoutNode,
    b: RemoteUiLayoutNode,
): Float {
    val intersectionLeft = maxOf(a.bounds.left, b.bounds.left)
    val intersectionRight = minOf(a.bounds.right, b.bounds.right)
    if (intersectionRight <= intersectionLeft) {
        return 0f
    }
    val intersectionWidth = intersectionRight - intersectionLeft
    val smallerWidth = minOf(a.bounds.width, b.bounds.width).coerceAtLeast(1)
    return intersectionWidth.toFloat() / smallerWidth.toFloat()
}

private fun containsBounds(
    outer: RemoteUiLayoutNode,
    inner: RemoteUiLayoutNode,
): Boolean =
    outer.bounds.left <= inner.bounds.left &&
        outer.bounds.top <= inner.bounds.top &&
        outer.bounds.right >= inner.bounds.right &&
        outer.bounds.bottom >= inner.bounds.bottom

private fun overlapOverSmallerArea(
    a: RemoteUiLayoutNode,
    b: RemoteUiLayoutNode,
): Float {
    val intersectionLeft = maxOf(a.bounds.left, b.bounds.left)
    val intersectionTop = maxOf(a.bounds.top, b.bounds.top)
    val intersectionRight = minOf(a.bounds.right, b.bounds.right)
    val intersectionBottom = minOf(a.bounds.bottom, b.bounds.bottom)
    if (intersectionRight <= intersectionLeft || intersectionBottom <= intersectionTop) {
        return 0f
    }
    val intersectionArea =
        (intersectionRight - intersectionLeft).toLong() * (intersectionBottom - intersectionTop).toLong()
    val smallerArea = minOf(a.bounds.area(), b.bounds.area()).coerceAtLeast(1L)
    return intersectionArea.toFloat() / smallerArea.toFloat()
}

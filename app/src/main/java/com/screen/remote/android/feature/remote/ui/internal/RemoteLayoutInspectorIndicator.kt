package com.screen.remote.android.feature.remote.ui.internal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.screen.remote.android.feature.remote.model.RemoteUiLayoutNode
import com.screen.remote.android.feature.remote.model.RemoteUiLayoutNodeKind

internal fun shouldRenderArrowIndicator(node: RemoteUiLayoutNode): Boolean {
    val loweredResource = node.resourceId.lowercase()
    return node.label.isBlank() &&
        node.kind in setOf(RemoteUiLayoutNodeKind.IMAGE, RemoteUiLayoutNodeKind.OTHER, RemoteUiLayoutNodeKind.BUTTON) &&
        (
            loweredResource.contains("arrow") ||
                loweredResource.contains("dropdown") ||
                loweredResource.contains("expand") ||
                loweredResource.contains("chevron") ||
                loweredResource.contains("caret") ||
                loweredResource.contains("spinner") ||
                loweredResource.contains("region_image") ||
                loweredResource.contains("regionimage")
            )
}

internal fun shouldRenderToggleIndicator(node: RemoteUiLayoutNode): Boolean =
    node.kind == RemoteUiLayoutNodeKind.TOGGLE || looksLikeCustomCheckContainer(node)

internal data class OverlayIndicatorPlacement(
    val alignment: Alignment,
    val offsetX: Dp = 0.dp,
)

internal enum class ToggleIndicatorStyle {
    CHECKBOX,
    RADIO,
    SWITCH,
}

@Composable
internal fun BoxScope.ToggleIndicator(
    node: RemoteUiLayoutNode,
    placement: OverlayIndicatorPlacement,
) {
    when (toggleIndicatorStyle(node)) {
        ToggleIndicatorStyle.CHECKBOX -> CheckboxIndicator(node, placement)
        ToggleIndicatorStyle.RADIO -> RadioIndicator(node, placement)
        ToggleIndicatorStyle.SWITCH -> SwitchIndicator(node, placement)
    }
}

@Composable
private fun BoxScope.CheckboxIndicator(
    node: RemoteUiLayoutNode,
    placement: OverlayIndicatorPlacement,
) {
    val backgroundColor =
        if (node.isEffectivelyChecked) {
            Color(0xFF22C55E).copy(alpha = 0.92f)
        } else {
            Color(0xFF6B7280).copy(alpha = 0.72f)
        }
    val borderColor =
        if (node.isEffectivelyChecked) {
            Color(0xFF22C55E)
        } else {
            Color(0xFFD1D5DB).copy(alpha = 0.9f)
        }
    val iconTint =
        if (node.isEffectivelyChecked) {
            Color.White
        } else {
            Color(0xFFE5E7EB).copy(alpha = 0.82f)
        }

    Box(
        modifier =
            Modifier
                .align(placement.alignment)
                .offset(x = placement.offsetX)
                .size(16.dp)
                .background(backgroundColor, RoundedCornerShape(4.dp))
                .border(width = 1.dp, color = borderColor, shape = RoundedCornerShape(4.dp)),
    ) {
        Icon(
            imageVector = Icons.Default.Check,
            contentDescription = if (node.isEffectivelyChecked) "Checked" else "Unchecked checkbox",
            tint = iconTint,
            modifier = Modifier
                .align(Alignment.Center)
                .size(11.dp),
        )
    }
}

@Composable
private fun BoxScope.RadioIndicator(
    node: RemoteUiLayoutNode,
    placement: OverlayIndicatorPlacement,
) {
    val borderColor =
        if (node.isEffectivelyChecked) {
            Color(0xFF22C55E)
        } else {
            Color(0xFFD1D5DB).copy(alpha = 0.9f)
        }
    val outerBackground =
        if (node.isEffectivelyChecked) {
            Color(0xFF22C55E).copy(alpha = 0.18f)
        } else {
            Color(0xFF6B7280).copy(alpha = 0.12f)
        }
    val dotColor =
        if (node.isEffectivelyChecked) {
            Color(0xFF22C55E)
        } else {
            Color(0xFFD1D5DB).copy(alpha = 0.68f)
        }
    val dotSize = if (node.isEffectivelyChecked) 6.dp else 4.dp

    Box(
        modifier =
            Modifier
                .align(placement.alignment)
                .offset(x = placement.offsetX)
                .size(16.dp)
                .background(outerBackground, CircleShape)
                .border(width = 1.5.dp, color = borderColor, shape = CircleShape),
    ) {
        Box(
            modifier =
                Modifier
                    .align(Alignment.Center)
                    .size(dotSize)
                    .background(dotColor, CircleShape),
        )
    }
}

@Composable
private fun BoxScope.SwitchIndicator(
    node: RemoteUiLayoutNode,
    placement: OverlayIndicatorPlacement,
) {
    val trackColor =
        if (node.isEffectivelyChecked) {
            Color(0xFF22C55E).copy(alpha = 0.9f)
        } else {
            Color(0xFF6B7280).copy(alpha = 0.78f)
        }
    val trackBorder =
        if (node.isEffectivelyChecked) {
            Color(0xFF22C55E)
        } else {
            Color(0xFFD1D5DB).copy(alpha = 0.82f)
        }
    val thumbColor =
        if (node.isEffectivelyChecked) {
            Color.White
        } else {
            Color(0xFFE5E7EB)
        }

    Box(
        modifier =
            Modifier
                .align(placement.alignment)
                .offset(x = placement.offsetX)
                .width(26.dp)
                .height(16.dp)
                .background(trackColor, RoundedCornerShape(999.dp))
                .border(width = 1.dp, color = trackBorder, shape = RoundedCornerShape(999.dp)),
    ) {
        Box(
            modifier =
                Modifier
                    .align(if (node.isEffectivelyChecked) Alignment.CenterEnd else Alignment.CenterStart)
                    .offset(x = if (node.isEffectivelyChecked) (-2).dp else 2.dp)
                    .size(10.dp)
                    .background(thumbColor, CircleShape),
        )
    }
}

private fun toggleIndicatorStyle(node: RemoteUiLayoutNode): ToggleIndicatorStyle {
    val loweredClass = node.shortClassName.lowercase()
    val loweredResource = node.resourceId.lowercase()

    return when {
        loweredClass.contains("radio") ||
            loweredResource.contains(":id/rb_") ||
            loweredResource.contains("/rb_") -> ToggleIndicatorStyle.RADIO

        loweredClass.contains("switch") ||
            (loweredClass.contains("compoundbutton") &&
                !loweredClass.contains("radio") &&
                !loweredClass.contains("check")) ||
            loweredResource.contains(":id/sb_") ||
            loweredResource.contains("/sb_") -> ToggleIndicatorStyle.SWITCH

        else -> ToggleIndicatorStyle.CHECKBOX
    }
}

internal fun overlayIndicatorPlacement(
    node: RemoteUiLayoutNode,
    nodeWidth: Dp,
    nodeHeight: Dp,
): OverlayIndicatorPlacement {
    if (!shouldAnchorIndicatorToLeadingEdge(node)) {
        return OverlayIndicatorPlacement(alignment = Alignment.Center)
    }

    val preferredInset = nodeHeight * 0.12f
    val maxInsetCandidate = nodeWidth * 0.08f
    val maxInset = if (maxInsetCandidate < 10.dp) maxInsetCandidate else 10.dp
    val insetCandidate = if (preferredInset < maxInset) preferredInset else maxInset
    val inset = if (insetCandidate > 2.dp) insetCandidate else 2.dp
    return OverlayIndicatorPlacement(
        alignment = Alignment.CenterStart,
        offsetX = inset,
    )
}

private fun shouldAnchorIndicatorToLeadingEdge(node: RemoteUiLayoutNode): Boolean {
    val hasInlineLabel =
        node.text.isNotBlank() ||
            node.label.isNotBlank() ||
            node.contentDescription.isNotBlank()

    if (!node.checkable || !hasInlineLabel) {
        return false
    }

    return node.bounds.width > node.bounds.height
}

private fun looksLikeCustomCheckContainer(node: RemoteUiLayoutNode): Boolean {
    val lowered = node.resourceId.lowercase()
    return node.kind == RemoteUiLayoutNodeKind.CONTAINER &&
        node.clickable &&
        (
            lowered.contains("check") ||
                lowered.contains("checkbox") ||
                lowered.contains("confirm") ||
                lowered.contains("agree") ||
                lowered.contains("accept") ||
                lowered.contains("consent") ||
                lowered.contains("policy")
            )
}

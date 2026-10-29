package com.screen.remote.android.feature.remote.ui.internal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.screen.remote.android.R
import com.screen.remote.android.feature.remote.model.RemoteUiLayoutNode
import com.screen.remote.android.feature.remote.model.RemoteUiLayoutNodeKind
import com.screen.remote.android.feature.remote.model.RemoteUiLayoutSnapshot
import kotlin.math.max
import kotlin.math.roundToInt

private val OverlayToolbarBackgroundColor = Color(0xEA2C2C2E)
private val OverlayLabelExtraBorrow = 3.dp
private val OverlayLabelMinWidth = 16.dp
private val OverlayLabelHorizontalPadding = 2.dp
private val OverlayLabelVerticalPadding = 1.dp
private val OverlayLabelMinFont = 7.sp
private val OverlayLabelMaxFont = 9.sp
private val OverlayDisabledNodeColor = Color(0xFF9E9E9E)

@Composable
internal fun RemoteLayoutInspectorOverlay(
    snapshot: RemoteUiLayoutSnapshot?,
    nodes: List<RemoteUiLayoutNode>,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var toolbarOffset by remember { mutableStateOf(IntOffset(24, 24)) }
    val textMeasurer = rememberTextMeasurer()

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val viewportBounds = snapshot?.viewportBounds ?: inferViewportBounds(nodes)
        val viewportWidth = max(viewportBounds.width, 1).toFloat()
        val viewportHeight = max(viewportBounds.height, 1).toFloat()
        val availableWidthPx = constraints.maxWidth.toFloat()
        val availableHeightPx = constraints.maxHeight.toFloat()
        val scaleX = availableWidthPx / viewportWidth
        val scaleY = availableHeightPx / viewportHeight
        val extraBorrowPx = with(density) { OverlayLabelExtraBorrow.toPx() }
        val minWidthPx = with(density) { OverlayLabelMinWidth.toPx() }
        val horizontalPaddingPx = with(density) { OverlayLabelHorizontalPadding.toPx() }
        val verticalPaddingPx = with(density) { OverlayLabelVerticalPadding.toPx() }
        val minFontPx = with(density) { OverlayLabelMinFont.toPx() }
        val maxFontPx = with(density) { OverlayLabelMaxFont.toPx() }

        nodes.forEach { node ->
            val left = (node.bounds.left - viewportBounds.left) * scaleX
            val top = (node.bounds.top - viewportBounds.top) * scaleY
            val width = max(node.bounds.width * scaleX, 1f)
            val height = max(node.bounds.height * scaleY, 1f)
            val borderColor = if (node.enabled) overlayNodeColor(node) else OverlayDisabledNodeColor

            val nodeWidthDp = with(density) { width.toDp() }
            val nodeHeightDp = with(density) { height.toDp() }

            Box(
                modifier =
                    Modifier
                        .offset { IntOffset(left.roundToInt(), top.roundToInt()) }
                        .size(nodeWidthDp, nodeHeightDp)
                        .border(
                            width = 1.dp,
                            color = borderColor.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(2.dp),
                        ),
            ) {
                if (shouldRenderToggleIndicator(node)) {
                    val indicatorPlacement =
                        overlayIndicatorPlacement(
                            node = node,
                            nodeWidth = nodeWidthDp,
                            nodeHeight = nodeHeightDp,
                        )
                    ToggleIndicator(node, indicatorPlacement)
                }

                if (shouldRenderArrowIndicator(node)) {
                    Icon(
                        imageVector = Icons.Default.ExpandMore,
                        contentDescription = "Dropdown or expandable",
                        tint = Color.Black.copy(alpha = 0.78f),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(14.dp),
                    )
                }

                val displayLabel =
                        node.label
                            ?.takeIf { it.isNotBlank() }
                            ?: node.contentDescription?.takeIf { it.isNotBlank() }
                            ?: node.text?.takeIf { it.isNotBlank() }
                            ?: node.resourceId.substringAfterLast("/").takeIf { it.isNotBlank() }
                            ?: ""
                val shouldShowNodeLabel = displayLabel.isNotBlank() && !shouldSuppressNodeLabel(node, nodes)
                if (shouldShowNodeLabel) {
                    val availableLabelWidthPx =
                        max(
                            width + extraBorrowPx * 2f - horizontalPaddingPx * 2f,
                            minWidthPx,
                        )
                    val availableLabelHeightPx = max(height - verticalPaddingPx * 2f, 1f)

                    var chosenFontSize = OverlayLabelMinFont
                    var chosenEllipsis = false

                    for (candidateSp in listOf(OverlayLabelMaxFont.value, 8f, OverlayLabelMinFont.value)) {
                        val candidateFontSize = candidateSp.sp
                        val layoutResult =
                            textMeasurer.measure(
                                text = AnnotatedString(displayLabel),
                                style = overlayLabelStyle(candidateFontSize),
                                constraints =
                                    Constraints(
                                        maxWidth = availableLabelWidthPx.roundToInt(),
                                    ),
                                maxLines = 1,
                                overflow = TextOverflow.Clip,
                            )
                        val fitsWidth = layoutResult.size.width <= availableLabelWidthPx
                        val fitsHeight = layoutResult.size.height <= availableLabelHeightPx
                        if (fitsWidth && fitsHeight) {
                            chosenFontSize = candidateFontSize
                            chosenEllipsis = false
                            break
                        }
                    }

                    if (chosenFontSize == OverlayLabelMinFont) {
                        val minLayoutResult =
                            textMeasurer.measure(
                                text = AnnotatedString(displayLabel),
                                style = overlayLabelStyle(OverlayLabelMinFont),
                                constraints =
                                    Constraints(
                                        maxWidth = availableLabelWidthPx.roundToInt(),
                                    ),
                                maxLines = 1,
                                overflow = TextOverflow.Clip,
                            )
                        if (minLayoutResult.size.width > availableLabelWidthPx || minLayoutResult.size.height > availableLabelHeightPx) {
                            chosenEllipsis = true
                        }
                    }

                    val finalLayoutResult =
                        textMeasurer.measure(
                            text = AnnotatedString(displayLabel),
                            style = overlayLabelStyle(chosenFontSize),
                            constraints =
                                Constraints(
                                    maxWidth = availableLabelWidthPx.roundToInt(),
                                ),
                            maxLines = 1,
                            overflow = if (chosenEllipsis) TextOverflow.Ellipsis else TextOverflow.Clip,
                        )

                    val textWidthDp = with(density) { finalLayoutResult.size.width.toDp() }
                    val labelBoxWidthDp = textWidthDp + (OverlayLabelHorizontalPadding * 2)

                    Surface(
                        modifier =
                            Modifier
                                .align(Alignment.Center)
                                .size(width = labelBoxWidthDp, height = nodeHeightDp),
                        color = Color.White.copy(alpha = 0.92f),
                        shape = RoundedCornerShape(2.dp),
                        tonalElevation = 0.dp,
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .padding(
                                        horizontal = OverlayLabelHorizontalPadding,
                                        vertical = OverlayLabelVerticalPadding,
                                    ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = displayLabel,
                                style = overlayLabelStyle(chosenFontSize),
                                maxLines = 1,
                                overflow = if (chosenEllipsis) TextOverflow.Ellipsis else TextOverflow.Clip,
                            )
                        }
                    }
                }
            }
        }

        Box(
            modifier =
                Modifier
                    .offset { toolbarOffset }
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            toolbarOffset =
                                IntOffset(
                                    x = (toolbarOffset.x + dragAmount.x.roundToInt()).coerceIn(0, max(constraints.maxWidth - 180, 0)),
                                    y = (toolbarOffset.y + dragAmount.y.roundToInt()).coerceIn(0, max(constraints.maxHeight - 80, 0)),
                                )
                        }
                    },
        ) {
            Surface(
                shape = CircleShape,
                color = OverlayToolbarBackgroundColor,
                tonalElevation = 6.dp,
                shadowElevation = 8.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onRefresh,
                        enabled = !isLoading,
                        modifier = Modifier.size(36.dp),
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = Color.White,
                            )
                        } else {
                            Icon(
                                painter = painterResource(R.drawable.ic_toolbar_refresh),
                                contentDescription = "Refresh Layout Inspector",
                                modifier = Modifier.size(20.dp),
                                tint = Color.Unspecified,
                            )
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.Start,
                    ) {
                        Text(
                            text = "Inspector",
                            color = Color.White,
                            fontSize = 11.sp,
                            lineHeight = 12.sp,
                        )
                        Text(
                            text = "${nodes.size} nodes",
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 9.sp,
                            lineHeight = 10.sp,
                        )
                    }

                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_toolbar_close),
                            contentDescription = "Close Layout Inspector",
                            modifier = Modifier.size(18.dp),
                            tint = Color.Unspecified,
                        )
                    }
                }
            }
        }
    }
}

private fun overlayNodeColor(node: RemoteUiLayoutNode): Color =
    when (node.kind) {
        RemoteUiLayoutNodeKind.INPUT -> Color(0xFF4CAF50)
        RemoteUiLayoutNodeKind.BUTTON -> Color(0xFF64B5F6)
        RemoteUiLayoutNodeKind.TEXT -> Color(0xFFFFD54F)
        RemoteUiLayoutNodeKind.TOGGLE -> Color(0xFFFF8A65)
        RemoteUiLayoutNodeKind.IMAGE -> Color(0xFFBA68C8)
        RemoteUiLayoutNodeKind.CONTAINER -> Color(0xFF90A4AE)
        RemoteUiLayoutNodeKind.OTHER -> Color(0xFFE0E0E0)
    }

private fun overlayLabelStyle(initialFontSize: androidx.compose.ui.unit.TextUnit): TextStyle =
    TextStyle(
        fontSize = initialFontSize,
        lineHeight = (initialFontSize.value + 1f).sp,
        color = Color.Black,
    )

private fun inferViewportBounds(nodes: List<RemoteUiLayoutNode>) =
    if (nodes.isEmpty()) {
        com.screen.remote.android.feature.remote.model.RemoteUiLayoutBounds(0, 0, 1, 1)
    } else {
        com.screen.remote.android.feature.remote.model.RemoteUiLayoutBounds(
            left = nodes.minOf { it.bounds.left },
            top = nodes.minOf { it.bounds.top },
            right = nodes.maxOf { it.bounds.right },
            bottom = nodes.maxOf { it.bounds.bottom },
        )
    }

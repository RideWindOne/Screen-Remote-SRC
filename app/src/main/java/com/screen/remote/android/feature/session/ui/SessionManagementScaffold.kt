package com.screen.remote.android.feature.session.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.screen.remote.android.core.common.AppDimens
import com.screen.remote.android.core.designsystem.component.AppDivider
import com.screen.remote.android.core.i18n.ManagementTexts
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.FloatingActionButton as MiuixFloatingActionButton
import top.yukonga.miuix.kmp.basic.TopAppBar as MiuixTopAppBar
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val ManagementFabInset = 20.dp
private val ManagementFabIconSize = 18.dp

internal val SessionManagementCardShape = RoundedCornerShape(12.dp)
internal val SessionManagementPageBottomShape =
    RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp)
internal val SessionManagementControlShape = RoundedCornerShape(18.dp)
internal val SessionManagementControlHeight = 38.dp
internal const val SessionManagementPageOuterWidthFraction = 0.98f
internal const val SessionManagementContentWidthFraction = 0.95f
internal const val SessionManagementContentWidthWithinPageFraction =
    SessionManagementContentWidthFraction / SessionManagementPageOuterWidthFraction
internal val SessionManagementPageInnerTopPadding = 8.dp
internal val SessionManagementPageInnerBottomPadding = 8.dp

@Composable
internal fun SessionManagementPageFrame(
    modifier: Modifier = Modifier,
    clipBottom: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier =
            modifier.then(
                if (clipBottom) {
                    Modifier.clip(SessionManagementPageBottomShape)
                } else {
                    Modifier
                },
            ),
        content = content,
    )
}

@Composable
internal fun SessionManagementSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    onSearch: () -> Unit,
    placeholder: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val textStyle =
        MaterialTheme.typography.bodySmall.copy(
            color = MaterialTheme.colorScheme.onSurface,
        )

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier =
            modifier
                .fillMaxWidth()
                .height(SessionManagementControlHeight),
        singleLine = true,
        textStyle = textStyle,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
        decorationBox = { innerTextField ->
            Surface(
                modifier = Modifier.fillMaxSize(),
                shape = SessionManagementControlShape,
                color = Color.Transparent,
                border =
                    BorderStroke(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.72f),
                    ),
            ) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .padding(start = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (value.isEmpty()) {
                            Text(
                                text = placeholder,
                                style = textStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        innerTextField()
                    }
                    IconButton(
                        onClick = onSearch,
                        modifier = Modifier.size(SessionManagementControlHeight),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = contentDescription,
                        )
                    }
                }
            }
        },
    )
}

@Composable
internal fun SessionManagementLoadingBar(modifier: Modifier = Modifier) {
    LinearProgressIndicator(
        modifier =
            modifier
                .fillMaxWidth()
                .height(2.dp)
                .zIndex(2f),
    )
}

@Composable
internal fun SessionManagementInfoPlaceholderRow(
    label: String,
    labelWidth: Dp = 88.dp,
    rowMinHeight: Dp = 18.dp,
) {
    SessionManagementInfoRowLayout(
        label = label,
        labelWidth = labelWidth,
        rowHeight = rowMinHeight,
    ) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.colorScheme.background,
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(16.dp),
            )
        }
    }
}

@Composable
internal fun SessionManagementInfoRow(
    label: String,
    value: String,
    labelWidth: Dp = 88.dp,
    rowMinHeight: Dp = 0.dp,
    valueTextStyle: TextStyle = MaterialTheme.typography.bodyMedium,
    valueMaxLines: Int = 2,
    valueColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    SessionManagementInfoRowLayout(
        label = label,
        labelWidth = labelWidth,
        rowHeight = rowMinHeight,
    ) {
        Text(
            text = value,
            style = valueTextStyle,
            color = valueColor,
            modifier = Modifier.weight(1f),
            maxLines = valueMaxLines,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SessionManagementInfoRowLayout(
    label: String,
    labelWidth: Dp,
    rowHeight: Dp,
    valueContent: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .then(
                    if (rowHeight > 0.dp) {
                        Modifier.height(rowHeight)
                    } else {
                        Modifier
                    },
                ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.width(labelWidth),
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        valueContent()
    }
}

@Composable
internal fun SessionManagementVirtualizedPanelRow(
    index: Int,
    totalCount: Int,
    modifier: Modifier = Modifier,
    widthFraction: Float = 1f,
    dividerInsetStart: Dp = 0.dp,
    dividerInsetEnd: Dp = 0.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(widthFraction),
        shape = managementVirtualizedPanelShape(index = index, totalCount = totalCount),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            content()
            if (index != totalCount - 1) {
                AppDivider(
                    modifier =
                        Modifier.padding(
                            start = dividerInsetStart,
                            end = dividerInsetEnd,
                        ),
                )
            }
        }
    }
}

private fun managementVirtualizedPanelShape(
    index: Int,
    totalCount: Int,
): RoundedCornerShape {
    val radius = AppDimens.cardCornerRadius
    val topRadius = if (index == 0) radius else 0.dp
    val bottomRadius = if (index == totalCount - 1) radius else 0.dp
    return RoundedCornerShape(
        topStart = topRadius,
        topEnd = topRadius,
        bottomStart = bottomRadius,
        bottomEnd = bottomRadius,
    )
}

@Composable
internal fun SessionManagementCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    MiuixCard(
        modifier = modifier,
        cornerRadius = AppDimens.cardCornerRadius,
        content = content,
    )
}

@Composable
internal fun SessionManagementNoteCard(
    title: String,
    text: String,
    modifier: Modifier = Modifier,
) {
    SessionManagementCard(
        modifier = modifier,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun SessionManagementAddFab(
    modifier: Modifier = Modifier,
    contentDescription: String,
    onClick: () -> Unit,
) {
    MiuixFloatingActionButton(
        onClick = onClick,
        modifier =
            modifier
                .navigationBarsPadding()
                .padding(end = ManagementFabInset, bottom = ManagementFabInset),
        containerColor = MiuixTheme.colorScheme.primary,
        shadowElevation = 3.dp,
        minWidth = 40.dp,
        minHeight = 40.dp,
    ) {
        Icon(
            imageVector = Icons.Default.Add,
            contentDescription = contentDescription,
            modifier = Modifier.size(ManagementFabIconSize),
            tint = MiuixTheme.colorScheme.onPrimary,
        )
    }
}

@Composable
internal fun SessionManagementTopRow(
    modifier: Modifier = Modifier,
    title: String,
    onOpenMenu: () -> Unit,
    onRefresh: (() -> Unit)?,
    actionIcon: ImageVector = Icons.Default.Refresh,
    actionContentDescription: String = ManagementTexts.Scaffold.REFRESH.get(),
) {
    Column(
        modifier =
            modifier
                .zIndex(1f)
                .statusBarsPadding(),
    ) {
        MiuixTopAppBar(
            title = title,
            color = MaterialTheme.colorScheme.background,
            navigationIcon = {
                IconButton(onClick = onOpenMenu) {
                    Icon(
                        imageVector = Icons.Default.Menu,
                        contentDescription = ManagementTexts.Scaffold.OPEN_MENU.get(),
                    )
                }
            },
            actions = {
                if (onRefresh != null) {
                    IconButton(onClick = onRefresh) {
                        Icon(
                            imageVector = actionIcon,
                            contentDescription = actionContentDescription,
                        )
                    }
                }
            },
        )
        AppDivider()
    }
}


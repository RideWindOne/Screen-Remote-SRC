package com.screen.remote.android.core.designsystem.miuix

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.screen.remote.android.core.common.AppColors
import com.screen.remote.android.core.common.AppDimens
import com.screen.remote.android.core.common.AppTextSizes
import com.screen.remote.android.core.common.IosDesignTokens
import com.screen.remote.android.core.designsystem.component.HelpIcon
import com.screen.remote.android.core.designsystem.component.IOSSwitch
import com.screen.remote.android.core.designsystem.component.SectionTitle
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextButtonColors
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Miuix 风格的区块卡片容器，包含统一的 Section 标题与圆角 Card
 */
@Composable
fun MiuixSectionCard(
    title: String,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = AppDimens.cardCornerRadius,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        SectionTitle(title)
        Card(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = cornerRadius,
            content = content,
        )
    }
}

/**
 * 统一的 Miuix 列表分割线
 */
@Composable
fun MiuixDivider(
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = IosDesignTokens.standardHorizontalPadding,
    thickness: Dp = 0.5.dp,
    color: Color = MiuixTheme.colorScheme.dividerLine,
) {
    HorizontalDivider(
        modifier = modifier.padding(horizontal = horizontalPadding),
        thickness = thickness,
        color = color,
    )
}

/**
 * 统一的标准设置项（固定高度 40dp，规范边距）
 */
@Composable
fun MiuixSettingsItem(
    title: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    startAction: (@Composable () -> Unit)? = null,
    endActions: (@Composable RowScope.() -> Unit)? = null,
    helpText: String? = null,
    titleColor: Color? = null,
    insideMargin: PaddingValues = PaddingValues(horizontal = IosDesignTokens.standardHorizontalPadding),
) {
    val resolvedTitleColor = titleColor ?: if (enabled) MiuixTheme.colorScheme.onSurface else MiuixTheme.colorScheme.disabledOnSurface
    BasicComponent(
        modifier = modifier.height(AppDimens.listItemHeight),
        insideMargin = insideMargin,
        onClick = onClick,
        enabled = enabled,
        startAction = startAction,
        endActions = endActions,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(IosDesignTokens.compactInlineSpacing),
        ) {
            MiuixText(
                text = title,
                fontSize = AppTextSizes.body,
                fontWeight = FontWeight.Normal,
                color = resolvedTitleColor,
            )
            if (helpText != null) {
                HelpIcon(helpText = helpText)
            }
        }
        if (summary != null) {
            MiuixText(
                text = summary,
                fontSize = AppTextSizes.caption,
                fontWeight = FontWeight.Normal,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

/**
 * 统一的 Miuix 开关设置项
 */
@Composable
fun MiuixSettingsSwitch(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
    helpText: String? = null,
    startAction: (@Composable () -> Unit)? = null,
    endActions: (@Composable RowScope.() -> Unit)? = null,
) {
    val currentOnCheckedChange = rememberUpdatedState(onCheckedChange)
    BasicComponent(
        modifier = modifier.height(AppDimens.listItemHeight),
        insideMargin = PaddingValues(horizontal = IosDesignTokens.standardHorizontalPadding),
        startAction = startAction,
        endActions = {
            endActions?.invoke(this)
            IOSSwitch(
                checked = checked,
                enabled = enabled,
                onCheckedChange = { currentOnCheckedChange.value(it) },
            )
        },
        onClick = {
            if (enabled) {
                currentOnCheckedChange.value(!checked)
            }
        },
        role = Role.Switch,
        enabled = enabled,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(IosDesignTokens.compactInlineSpacing),
        ) {
            MiuixText(
                text = title,
                fontSize = AppTextSizes.body,
                fontWeight = FontWeight.Normal,
                color = if (enabled) MiuixTheme.colorScheme.onSurface else MiuixTheme.colorScheme.disabledOnSurface,
            )
            if (helpText != null) {
                HelpIcon(helpText = helpText)
            }
        }
        if (summary != null) {
            MiuixText(
                text = summary,
                fontSize = AppTextSizes.caption,
                fontWeight = FontWeight.Normal,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

/**
 * 危险操作项（红色标题与图标）
 */
@Composable
fun MiuixDangerItem(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    startAction: (@Composable () -> Unit)? = null,
    endActions: (@Composable RowScope.() -> Unit)? = null,
    enabled: Boolean = true,
) {
    MiuixSettingsItem(
        title = title,
        summary = summary,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        startAction = startAction,
        endActions = endActions,
        titleColor = AppColors.warning,
    )
}

/**
 * 统一弹窗/操作栏文本按钮预设
 */
object MiuixActionButtons {
    @Composable
    fun primaryColors(): TextButtonColors =
        ButtonDefaults.textButtonColors(
            color = Color.Transparent,
            disabledColor = Color.Transparent,
            textColor = MiuixTheme.colorScheme.primary,
        )

    @Composable
    fun secondaryColors(): TextButtonColors =
        ButtonDefaults.textButtonColors(
            color = Color.Transparent,
            disabledColor = Color.Transparent,
            textColor = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )

    @Composable
    fun dangerColors(): TextButtonColors =
        ButtonDefaults.textButtonColors(
            color = Color.Transparent,
            disabledColor = Color.Transparent,
            textColor = AppColors.warning,
        )

    @Composable
    fun dangerSolidColors(): TextButtonColors =
        ButtonDefaults.textButtonColors(
            color = AppColors.warning,
            disabledColor = AppColors.warning.copy(alpha = 0.38f),
            textColor = Color.White,
        )
}

/**
 * 统一的 Dialog 操作按钮封装
 */
@Composable
fun MiuixPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    minHeight: Dp = 36.dp,
) {
    TextButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        minHeight = minHeight,
        colors = MiuixActionButtons.primaryColors(),
        textStyle = LocalTextStyle.current.copy(
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold
        )
    )
}

@Composable
fun MiuixSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    minHeight: Dp = 36.dp,
) {
    TextButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        minHeight = minHeight,
        colors = MiuixActionButtons.secondaryColors(),
        textStyle = LocalTextStyle.current.copy(
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium
        )
    )
}

@Composable
fun MiuixDangerButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    minHeight: Dp = 36.dp,
) {
    TextButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        minHeight = minHeight,
        colors = MiuixActionButtons.dangerColors(),
        textStyle = LocalTextStyle.current.copy(
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold
        )
    )
}

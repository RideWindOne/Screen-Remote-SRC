package com.screen.remote.android.core.designsystem.component

import android.annotation.SuppressLint
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.screen.remote.android.core.common.constants.AppDimens
import com.screen.remote.android.core.common.constants.AppTextSizes
import com.screen.remote.android.core.common.constants.IosDesignTokens

private val IOSAlertDialogCornerRadius = 22.dp
private val IOSAlertDialogContentPadding = 18.dp
private val IOSAlertDialogActionPadding = 12.dp

@Composable
fun DialogHeader(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    showBackButton: Boolean = true,
    leftButtonText: String? = null,
    rightButtonText: String? = null,
    onRightButtonClick: (() -> Unit)? = null,
    rightButtonEnabled: Boolean = true,
    trailingContent: @Composable (() -> Unit)? = null,
    centerTitleInWindow: Boolean = false,
) {
    Column(modifier = modifier) {
        val headerModifier =
            Modifier
                .fillMaxWidth()
                .height(IosDesignTokens.dialogHeaderHeight)
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = IosDesignTokens.dialogHeaderHorizontalPadding)

        if (centerTitleInWindow) {
            Box(modifier = headerModifier) {
                    Text(
                        title,
                        style = LocalTextStyle.current.copy(
                            fontSize = AppTextSizes.title,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.align(Alignment.Center),
                    )

                if (leftButtonText != null) {
                    MiuixTextButton(
                        text = leftButtonText,
                        onClick = onDismiss,
                        modifier = Modifier.align(Alignment.CenterStart),
                        textStyle = LocalTextStyle.current.copy(
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        colors =
                            MiuixButtonDefaults.textButtonColors(
                                color = Color.Transparent,
                                disabledColor = Color.Transparent,
                                textColor = MaterialTheme.colorScheme.primary,
                            ),
                    )
                } else if (showBackButton) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.align(Alignment.CenterStart),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                if (trailingContent != null) {
                    Box(modifier = Modifier.align(Alignment.CenterEnd)) {
                        trailingContent()
                    }
                } else if (rightButtonText != null && onRightButtonClick != null) {
                    MiuixTextButton(
                        text = rightButtonText,
                        onClick = onRightButtonClick,
                        enabled = rightButtonEnabled,
                        modifier = Modifier.align(Alignment.CenterEnd),
                        textStyle = LocalTextStyle.current.copy(
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        colors =
                            MiuixButtonDefaults.textButtonColors(
                                color = Color.Transparent,
                                disabledColor = Color.Transparent,
                                textColor =
                                    if (rightButtonEnabled) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.primary.copy(alpha = IosDesignTokens.disabledActionAlpha)
                                    },
                            ),
                    )
                }
            }
        } else {
            Row(
                modifier = headerModifier,
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (leftButtonText != null) {
                    MiuixTextButton(
                        text = leftButtonText,
                        onClick = onDismiss,
                        textStyle = LocalTextStyle.current.copy(
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        colors =
                            MiuixButtonDefaults.textButtonColors(
                                color = Color.Transparent,
                                disabledColor = Color.Transparent,
                                textColor = MaterialTheme.colorScheme.primary,
                            ),
                    )
                } else if (showBackButton) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(IosDesignTokens.dialogActionSlotWidth))
                }

                Text(
                    title,
                    style = LocalTextStyle.current.copy(
                        fontSize = AppTextSizes.title,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                if (trailingContent != null) {
                    trailingContent()
                } else if (rightButtonText != null && onRightButtonClick != null) {
                    MiuixTextButton(
                        text = rightButtonText,
                        onClick = onRightButtonClick,
                        enabled = rightButtonEnabled,
                        textStyle = LocalTextStyle.current.copy(
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        colors =
                            MiuixButtonDefaults.textButtonColors(
                                color = Color.Transparent,
                                disabledColor = Color.Transparent,
                                textColor =
                                    if (rightButtonEnabled) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.primary.copy(alpha = IosDesignTokens.disabledActionAlpha)
                                    },
                            ),
                    )
                } else {
                    Spacer(modifier = Modifier.width(IosDesignTokens.dialogActionSlotWidth))
                }
            }
        }

        AppDivider()
    }
}

@SuppressLint("ConfigurationScreenWidthHeight")
@Composable
fun DialogContainer(
    modifier: Modifier = Modifier,
    widthRatio: Float = AppDimens.WINDOW_WIDTH_RATIO,
    maxHeightRatio: Float = AppDimens.WINDOW_MAX_HEIGHT_RATIO,
    cornerRadius: Dp = AppDimens.windowCornerRadius,
    backgroundColor: Color = MaterialTheme.colorScheme.background,
    content: @Composable ColumnScope.() -> Unit,
) {
    val configuration = LocalConfiguration.current
    val maxHeight = (configuration.screenHeightDp * maxHeightRatio).dp

    Surface(
        modifier =
            modifier
                .fillMaxWidth(widthRatio)
                .wrapContentHeight()
                .wrapContentWidth()
                .heightIn(max = maxHeight),
        shape = RoundedCornerShape(cornerRadius),
        color = backgroundColor,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            content = content,
        )
    }
}

@SuppressLint("ConfigurationScreenWidthHeight")
@Composable
fun DialogPage(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    widthRatio: Float = AppDimens.WINDOW_WIDTH_RATIO,
    maxHeightRatio: Float = AppDimens.WINDOW_MAX_HEIGHT_RATIO,
    showBackButton: Boolean = true,
    leftButtonText: String? = null,
    rightButtonText: String? = null,
    onRightButtonClick: (() -> Unit)? = null,
    rightButtonEnabled: Boolean = true,
    trailingContent: @Composable (() -> Unit)? = null,
    enableScroll: Boolean = false,
    scrollContentTopPadding: Dp = IosDesignTokens.dialogHeaderSpacerHeight,
    scrollContentBottomPadding: Dp = IosDesignTokens.dialogBottomSpacerHeight,
    horizontalPadding: Dp = AppDimens.paddingStandard,
    verticalSpacing: Dp? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties =
            DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnBackPress = true,
                dismissOnClickOutside = true,
            ),
    ) {
        DialogContainer(
            modifier = modifier,
            widthRatio = widthRatio,
            maxHeightRatio = maxHeightRatio,
        ) {
            DialogHeader(
                title = title,
                onDismiss = onDismiss,
                showBackButton = showBackButton,
                leftButtonText = leftButtonText,
                rightButtonText = rightButtonText,
                onRightButtonClick = onRightButtonClick,
                rightButtonEnabled = rightButtonEnabled,
                trailingContent = trailingContent,
            )

            if (!enableScroll) {
                DialogHeaderSpacer()
            }

            val contentModifier =
                Modifier
                    .fillMaxWidth()
                    .wrapContentHeight()
                    .padding(horizontal = horizontalPadding)
                    .then(
                        if (enableScroll) {
                            Modifier
                                .verticalScroll(rememberScrollState())
                                .padding(top = scrollContentTopPadding)
                        } else {
                            Modifier
                        },
                    )

            Column(
                modifier = contentModifier,
                verticalArrangement =
                    if (verticalSpacing != null) {
                        Arrangement.spacedBy(verticalSpacing)
                    } else {
                        Arrangement.Top
                    },
            ) {
                content()
                if (enableScroll) {
                    DialogBottomSpacer(height = scrollContentBottomPadding)
                }
            }

            if (!enableScroll) {
                DialogBottomSpacer()
            }
        }
    }
}

@Composable
fun IOSAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    containerColor: Color = iosAlertDialogContainerColor(),
    widthRatio: Float = 0.84f,
    maxHeightRatio: Float = 0.78f,
    showActionBar: Boolean = true,
    dismissOnBackPress: Boolean = true,
    dismissOnClickOutside: Boolean = true,
) {
    val effectiveContainerColor =
        when (containerColor) {
            MaterialTheme.colorScheme.surface,
            MaterialTheme.colorScheme.surfaceContainerHigh,
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.background,
            Color.Unspecified,
            Color.Transparent,
                -> iosAlertDialogContainerColor()

            else -> containerColor
        }
    val titleColor = iosAlertDialogTitleColor()
    val textColor = iosAlertDialogTextColor()

    Dialog(
        onDismissRequest = onDismissRequest,
        properties =
            DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnBackPress = dismissOnBackPress,
                dismissOnClickOutside = dismissOnClickOutside,
            ),
    ) {
        DialogContainer(
            modifier = modifier,
            widthRatio = widthRatio,
            maxHeightRatio = maxHeightRatio,
            cornerRadius = IOSAlertDialogCornerRadius,
            backgroundColor = effectiveContainerColor,
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = IOSAlertDialogContentPadding, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (icon != null) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        icon()
                    }
                }

                if (title != null) {
                    CompositionLocalProvider(
                        LocalContentColor provides titleColor,
                        LocalTextStyle provides
                            MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    ) {
                        title()
                    }
                }

                if (text != null) {
                    CompositionLocalProvider(
                        LocalContentColor provides textColor,
                        LocalTextStyle provides MaterialTheme.typography.bodyMedium,
                    ) {
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 420.dp)
                                    .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            text()
                        }
                    }
                }
            }

            if (showActionBar) {
                AppDivider()
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = IOSAlertDialogActionPadding,
                                vertical = 10.dp,
                            ),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    dismissButton?.invoke()
                    confirmButton()
                }
            }
        }
    }
}

@Composable
private fun iosAlertDialogContainerColor(): Color =
    MaterialTheme.colorScheme.surfaceContainerHigh

@Composable
private fun iosAlertDialogTitleColor(): Color =
    MaterialTheme.colorScheme.onSurface

@Composable
private fun iosAlertDialogTextColor(): Color =
    MaterialTheme.colorScheme.onSurfaceVariant

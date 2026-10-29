package com.screen.remote.android.feature.settings.ui

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.screen.remote.android.core.common.AppDimens
import com.screen.remote.android.core.common.constants.AppTextSizes
import com.screen.remote.android.core.common.constants.IosDesignTokens
import com.screen.remote.android.core.data.repository.LOCAL_DEVICE_ID
import com.screen.remote.android.core.designsystem.component.DialogPage
import com.screen.remote.android.core.designsystem.component.HelpIcon
import com.screen.remote.android.core.designsystem.component.IOSSwitch
import com.screen.remote.android.core.designsystem.component.SectionTitle
import com.screen.remote.android.core.designsystem.theme.ScreenRemoteMiuixTheme
import com.screen.remote.android.core.i18n.SettingsTexts
import com.screen.remote.android.feature.session.viewmodel.MainViewModel
import com.screen.remote.android.infrastructure.accessibility.AdbAuthAccessibilityService
import com.screen.remote.android.infrastructure.adb.local.LocalAdbManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.theme.MiuixTheme


@Composable
internal fun LocalAdbActionSwitch(
    title: String,
    checked: Boolean,
    helpText: String? = null,
    subtitle: String? = null,
    subtitleColor: Color? = null,
    onSubtitleClick: (() -> Unit)? = null,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    val currentOnCheckedChange = rememberUpdatedState(onCheckedChange)
    BasicComponent(
        modifier = if (subtitle != null) Modifier.heightIn(min = AppDimens.listItemHeight) else Modifier.height(AppDimens.listItemHeight),
        insideMargin = PaddingValues(
            horizontal = IosDesignTokens.standardHorizontalPadding,
            vertical = if (subtitle != null) 3.dp else 0.dp,
        ),
        enabled = enabled,
        onClick = {
            if (enabled) {
                currentOnCheckedChange.value(!checked)
            }
        },
        role = Role.Switch,
        endActions = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (actionText != null && onActionClick != null) {
                    Text(
                        text = actionText,
                        fontSize = AppTextSizes.caption,
                        fontWeight = FontWeight.Medium,
                        color = MiuixTheme.colorScheme.primary,
                        modifier = Modifier
                            .clickable(onClick = onActionClick)
                            .padding(vertical = 4.dp, horizontal = 2.dp),
                    )
                }
                IOSSwitch(
                    checked = checked,
                    enabled = enabled,
                    onCheckedChange = { currentOnCheckedChange.value(it) },
                )
            }
        },
    ) {
        Column(
            verticalArrangement = Arrangement.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(IosDesignTokens.compactInlineSpacing),
            ) {
                Text(
                    text = title,
                    fontSize = AppTextSizes.body,
                    fontWeight = FontWeight.Normal,
                    color = if (enabled) MiuixTheme.colorScheme.onBackground else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                if (helpText != null) {
                    HelpIcon(helpText = helpText)
                }
            }
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    fontSize = AppTextSizes.caption,
                    color = subtitleColor ?: MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.then(
                        if (onSubtitleClick != null) {
                            Modifier.clickable(onClick = onSubtitleClick)
                        } else {
                            Modifier
                        }
                    ),
                )
            }
        }
    }
}

@Composable
internal fun LocalAdbActionRow(
    title: String,
    helpText: String? = null,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null,
    statusText: String? = null,
    statusColor: Color? = null,
    startIcon: ImageVector? = null,
    onClick: (() -> Unit)? = onActionClick,
) {
    BasicComponent(
        modifier = Modifier.height(AppDimens.listItemHeight),
        insideMargin = PaddingValues(horizontal = IosDesignTokens.standardHorizontalPadding),
        onClick = onClick,
        startAction = if (startIcon != null) {
            {
                Icon(
                    imageVector = startIcon,
                    contentDescription = null,
                    tint = statusColor ?: Color(0xFFFF9800),
                    modifier = Modifier
                        .padding(end = 12.dp)
                        .size(18.dp),
                )
            }
        } else null,
        endActions = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (actionText != null && onActionClick != null) {
                    Text(
                        text = actionText,
                        fontSize = AppTextSizes.caption,
                        fontWeight = FontWeight.Medium,
                        color = MiuixTheme.colorScheme.primary,
                        modifier = Modifier
                            .clickable(onClick = onActionClick)
                            .padding(vertical = 4.dp, horizontal = 2.dp),
                    )
                }
                if (statusText != null) {
                    Text(
                        text = statusText,
                        fontSize = AppTextSizes.caption,
                        color = statusColor ?: MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(IosDesignTokens.compactInlineSpacing),
        ) {
            Text(
                text = title,
                fontSize = if (statusText == null && statusColor != null) AppTextSizes.caption else AppTextSizes.body,
                fontWeight = FontWeight.Normal,
                color = if (statusText == null && statusColor != null) statusColor else MiuixTheme.colorScheme.onBackground,
            )
            if (helpText != null) {
                HelpIcon(helpText = helpText)
            }
        }
    }
}

@Composable
internal fun LocalAdbCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionTitle(title)
        Card(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = AppDimens.cardCornerRadius,
            content = content,
        )
    }
}

@Composable
internal fun LocalAdbDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = IosDesignTokens.standardHorizontalPadding),
        thickness = 0.5.dp,
        color = MiuixTheme.colorScheme.dividerLine,
    )
}

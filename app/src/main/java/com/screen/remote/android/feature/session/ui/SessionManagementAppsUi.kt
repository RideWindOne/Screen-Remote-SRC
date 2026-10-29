package com.screen.remote.android.feature.session.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.screen.remote.android.core.designsystem.component.AppDivider
import com.screen.remote.android.core.i18n.ManagementTexts

private val AppsRowSpacing = 10.dp
private val AppsRowVerticalPadding = 4.dp
private val AppsRowMetaSpacing = 2.dp
private val AppsAvatarSize = 40.dp
private val AppsAvatarFallbackIconSize = 20.dp
private val AppsOptionsMenuOffset = DpOffset(x = (-6).dp, y = (-56).dp)
private val AppsOptionsMenuRowHeight = 40.dp
private val AppsOptionsMenuIconSize = 20.dp
private val AppsActionRowHorizontalPadding = 8.dp
private val AppsActionRowVerticalPadding = 12.dp
private val AppsSystemAvatarAccent
    @Composable
    get() = MaterialTheme.colorScheme.primary
private val AppsUserAvatarAccent
    @Composable
    get() = MaterialTheme.colorScheme.primary

@Composable
internal fun SessionManagementAppPlaceholderRow() {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = AppsRowVerticalPadding),
        horizontalArrangement = Arrangement.spacedBy(AppsRowSpacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier
                    .size(AppsAvatarSize)
                    .background(
                        color = MaterialTheme.colorScheme.background,
                        shape = RoundedCornerShape(999.dp),
                    ),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth(0.56f)
                        .height(18.dp)
                        .background(
                            color = MaterialTheme.colorScheme.background,
                            shape = RoundedCornerShape(999.dp),
                        ),
            )
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth(0.4f)
                        .height(14.dp)
                        .background(
                            color = MaterialTheme.colorScheme.background,
                            shape = RoundedCornerShape(999.dp),
                        ),
            )
        }
        Box(
            modifier =
                Modifier
                    .width(46.dp)
                    .height(18.dp)
                    .background(
                        color = MaterialTheme.colorScheme.background,
                        shape = RoundedCornerShape(999.dp),
                    ),
        )
    }
}

@Composable
internal fun SessionManagementAppRow(
    entry: AppInventoryEntry,
    packageNameOnlyMode: Boolean,
    presentationVersion: Int,
    isRunning: Boolean = false,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
) {
    val appTitle =
        remember(entry.packageName, entry.appTitle, packageNameOnlyMode, presentationVersion) {
            resolveAppListTitle(entry, packageNameOnlyMode)
        }
    val iconBitmap =
        remember(entry.packageName, presentationVersion) {
            SessionManagementAppCache.cachedIcon(entry.packageName)
        }

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .padding(vertical = AppsRowVerticalPadding),
        horizontalArrangement = Arrangement.spacedBy(AppsRowSpacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SessionManagementAppAvatar(
            packageName = entry.packageName,
            appTitle = appTitle,
            isSystemApp = entry.isSystemApp,
            iconBitmap = iconBitmap,
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(AppsRowMetaSpacing),
        ) {
            Text(
                text = appTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = entry.packageName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(AppsBadgeSpacing),
        ) {
            if (selectionMode) {
                SessionManagementUtilityBadge(
                    text = if (selected) "✓" else "○",
                    accent = MaterialTheme.colorScheme.primary,
                    available = selected,
                )
            }
            if (isRunning) {
                SessionManagementUtilityBadge(
                    text = ManagementTexts.Apps.RUNNING.get(),
                    accent = MaterialTheme.colorScheme.primary,
                )
            }
            if (!entry.isEnabled) {
                SessionManagementUtilityBadge(
                    text = ManagementTexts.Apps.DISABLED.get(),
                    accent = AppsDisabledBadgeAccent,
                )
            }
            if (entry.isSystemApp) {
                SessionManagementUtilityBadge(
                    text = ManagementTexts.Apps.SYSTEM.get(),
                    accent = AppsSystemBadgeAccent,
                )
            }
        }
    }
}

@Composable
internal fun SessionManagementAppAvatar(
    packageName: String,
    appTitle: String,
    isSystemApp: Boolean,
    iconBitmap: Bitmap?,
) {
    val accent = if (isSystemApp) AppsSystemAvatarAccent else AppsUserAvatarAccent
    val initial = appTitle.firstOrNull()?.uppercaseChar()

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = accent.copy(alpha = 0.16f),
    ) {
        Box(
            modifier = Modifier.size(AppsAvatarSize),
            contentAlignment = Alignment.Center,
        ) {
            when {
                iconBitmap != null -> {
                    Image(
                        bitmap = iconBitmap.asImageBitmap(),
                        contentDescription = packageName,
                        modifier = Modifier.size(AppsAvatarSize),
                        contentScale = ContentScale.Fit,
                    )
                }

                initial != null && initial.code > 32 -> {
                    Text(
                        text = initial.toString(),
                        color = accent,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                }

                else -> {
                    Icon(
                        imageVector = Icons.Default.Android,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(AppsAvatarFallbackIconSize),
                    )
                }
            }
        }
    }
}

@Composable

internal fun SessionManagementAppOptionsMenu(
    expanded: Boolean,
    selectedFilters: Set<AppListFilter>,
    selectedSort: AppListSort,
    sortAscending: Boolean,
    packageNameOnlyMode: Boolean,
    onDismiss: () -> Unit,
    onRefreshList: () -> Unit,
    onSortSelected: (AppListSort) -> Unit,
    onPackageNameOnlyModeChanged: (Boolean) -> Unit,
    onToggleFilter: (AppListFilter) -> Unit,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        offset = AppsOptionsMenuOffset,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        DropdownMenuItem(
            modifier = Modifier.height(AppsOptionsMenuRowHeight),
            text = { Text(ManagementTexts.Apps.REFRESH_APPS.get()) },
            onClick = onRefreshList,
        )
        AppDivider()
        AppListSort.entries.forEach { option ->
            DropdownMenuItem(
                modifier = Modifier.height(AppsOptionsMenuRowHeight),
                text = { Text(option.label) },
                trailingIcon = {
                    if (selectedSort == option) {
                        Icon(
                            imageVector =
                                if (sortAscending) {
                                    Icons.Default.ArrowUpward
                                } else {
                                    Icons.Default.ArrowDownward
                                },
                            contentDescription = null,
                            modifier = Modifier.size(AppsOptionsMenuIconSize),
                        )
                    }
                },
                onClick = { onSortSelected(option) },
            )
        }
        AppDivider()
        DropdownMenuItem(
            modifier = Modifier.height(AppsOptionsMenuRowHeight),
            text = { Text(ManagementTexts.Apps.PACKAGE_NAMES_ONLY.get()) },
            trailingIcon = {
                if (packageNameOnlyMode) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        modifier = Modifier.size(AppsOptionsMenuIconSize),
                    )
                }
            },
            onClick = { onPackageNameOnlyModeChanged(!packageNameOnlyMode) },
        )
        AppDivider()
        AppListFilter.entries.forEach { option ->
            DropdownMenuItem(
                modifier = Modifier.height(AppsOptionsMenuRowHeight),
                text = { Text(option.label) },
                trailingIcon = {
                    if (option in selectedFilters) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            modifier = Modifier.size(AppsOptionsMenuIconSize),
                        )
                    }
                },
                onClick = { onToggleFilter(option) },
            )
        }
    }
}

@Composable

internal fun SessionManagementActionRow(
    icon: ImageVector,
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(enabled = enabled, onClick = onClick)
                .padding(
                    horizontal = AppsActionRowHorizontalPadding,
                    vertical = AppsActionRowVerticalPadding,
                ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint =
                if (enabled) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                },
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color =
                if (enabled) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                },
        )
    }
}

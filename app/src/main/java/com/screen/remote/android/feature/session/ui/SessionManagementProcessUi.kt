package com.screen.remote.android.feature.session.ui

import android.graphics.Bitmap
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.screen.remote.android.core.designsystem.component.AppDivider
import com.screen.remote.android.core.i18n.ManagementTexts

internal val ProcessChildListPaddingTop = 2.dp
internal val ProcessChildRowHorizontalPadding = 12.dp
internal val ProcessChildRowVerticalPadding = 1.dp
internal const val ProcessChildAvatarScale = 0.88f
internal val ProcessChildDividerInsetStart = 66.dp
internal val ProcessChildDividerInsetEnd = 12.dp
internal val ProcessCardHorizontalPadding = 12.dp
internal val ProcessRowHorizontalPadding = 10.dp
internal val ProcessRowVerticalPadding = 8.dp
internal val ProcessMemoryLabelWidth = 62.dp
internal val ProcessActionSlotWidth = 76.dp

@Composable
internal fun SessionManagementProcessMemoryCard(
    memoryTotal: String,
    usedMemory: String,
    availableMemory: String,
    appProcessCount: String,
    progress: Float,
) {
    SessionManagementCard(
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(ProcessCardHorizontalPadding),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = ManagementTexts.Processes.MEMORY.get(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = memoryTotal.ifBlank { "--" },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(999.dp)),
                drawStopIndicator = {},
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SessionManagementProcessStatTile(
                    label = ManagementTexts.Processes.USED.get(),
                    value = usedMemory,
                    modifier = Modifier.weight(1f),
                )
                SessionManagementProcessStatTile(
                    label = ManagementTexts.Processes.FREE.get(),
                    value = availableMemory,
                    modifier = Modifier.weight(1f),
                )
                SessionManagementProcessStatTile(
                    label = ManagementTexts.Processes.APP_PROCS.get(),
                    value = appProcessCount,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
internal fun SessionManagementProcessPlaceholderRow() {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = ProcessRowHorizontalPadding, vertical = ProcessRowVerticalPadding),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.background),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth(0.58f)
                        .height(18.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.background),
            )
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth(0.42f)
                        .height(14.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.background),
            )
        }
        Box(
            modifier =
                Modifier
                    .width(ProcessMemoryLabelWidth)
                    .height(14.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.background),
        )
        Box(
            modifier =
                Modifier
                    .size(width = ProcessActionSlotWidth, height = 36.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.background),
        )
    }
}

@Composable
internal fun SessionManagementProcessListHeader(
    entries: List<ProcessEntry>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onSearch: (String) -> Unit,
) {
    SessionManagementCard(
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(ProcessCardHorizontalPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = ManagementTexts.Processes.RUNNING_APPS.get(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                SessionManagementUtilityBadge(
                    text = ManagementTexts.General.ITEM_COUNT.format(entries.size),
                    accent = MaterialTheme.colorScheme.primary,
                    available = true,
                )
            }

            SessionManagementSearchField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(SessionManagementControlHeight),
                onSearch = { onSearch(searchQuery) },
                placeholder = ManagementTexts.Processes.SEARCH_APPS_PACKAGES.get(),
                contentDescription = ManagementTexts.Processes.SEARCH.get(),
            )
        }
    }
}

@Composable
internal fun SessionManagementProcessStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    SessionManagementCard(
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun SessionManagementProcessRow(
    entry: ProcessEntry,
    rank: Int,
    expanded: Boolean,
    presentationVersion: Int,
    onToggleExpanded: () -> Unit,
    onStop: () -> Unit,
) {
    val hasChildren = entry.children.isNotEmpty()
    val isSystemApp = entry.packageName.startsWith("com.android") || entry.packageName.startsWith("android")
    val displayTitle =
        remember(entry.packageName, entry.appTitle, presentationVersion) {
            SessionManagementAppCache.appTitle(entry.packageName, entry.appTitle)
        }
    val iconBitmap =
        remember(entry.packageName, presentationVersion) {
            SessionManagementAppCache.cachedIcon(entry.packageName)
        }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(0.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = ProcessRowHorizontalPadding, vertical = ProcessRowVerticalPadding),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SessionManagementAppAvatar(
                    packageName = entry.packageName,
                    appTitle = displayTitle.ifBlank { rank.toString() },
                    isSystemApp = isSystemApp,
                    iconBitmap = iconBitmap,
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = displayTitle,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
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

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = entry.memory,
                        modifier = Modifier.size(width = ProcessMemoryLabelWidth, height = 20.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        textAlign = TextAlign.End,
                    )

                    Row(
                        modifier = Modifier.size(width = ProcessActionSlotWidth, height = 36.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (hasChildren) {
                            IconButton(
                                onClick = onToggleExpanded,
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(
                                    imageVector =
                                        if (expanded) {
                                            Icons.Default.KeyboardArrowUp
                                        } else {
                                            Icons.Default.KeyboardArrowDown
                                        },
                                    contentDescription =
                                        if (expanded) {
                                            ManagementTexts.Processes.COLLAPSE_CHILD_PROCESSES.get()
                                        } else {
                                            ManagementTexts.Processes.EXPAND_CHILD_PROCESSES.get()
                                        },
                                )
                            }
                        }

                        IconButton(
                            onClick = onStop,
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = ManagementTexts.Processes.STOP_PROCESS.get(),
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }

            if (expanded && hasChildren) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.background)
                            .padding(top = ProcessChildListPaddingTop, bottom = 2.dp),
                ) {
                    entry.children.forEachIndexed { index, child ->
                        SessionManagementProcessChildRow(
                            entry = entry,
                            appTitle = displayTitle,
                            child = child,
                            iconBitmap = iconBitmap,
                        )
                        if (index != entry.children.lastIndex) {
                            AppDivider(
                                modifier =
                                    Modifier.padding(
                                        start = ProcessChildDividerInsetStart,
                                        end = ProcessChildDividerInsetEnd,
                                    ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SessionManagementProcessChildRow(
    entry: ProcessEntry,
    appTitle: String,
    child: ProcessChildEntry,
    iconBitmap: Bitmap?,
) {
    val isSystemApp = entry.packageName.startsWith("com.android") || entry.packageName.startsWith("android")

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = ProcessChildRowHorizontalPadding,
                    vertical = ProcessChildRowVerticalPadding,
                ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(42.dp), contentAlignment = Alignment.Center) {
            Box(modifier = Modifier.scale(ProcessChildAvatarScale)) {
                SessionManagementAppAvatar(
                    packageName = entry.packageName,
                    appTitle = appTitle,
                    isSystemApp = isSystemApp,
                    iconBitmap = iconBitmap,
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = appTitle,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = child.name,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Text(
            text = child.memory,
            modifier = Modifier.padding(start = 8.dp),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            textAlign = TextAlign.End,
        )
    }
}

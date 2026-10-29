package com.screen.remote.android.feature.session.ui

import android.graphics.Bitmap
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.screen.remote.android.core.i18n.ManagementTexts

internal val AppsBadgeSpacing = 6.dp
internal val AppsSystemBadgeAccent
    @Composable
    get() = MaterialTheme.colorScheme.primary
internal val AppsDisabledBadgeAccent
    @Composable
    get() = MaterialTheme.colorScheme.error

@Composable
internal fun SessionManagementAppActionDialog(
    entry: AppInventoryEntry,
    isRunning: Boolean,
    onDismiss: () -> Unit,
    onDetails: () -> Unit,
    onLaunch: () -> Unit,
    onToggleEnabled: () -> Unit,
    onUninstall: () -> Unit,
    onClearData: () -> Unit,
    onForceStop: () -> Unit,
    onDownloadApk: () -> Unit,
) {
    val actionLabel = if (entry.isEnabled) ManagementTexts.Apps.DISABLE.get() else ManagementTexts.Apps.ENABLE.get()
    val iconBitmap = SessionManagementAppCache.cachedIcon(entry.packageName)
    val appTitle = SessionManagementAppCache.appTitle(entry.packageName, entry.appTitle)

    SessionManagementCenteredDialog(
        title = appTitle,
        onDismiss = onDismiss,
        widthRatio = SessionManagementContentWidthFraction,
        leftButtonText = ManagementTexts.Apps.CANCEL.get(),
    ) {
        SessionManagementAppDialogHeader(
            appTitle = appTitle,
            packageName = entry.packageName,
            isSystemApp = entry.isSystemApp,
            isEnabled = entry.isEnabled,
            isRunning = isRunning,
            iconBitmap = iconBitmap,
        )
        SessionManagementDialogCard {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                SessionManagementActionRow(
                    icon = Icons.Default.Info,
                    label = ManagementTexts.Apps.APP_DETAILS.get(),
                    onClick = onDetails
                )
                SessionManagementActionRow(
                    icon = Icons.Default.PlayArrow,
                    label = ManagementTexts.Apps.LAUNCH_DEVICE.get(),
                    onClick = onLaunch
                )
                SessionManagementActionRow(
                    icon = Icons.Default.VerifiedUser,
                    label = actionLabel,
                    onClick = onToggleEnabled
                )
                SessionManagementActionRow(
                    icon = Icons.Default.DeleteOutline,
                    label = ManagementTexts.Apps.UNINSTALL.get(),
                    onClick = onUninstall
                )
                SessionManagementActionRow(
                    icon = Icons.Default.Build,
                    label = ManagementTexts.Apps.CLEAR_DATA.get(),
                    onClick = onClearData
                )
                SessionManagementActionRow(
                    icon = Icons.Default.PowerSettingsNew,
                    label = ManagementTexts.Apps.FORCE_STOP.get(),
                    enabled = isRunning,
                    onClick = onForceStop
                )
                SessionManagementActionRow(
                    icon = Icons.Default.Download,
                    label = ManagementTexts.Apps.EXPORT_APK.get(),
                    onClick = onDownloadApk
                )
            }
        }
    }
}

@Composable

internal fun SessionManagementAppUninstallDialog(
    packageName: String,
    onDismiss: () -> Unit,
    onConfirm: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val detail by produceState(
        initialValue = SessionManagementAppCache.cachedAppDetail(packageName) ?: AppDetailSnapshot.loading(packageName),
        key1 = packageName,
    ) {
        val appEntry =
            SessionManagementAppCache.snapshot()?.apps?.firstOrNull { it.packageName == packageName }
                ?: AppInventoryEntry(
                    packageName = packageName,
                    appTitle = SessionManagementAppCache.appTitle(packageName, guessAppTitle(packageName)),
                    isSystemApp = false,
                    apkPath = "",
                    isEnabled = true,
                )
        value = loadAppDetailSnapshot(context, appEntry)
    }
    var keepData by remember(packageName) { mutableStateOf(false) }

    SessionManagementCenteredDialog(
        title =
            if (detail.isSystemApp) {
                ManagementTexts.Apps.SYSTEM_APP_UNINSTALL_CAREFULLY.get()
            } else {
                ManagementTexts.Apps.CONFIRM_UNINSTALL_PACKAGE.format(packageName)
            },
        onDismiss = onDismiss,
        leftButtonText = ManagementTexts.Apps.CANCEL.get(),
        rightButtonText = ManagementTexts.Apps.UNINSTALL.get(),
        onRightButtonClick = { onConfirm(keepData) },
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable { keepData = !keepData }
                    .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SessionManagementUtilityBadge(
                text = if (keepData) ManagementTexts.Apps.KEEP_DATA.get() else ManagementTexts.Apps.REMOVE_DATA.get(),
                accent = MaterialTheme.colorScheme.primary,
                available = keepData,
            )
            Text(ManagementTexts.Apps.TRY_KEEP_APP_DATA.get())
        }
    }
}

@Composable

internal fun SessionManagementAppDialogHeader(
    appTitle: String,
    packageName: String,
    isSystemApp: Boolean,
    isEnabled: Boolean,
    isRunning: Boolean = false,
    iconBitmap: Bitmap?,
    packageNameMaxLines: Int = 2,
    showPackageName: Boolean = true,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SessionManagementAppAvatar(
            packageName = packageName,
            appTitle = appTitle,
            isSystemApp = isSystemApp,
            iconBitmap = iconBitmap,
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = appTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (showPackageName) {
                Text(
                    text = packageName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = packageNameMaxLines,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(AppsBadgeSpacing),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isRunning) {
                    SessionManagementUtilityBadge(
                        text = ManagementTexts.Apps.RUNNING.get(),
                        accent = MaterialTheme.colorScheme.primary,
                    )
                }
                if (!isEnabled) {
                    SessionManagementUtilityBadge(
                        text = ManagementTexts.Apps.DISABLED.get(),
                        accent = AppsDisabledBadgeAccent,
                    )
                }
                if (isSystemApp) {
                    SessionManagementUtilityBadge(
                        text = ManagementTexts.Apps.SYSTEM.get(),
                        accent = AppsSystemBadgeAccent,
                    )
                }
            }
        }
    }
}

@Composable

internal fun SessionManagementAppBatchDialog(
    selectedCount: Int,
    onDismiss: () -> Unit,
    onEnable: () -> Unit,
    onDisable: () -> Unit,
    onForceStop: () -> Unit,
    onUninstall: () -> Unit,
    onExport: () -> Unit,
) {
    SessionManagementCenteredDialog(
        title = ManagementTexts.Apps.SELECTED_COUNT.format(selectedCount),
        onDismiss = onDismiss,
        leftButtonText = ManagementTexts.Apps.CANCEL.get(),
    ) {
        SessionManagementDialogCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
            ) {
                SessionManagementActionRow(
                    Icons.Default.VerifiedUser,
                    ManagementTexts.Apps.BATCH_ENABLE.get(),
                    onClick = onEnable
                )
                SessionManagementActionRow(
                    Icons.Default.VerifiedUser,
                    ManagementTexts.Apps.BATCH_DISABLE.get(),
                    onClick = onDisable
                )
                SessionManagementActionRow(
                    Icons.Default.PowerSettingsNew,
                    ManagementTexts.Apps.BATCH_FORCE_STOP.get(),
                    onClick = onForceStop
                )
                SessionManagementActionRow(
                    Icons.Default.DeleteOutline,
                    ManagementTexts.Apps.BATCH_UNINSTALL.get(),
                    onClick = onUninstall
                )
                SessionManagementActionRow(
                    Icons.Default.Download,
                    ManagementTexts.Apps.BATCH_EXPORT.get(),
                    onClick = onExport
                )
            }
        }
    }
}

@Composable
internal fun SessionManagementAppConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    SessionManagementCenteredDialog(
        title = title,
        onDismiss = onDismiss,
        leftButtonText = ManagementTexts.Apps.CANCEL.get(),
        rightButtonText = confirmText,
        onRightButtonClick = onConfirm,
    ) {
        SessionManagementDialogMessage(message)
    }
}

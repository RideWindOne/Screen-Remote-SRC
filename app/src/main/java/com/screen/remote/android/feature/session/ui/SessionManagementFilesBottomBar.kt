package com.screen.remote.android.feature.session.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.screen.remote.android.core.common.AppColors
import com.screen.remote.android.core.i18n.ManagementTexts

@Composable
internal fun SessionManagementFilesSelectionBottomBar(
    onDownload: () -> Unit,
    onCopy: () -> Unit,
    onCut: () -> Unit,
    onRename: () -> Unit,
    onDetails: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        shadowElevation = 1.dp,
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SessionManagementBottomIconAction(
                icon = Icons.Default.Download,
                label = ManagementTexts.Files.DOWNLOAD.get(),
                iconTint = AppColors.info,
                onClick = onDownload,
            )
            SessionManagementBottomIconAction(
                icon = Icons.Default.ContentCopy,
                label = ManagementTexts.Files.COPY.get(),
                iconTint = MaterialTheme.colorScheme.primary,
                onClick = onCopy,
            )
            SessionManagementBottomIconAction(
                icon = Icons.Default.ContentCut,
                label = ManagementTexts.Files.CUT.get(),
                iconTint = AppColors.warning,
                onClick = onCut,
            )
            SessionManagementBottomIconAction(
                icon = Icons.Default.Edit,
                label = ManagementTexts.Files.RENAME.get(),
                iconTint = AppColors.commandWindowAccent,
                onClick = onRename,
            )
            SessionManagementBottomIconAction(
                icon = Icons.Outlined.Info,
                label = ManagementTexts.Files.DETAILS.get(),
                iconTint = AppColors.info,
                onClick = onDetails,
            )
            SessionManagementBottomIconAction(
                icon = Icons.Default.DeleteOutline,
                label = ManagementTexts.Files.DELETE.get(),
                iconTint = AppColors.destructive,
                onClick = onDelete,
            )
        }
    }
}

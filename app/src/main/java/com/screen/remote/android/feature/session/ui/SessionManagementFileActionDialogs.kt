package com.screen.remote.android.feature.session.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.screen.remote.android.core.common.AppColors
import com.screen.remote.android.core.designsystem.component.AppDivider
import com.screen.remote.android.core.i18n.ManagementTexts

internal val FilesDialogSpacing = 12.dp
private val FilesDetailRowHeight = 40.dp
private val FilesDetailContentHeight = 286.dp
internal val FilesActionCardPadding = 8.dp
internal val FilesActionCardSpacing = 6.dp
internal val FilesMenuRowCornerRadius = 16.dp
internal val FilesMenuRowHorizontalPadding = 12.dp
internal val FilesMenuRowVerticalPadding = 12.dp
internal val FilesMenuRowIconSize = 20.dp

@Composable
internal fun SessionManagementFileActionCard(content: @Composable () -> Unit) {
    SessionManagementDialogCard {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = FilesActionCardPadding,
                        vertical = FilesActionCardPadding,
                    ),
            verticalArrangement = Arrangement.spacedBy(FilesActionCardSpacing),
        ) {
            content()
        }
    }
}


@Composable
private fun SessionManagementFileMenuRow(
    icon: ImageVector,
    label: String,
    iconTint: Color,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(FilesMenuRowCornerRadius),
        color = Color.Transparent,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(FilesMenuRowCornerRadius))
                    .clickable(enabled = enabled, onClick = onClick)
                    .padding(
                        horizontal = FilesMenuRowHorizontalPadding,
                        vertical = FilesMenuRowVerticalPadding,
                    ),
            horizontalArrangement = Arrangement.spacedBy(FilesDialogSpacing),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint =
                    if (enabled) {
                        iconTint
                    } else {
                        iconTint.copy(alpha = 0.5f)
                    },
                modifier = Modifier.size(FilesMenuRowIconSize),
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
}

@Composable
internal fun SessionManagementFileAddDialog(
    canPaste: Boolean,
    onDismiss: () -> Unit,
    onCreateFolder: () -> Unit,
    onCreateFile: () -> Unit,
    onUpload: () -> Unit,
    onPaste: () -> Unit,
) {
    SessionManagementCenteredDialog(
        title = ManagementTexts.Files.ADD.get(),
        onDismiss = onDismiss,
        leftButtonText = ManagementTexts.Files.CANCEL.get(),
    ) {
        SessionManagementFileActionCard {
            SessionManagementActionRow(
                icon = Icons.Default.Folder,
                label = ManagementTexts.Files.NEW_FOLDER.get(),
                onClick = onCreateFolder,
            )
            SessionManagementActionRow(
                icon = Icons.AutoMirrored.Filled.InsertDriveFile,
                label = ManagementTexts.Files.NEW_FILE.get(),
                onClick = onCreateFile,
            )
            SessionManagementActionRow(
                icon = Icons.Default.Download,
                label = ManagementTexts.Files.UPLOAD_FROM_DEVICE.get(),
                onClick = onUpload,
            )
            SessionManagementActionRow(
                icon = Icons.Default.ContentCopy,
                label = ManagementTexts.Files.PASTE.get(),
                enabled = canPaste,
                onClick = onPaste,
            )
        }
    }
}

@Composable
internal fun SessionManagementFileDeleteDialog(
    targets: List<RemoteFileEntry>,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    SessionManagementCenteredDialog(
        title = ManagementTexts.Files.DELETE_ITEM_S.format(targets.size),
        onDismiss = onDismiss,
        leftButtonText = ManagementTexts.Files.CANCEL.get(),
        rightButtonText = ManagementTexts.Files.DELETE.get(),
        onRightButtonClick = onConfirm,
    ) {
        Text(ManagementTexts.Files.CAN_T_BE_UNDONE_PLEASE_CONFIRM.get())
        Text(
            text = targets.joinToString(separator = "\n") { it.name },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 6,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun SessionManagementFileDetailDialog(
    entry: RemoteFileEntry,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val detail by produceState(
        initialValue = RemoteFileDetailSnapshot.loading(entry),
        key1 = entry.fullPath,
    ) {
        value = loadRemoteFileDetailSnapshot(entry)
    }

    SessionManagementCenteredDialog(
        title = detail.name,
        onDismiss = onDismiss,
    ) {
        val detailRows =
            listOf(
                ManagementTexts.Files.PATH.get() to detail.fullPath,
                ManagementTexts.Files.TYPE.get() to detail.typeLabel,
                ManagementTexts.Files.PERMISSIONS.get() to detail.permissions,
                ManagementTexts.Files.OWNER.get() to detail.owner,
                ManagementTexts.Files.GROUP.get() to detail.group,
                ManagementTexts.Files.SIZE.get() to detail.sizeLabel,
                ManagementTexts.Files.MODIFIED.get() to detail.modifiedTime,
            )
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(FilesDetailContentHeight),
        ) {
            val errorMessage = detail.errorMessage
            if (errorMessage != null) {
                SessionManagementNoteCard(
                    title = ManagementTexts.Files.FILE_DETAILS_LOAD_FAILED_TITLE.get(),
                    text = errorMessage,
                )
            } else {
                SessionManagementDialogCard {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp),
                    ) {
                        detailRows.forEachIndexed { index, (label, value) ->
                            if (detail.isLoading) {
                                SessionManagementInfoPlaceholderRow(
                                    label = label,
                                    rowMinHeight = FilesDetailRowHeight,
                                )
                            } else {
                                Box(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .then(
                                                if (index == 0) {
                                                    Modifier.combinedClickable(
                                                        onClick = {},
                                                        onLongClickLabel = ManagementTexts.Files.COPY_PATH.get(),
                                                        onLongClick = {
                                                            val clipboard =
                                                                context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                            clipboard.setPrimaryClip(
                                                                ClipData.newPlainText(
                                                                    ManagementTexts.Files.FILE_PATH.get(),
                                                                    detail.fullPath,
                                                                ),
                                                            )
                                                            Toast
                                                                .makeText(
                                                                    context,
                                                                    ManagementTexts.Files.PATH_COPIED.get(),
                                                                    Toast.LENGTH_SHORT,
                                                                ).show()
                                                        },
                                                    )
                                                } else {
                                                    Modifier
                                                },
                                            ),
                                ) {
                                    SessionManagementInfoRow(
                                        label = label,
                                        value = value,
                                        rowMinHeight = FilesDetailRowHeight,
                                    )
                                }
                            }
                            if (index != detailRows.lastIndex) {
                                AppDivider(modifier = Modifier.padding(start = 104.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SessionManagementFileActionDialog(
    entry: RemoteFileEntry,
    fileKind: RemoteFileKind,
    canEdit: Boolean,
    canPushBack: Boolean,
    onDismiss: () -> Unit,
    onPreview: () -> Unit,
    onOpenExternal: () -> Unit,
    onPushBack: () -> Unit,
    onEdit: () -> Unit,
    onDetails: () -> Unit,
) {
    val previewLabel =
        when (fileKind) {
            RemoteFileKind.Image -> ManagementTexts.Files.IMAGE_PREVIEW.get()
            RemoteFileKind.Video -> ManagementTexts.Files.VIDEO_PREVIEW.get()
            RemoteFileKind.Audio -> ManagementTexts.Files.AUDIO_PREVIEW.get()
            RemoteFileKind.Binary -> ManagementTexts.Files.BINARY_PREVIEW.get()
            RemoteFileKind.Text -> null
        }
    SessionManagementCenteredDialog(
        title = entry.name,
        onDismiss = onDismiss,
        leftButtonText = ManagementTexts.Files.CANCEL.get(),
    ) {
        SessionManagementFileActionCard {
            previewLabel?.let {
                SessionManagementFileMenuRow(
                    icon = Icons.Default.Info,
                    label = it,
                    iconTint = AppColors.info,
                    onClick = onPreview,
                )
            }
            SessionManagementFileMenuRow(
                icon = Icons.Default.PlayArrow,
                label = ManagementTexts.Files.OPEN_EXTERNALLY.get(),
                iconTint = MaterialTheme.colorScheme.primary,
                onClick = onOpenExternal,
            )
            if (fileKind != RemoteFileKind.Text) {
                SessionManagementFileMenuRow(
                    icon = Icons.Default.Upload,
                    label = ManagementTexts.Files.PUSH_BACK.get(),
                    iconTint = AppColors.success,
                    enabled = canPushBack,
                    onClick = onPushBack,
                )
            }
            SessionManagementFileMenuRow(
                icon = Icons.Default.Edit,
                label = ManagementTexts.Files.BUILT_IN_EDITOR.get(),
                iconTint = AppColors.warning,
                enabled = canEdit,
                onClick = onEdit,
            )
            SessionManagementFileMenuRow(
                icon = Icons.Outlined.Info,
                label = ManagementTexts.Files.DETAILS.get(),
                iconTint = AppColors.commandWindowAccent,
                onClick = onDetails,
            )
        }
    }
}


@Composable
internal fun SessionManagementOverwriteConfirmDialog(
    state: RemoteOverwriteConfirmState,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    SessionManagementCenteredDialog(
        title = state.title,
        onDismiss = onDismiss,
        leftButtonText = ManagementTexts.Files.CANCEL.get(),
        rightButtonText = ManagementTexts.Files.OVERWRITE.get(),
        onRightButtonClick = onConfirm,
    ) {
        SessionManagementDialogMessage(state.message)
    }
}


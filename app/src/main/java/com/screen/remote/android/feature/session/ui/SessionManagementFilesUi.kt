package com.screen.remote.android.feature.session.ui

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
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.screen.remote.android.core.common.AppColors
import com.screen.remote.android.core.i18n.ManagementTexts

private val FilesRowVerticalPadding = 7.dp

private data class RemoteFileIconPresentation(
    val icon: ImageVector,
    val tint: Color,
)

@Composable
internal fun SessionManagementFileRow(
    entry: RemoteFileEntry,
    selected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
) {
    val iconPresentation = remoteFileIconPresentation(entry)

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(SessionManagementCardShape)
                .background(
                    if (selected) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                    } else {
                        Color.Transparent
                    },
                )
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongPress,
                )
                .padding(horizontal = 16.dp, vertical = FilesRowVerticalPadding),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = iconPresentation.tint.copy(alpha = 0.1f),
        ) {
            Icon(
                imageVector = iconPresentation.icon,
                contentDescription = null,
                tint = iconPresentation.tint,
                modifier =
                    Modifier
                        .padding(10.dp)
                        .size(22.dp),
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = entry.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (entry.isDirectory) ManagementTexts.Files.FOLDER.get() else ManagementTexts.Files.FILE.get(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                if (!entry.isDirectory && entry.sizeBytes != null) {
                    Text(
                        text = formatFileSize(entry.sizeBytes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                Text(
                    text = entry.detail,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (selectionMode) {
            Icon(
                imageVector = if (selected) Icons.Default.Check else Icons.Default.Add,
                contentDescription = if (selected) ManagementTexts.Files.SELECTED.get() else ManagementTexts.Files.NOT_SELECTED.get(),
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun remoteFileIconPresentation(entry: RemoteFileEntry): RemoteFileIconPresentation {
    if (entry.isDirectory) {
        return RemoteFileIconPresentation(
            icon = Icons.Default.Folder,
            tint = MaterialTheme.colorScheme.primary,
        )
    }

    return when (entry.name.substringAfterLast('.', missingDelimiterValue = "").lowercase()) {
        "apk", "apks", "xapk" -> RemoteFileIconPresentation(Icons.Default.Android, AppColors.success)
        "mp3", "flac", "wav", "m4a", "aac", "ogg", "opus" ->
            RemoteFileIconPresentation(Icons.Default.MusicNote, AppColors.commandMemoryAccent)

        "mov", "mp4", "m4v", "mkv", "avi", "webm", "3gp" ->
            RemoteFileIconPresentation(Icons.Default.Movie, AppColors.commandWindowAccent)

        "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif" ->
            RemoteFileIconPresentation(Icons.Default.Photo, AppColors.info)

        "pdf" -> RemoteFileIconPresentation(Icons.Default.PictureAsPdf, AppColors.destructive)
        "zip", "rar", "7z", "tar", "gz", "tgz", "bz2", "xz" ->
            RemoteFileIconPresentation(Icons.Default.Archive, AppColors.warning)

        "xml", "json", "kt", "java", "js", "ts", "html", "css", "sh", "py", "yaml", "yml" ->
            RemoteFileIconPresentation(Icons.Default.Code, AppColors.commandAppAccent)

        "txt", "log", "md", "csv", "ini", "conf" ->
            RemoteFileIconPresentation(Icons.Default.Description, AppColors.commandDeviceAccent)

        else ->
            RemoteFileIconPresentation(
                Icons.AutoMirrored.Filled.InsertDriveFile,
                MaterialTheme.colorScheme.onSurfaceVariant,
            )
    }
}

@Composable
internal fun SessionManagementFileListSkeleton() {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        repeat(6) { index ->
            SessionManagementFilePlaceholderRow(isDirectory = index % 3 != 1)
            if (index != 5) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 64.dp, end = 16.dp)
                            .background(
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                            )
                            .height(1.dp),
                )
            }
        }
    }
}

@Composable
private fun SessionManagementFilePlaceholderRow(isDirectory: Boolean) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = FilesRowVerticalPadding),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color =
                if (isDirectory) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
                } else {
                    MaterialTheme.colorScheme.background
                },
        ) {
            Box(
                modifier =
                    Modifier
                        .padding(10.dp)
                        .size(22.dp),
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.background,
            ) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth(0.56f)
                            .height(18.dp),
                )
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.background,
            ) {
                Box(
                    modifier =
                        Modifier
                            .width(72.dp)
                            .height(14.dp),
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.colorScheme.background,
        ) {
            Box(
                modifier =
                    Modifier
                        .width(44.dp)
                        .height(14.dp),
            )
        }
    }
}

@Composable
internal fun SessionManagementBottomIconAction(
    icon: ImageVector,
    label: String,
    iconTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    onClick: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .clip(
                    RoundedCornerShape(12.dp),
                )
                .clickable(onClick = onClick)
                .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = iconTint,
        )
    }
}

package com.screen.remote.android.feature.session.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.screen.remote.android.core.common.AppDimens
import com.screen.remote.android.core.common.AppTextSizes
import com.screen.remote.android.core.common.constants.IosDesignTokens
import com.screen.remote.android.core.designsystem.component.AppDivider
import androidx.compose.foundation.text.selection.SelectionContainer
import com.screen.remote.android.core.i18n.CommonTexts
import com.screen.remote.android.core.i18n.ManagementTexts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import kotlin.math.roundToInt

private val FilesDialogButtonSpacing = 4.dp
private val FilesTextEditorHorizontalPadding = 16.dp
private val FilesTextEditorTopActionSpacing = 4.dp
private val FilesTextEditorMinHeight = 360.dp
private val FilesTextEditorMaxHeight = 520.dp
private val FilesImagePreviewHeight = 280.dp
private val FilesVideoPreviewHeight = 280.dp
private val FilesBinaryPreviewHeight = 320.dp
private val FilesBinaryPreviewHorizontalPadding = 12.dp
private val FilesBinaryPreviewVerticalPadding = 10.dp

private class ImagePreviewDecodeState(
    val bitmap: Bitmap? = null,
    val loading: Boolean = true,
)

@Composable
internal fun SessionManagementTextEditorDialog(
    state: RemoteTextEditorState,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    onOpenExternal: () -> Unit,
) {
    var content by remember(state.entry.fullPath, state.localFile.absolutePath) { mutableStateOf(state.content) }

    SessionManagementCenteredDialog(
        title = ManagementTexts.Files.EDIT.format(state.entry.name),
        onDismiss = onDismiss,
        widthRatio = SessionManagementContentWidthFraction,
        maxHeightRatio = 0.9f,
        contentPadding = FilesTextEditorHorizontalPadding,
        rightButtonText = ManagementTexts.Files.SAVE.get(),
        onRightButtonClick = { onSave(content) },
    ) {
        Text(
            text = state.entry.fullPath,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        OutlinedTextField(
            value = content,
            onValueChange = { content = it },
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(
                        min = FilesTextEditorMinHeight,
                        max = FilesTextEditorMaxHeight,
                    ),
            label = { Text(ManagementTexts.Files.FILE_CONTENT.get()) },
            singleLine = false,
            maxLines = Int.MAX_VALUE,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(
                FilesTextEditorTopActionSpacing,
                Alignment.End,
            ),
        ) {
            SessionManagementFileDialogButton(
                text = ManagementTexts.Files.OPEN_EXTERNALLY.get(),
                onClick = onOpenExternal,
            )
        }
    }
}

@Composable
internal fun SessionManagementImagePreviewDialog(
    state: RemotePreparedFileState,
    onDismiss: () -> Unit,
    onOpenExternal: () -> Unit,
    onPushBack: () -> Unit,
) {
    val containerSize = LocalWindowInfo.current.containerSize
    val density = LocalDensity.current
    val targetWidthPx = (containerSize.width * 0.9f).roundToInt()
    val targetHeightPx = with(density) { FilesImagePreviewHeight.roundToPx() }
    val imageState by produceState(
        initialValue = ImagePreviewDecodeState(),
        key1 = state.localFile.absolutePath,
        key2 = targetWidthPx to targetHeightPx,
    ) {
        value =
            ImagePreviewDecodeState(
                loading = false,
                bitmap =
                    withContext(Dispatchers.IO) {
                        decodeSampledPreviewBitmap(
                            path = state.localFile.absolutePath,
                            targetWidthPx = targetWidthPx,
                            targetHeightPx = targetHeightPx,
                        )
                    },
            )
    }

    DisposableEffect(imageState.bitmap) {
        onDispose {
            imageState.bitmap?.recycle()
        }
    }

    SessionManagementFilePreviewDialog(
        title = ManagementTexts.Files.IMAGE_PREVIEW.get(),
        path = state.entry.fullPath,
        onDismiss = onDismiss,
        onOpenExternal = onOpenExternal,
        onPushBack = onPushBack,
    ) {
        val decodedBitmap = imageState.bitmap
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(FilesImagePreviewHeight),
            contentAlignment = Alignment.Center,
        ) {
            when {
                imageState.loading -> {
                    Text(ManagementTexts.Files.DECODING_IMAGE.get())
                }

                decodedBitmap != null -> {
                    Image(
                        bitmap = decodedBitmap.asImageBitmap(),
                        contentDescription = state.entry.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                else -> {
                    Text(ManagementTexts.Files.COULDN_T_DECODE_IMAGE.get())
                }
            }
        }
    }
}

private fun decodeSampledPreviewBitmap(
    path: String,
    targetWidthPx: Int,
    targetHeightPx: Int,
): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
        return null
    }

    var sampleSize = 1
    val safeTargetWidth = targetWidthPx.coerceAtLeast(1)
    val safeTargetHeight = targetHeightPx.coerceAtLeast(1)
    while (
        bounds.outWidth / (sampleSize * 2) >= safeTargetWidth &&
        bounds.outHeight / (sampleSize * 2) >= safeTargetHeight
    ) {
        sampleSize *= 2
    }

    return BitmapFactory.decodeFile(
        path,
        BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        },
    )
}

@Composable
internal fun SessionManagementVideoPreviewDialog(
    state: RemotePreparedFileState,
    onDismiss: () -> Unit,
    onOpenExternal: () -> Unit,
    onPushBack: () -> Unit,
) {
    var videoView by remember(state.localFile.absolutePath) { mutableStateOf<VideoView?>(null) }

    DisposableEffect(state.localFile.absolutePath) {
        onDispose {
            videoView?.stopPlayback()
            videoView?.setOnPreparedListener(null)
            videoView?.setMediaController(null)
            videoView = null
        }
    }

    SessionManagementFilePreviewDialog(
        title = ManagementTexts.Files.VIDEO_PREVIEW.get(),
        path = state.entry.fullPath,
        onDismiss = onDismiss,
        onOpenExternal = onOpenExternal,
        onPushBack = onPushBack,
    ) {
        AndroidView(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(FilesVideoPreviewHeight),
            factory = { context ->
                VideoView(context).apply {
                    videoView = this
                    tag = state.localFile.absolutePath
                    setVideoPath(state.localFile.absolutePath)
                    setMediaController(MediaController(context).also { it.setAnchorView(this) })
                    setOnPreparedListener { start() }
                }
            },
            update = { view ->
                if (videoView !== view) {
                    videoView = view
                }
                if (view.tag != state.localFile.absolutePath) {
                    view.stopPlayback()
                    view.tag = state.localFile.absolutePath
                    view.setVideoPath(state.localFile.absolutePath)
                    view.setOnPreparedListener { it.start() }
                }
            },
        )
    }
}

@Composable
internal fun SessionManagementBinaryPreviewDialog(
    state: RemoteBinaryPreviewState,
    onDismiss: () -> Unit,
    onOpenExternal: () -> Unit,
    onPushBack: () -> Unit,
) {
    val previewLines =
        remember(state.preview) {
            state.preview.lineSequence().toList()
        }

    SessionManagementFilePreviewDialog(
        title = ManagementTexts.Files.BINARY_PREVIEW.get(),
        path = state.entry.fullPath,
        onDismiss = onDismiss,
        onOpenExternal = onOpenExternal,
        onPushBack = onPushBack,
    ) {
        SessionManagementDialogCard {
            SelectionContainer {
                LazyColumn(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(FilesBinaryPreviewHeight)
                            .padding(
                                horizontal = FilesBinaryPreviewHorizontalPadding,
                                vertical = FilesBinaryPreviewVerticalPadding,
                            ),
                ) {
                    itemsIndexed(
                        items = previewLines,
                        key = { index, _ -> index },
                    ) { _, line ->
                        Text(
                            text = line,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@Composable

internal fun SessionManagementFilePreviewDialog(
    title: String,
    path: String,
    onDismiss: () -> Unit,
    onOpenExternal: () -> Unit,
    onPushBack: () -> Unit,
    content: @Composable () -> Unit,
) {
    SessionManagementCenteredDialog(
        title = title,
        onDismiss = onDismiss,
        widthRatio = SessionManagementContentWidthFraction,
        maxHeightRatio = 0.84f,
    ) {
        Text(
            text = path,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        content()
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(
                FilesDialogButtonSpacing,
                Alignment.End,
            ),
        ) {
            SessionManagementFileDialogButton(
                text = ManagementTexts.Files.OPEN_EXTERNALLY.get(),
                onClick = onOpenExternal,
            )
            SessionManagementFileDialogButton(
                text = ManagementTexts.Files.PUSH_BACK.get(),
                onClick = onPushBack,
            )
        }
    }
}


@Composable
internal fun SessionManagementFileDialogButton(
    text: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    MiuixTextButton(
        text = text,
        enabled = enabled,
        onClick = onClick,
        colors =
            MiuixButtonDefaults.textButtonColors(
                color = Color.Transparent,
                disabledColor = Color.Transparent,
                textColor = MaterialTheme.colorScheme.primary,
            ),
    )
}

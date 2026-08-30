package com.screen.remote.android.feature.remote.widget.video

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.view.Surface
import android.view.SurfaceHolder
import android.view.View
import android.widget.ImageView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.viewinterop.AndroidView
import com.screen.remote.android.core.common.constants.LogTags
import com.screen.remote.android.core.common.manager.LogManager
import com.screen.remote.android.core.data.repository.SessionData
import com.screen.remote.android.feature.remote.presentation.ControlViewModel
import com.screen.remote.android.feature.remote.presentation.VideoDecoderManager
import com.screen.remote.android.feature.remote.widget.touch.RemoteTouchEventDispatcher
import kotlin.math.min

@SuppressLint("ConfigurationScreenWidthHeight")
@Composable
fun VideoDisplayArea(
    controlViewModel: ControlViewModel,
    sessionData: SessionData?,
    videoAspectRatio: Float,
    videoWidth: Int,
    videoHeight: Int,
    compatibilityFrame: Bitmap?,
    configuration: android.content.res.Configuration,
    isMirrorMode: Boolean = false,
    onSurfaceHolderChanged: (SurfaceHolder?) -> Unit,
    onRenderSurfaceChanged: (Surface?) -> Unit,
    videoDecoderManager: VideoDecoderManager,
    overlayContent: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit = {},
) {
    val touchDispatcher =
        remember(controlViewModel) {
            RemoteTouchEventDispatcher { action, pointerId, x, y, screenWidth, screenHeight, pressure ->
                controlViewModel.sendTouchEvent(
                    action = action,
                    pointerId = pointerId,
                    x = x,
                    y = y,
                    screenWidth = screenWidth,
                    screenHeight = screenHeight,
                    pressure = pressure,
                )
            }
        }

    DisposableEffect(touchDispatcher, videoWidth, videoHeight, isMirrorMode) {
        onDispose {
            touchDispatcher.cancelActivePointers(videoWidth, videoHeight)
        }
    }

    val handleTouch: (View, android.view.MotionEvent) -> Boolean = { view, event ->
        touchDispatcher.handle(view, event, videoWidth, videoHeight, isMirrorMode = isMirrorMode)
    }

    val handleGenericMotion: (View, android.view.MotionEvent) -> Boolean = { view, event ->
        if (event.actionMasked == android.view.MotionEvent.ACTION_SCROLL &&
            videoWidth > 0 && videoHeight > 0 && view.width > 0 && view.height > 0
        ) {
            val maxX = (videoWidth - 1).coerceAtLeast(0)
            val maxY = (videoHeight - 1).coerceAtLeast(0)
            val xClamped = (event.x / view.width * videoWidth).toInt().coerceIn(0, maxX)
            val x = if (isMirrorMode) maxX - xClamped else xClamped
            val y = (event.y / view.height * videoHeight).toInt().coerceIn(0, maxY)
            val vScroll = event.getAxisValue(android.view.MotionEvent.AXIS_VSCROLL)
            val rawHScroll = event.getAxisValue(android.view.MotionEvent.AXIS_HSCROLL)
            val hScroll = if (isMirrorMode) -rawHScroll else rawHScroll
            val buttons = event.buttonState
            controlViewModel.sendScrollEvent(
                x = x,
                y = y,
                screenWidth = videoWidth,
                screenHeight = videoHeight,
                hScroll = hScroll,
                vScroll = vScroll,
                buttons = buttons,
            )
            true
        } else {
            false
        }
    }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        var containerSize by remember { mutableStateOf(IntSize.Zero) }
        var lastLoggedScale by remember { mutableStateOf("") }
        val containerAspectRatio =
            configuration.screenWidthDp.toFloat() / configuration.screenHeightDp.toFloat()
        val matchHeightFirst = videoAspectRatio < containerAspectRatio

        val useFullScreen = sessionData?.config?.let { it.useFullScreen && !it.gameMode } ?: false
        val shouldUseTextureView = useFullScreen

        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .aspectRatio(
                        videoAspectRatio,
                        matchHeightConstraintsFirst = matchHeightFirst,
                    )
                    .onGloballyPositioned { containerSize = it.size },
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = if (isMirrorMode) -1f else 1f
                        },
            ) {
                if (sessionData?.config?.compatibilityMode == true) {
                AndroidView(
                    factory = { context ->
                        ImageView(context).apply {
                            scaleType = ImageView.ScaleType.FIT_CENTER
                            setBackgroundColor(android.graphics.Color.BLACK)
                        }
                    },
                    update = { imageView ->
                        imageView.setAccessibleOnTouchListener(handleTouch)
                        imageView.setOnGenericMotionListener(handleGenericMotion)
                        if (compatibilityFrame == null) {
                            imageView.setImageDrawable(null)
                        } else {
                            imageView.setImageBitmap(compatibilityFrame)
                            if (containerSize.width > 0 &&
                                containerSize.height > 0 &&
                                compatibilityFrame.width > 0 &&
                                compatibilityFrame.height > 0
                            ) {
                                val scaleX = containerSize.width.toFloat() / compatibilityFrame.width.toFloat()
                                val scaleY = containerSize.height.toFloat() / compatibilityFrame.height.toFloat()
                                val scale = min(scaleX, scaleY)
                                val summary =
                                    "${compatibilityFrame.width}x${compatibilityFrame.height}|" +
                                        "${containerSize.width}x${containerSize.height}|${scale}"
                                if (summary != lastLoggedScale) {
                                    lastLoggedScale = summary
                                    LogManager.d(
                                        LogTags.REMOTE_DISPLAY,
                                        "Compatibility Display\n" +
                                            "Bitmap: ${compatibilityFrame.width}x${compatibilityFrame.height}\n" +
                                            "Container: ${containerSize.width}x${containerSize.height}\n" +
                                            "Scale: $scale",
                                    )
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            } else if (shouldUseTextureView) {
                var renderSurface by remember { mutableStateOf<Surface?>(null) }

                DisposableEffect(Unit) {
                    onDispose {
                        // MediaCodec 必须先切回 dummy Surface，再释放 TextureView 的包装 Surface。
                        videoDecoderManager.videoDecoder?.setSurface(null)
                        renderSurface?.release()
                        renderSurface = null
                        onRenderSurfaceChanged(null)
                    }
                }

                VideoTextureView(
                    onSurfaceTextureAvailable = { texture ->
                        val surface =
                            renderSurface?.takeIf { it.isValid }
                                ?: Surface(texture).also { renderSurface = it }
                        onRenderSurfaceChanged(surface)
                        videoDecoderManager.setSurfaceImmediate(surface)
                    },
                    onSurfaceTextureDestroyed = {
                        videoDecoderManager.videoDecoder?.setSurface(null)
                        renderSurface?.release()
                        renderSurface = null
                        onRenderSurfaceChanged(null)
                    },
                    onTouch = handleTouch,
                    onGenericMotion = handleGenericMotion,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                VideoSurfaceView(
                    modifier = Modifier.fillMaxSize(),
                    onSurfaceCreated = { holder ->
                        onSurfaceHolderChanged(holder)
                        videoDecoderManager.setSurfaceImmediate(holder)
                    },
                    onSurfaceChanged = { holder, _, _ ->
                        onSurfaceHolderChanged(holder)
                        videoDecoderManager.setSurfaceImmediate(holder)
                    },
                    onSurfaceDestroyed = { _ ->
                        videoDecoderManager.videoDecoder?.setSurface(null)
                        onSurfaceHolderChanged(null)
                    },
                    onTouch = handleTouch,
                    onGenericMotion = handleGenericMotion,
                )
            }
        }

        overlayContent()
    }
}
}

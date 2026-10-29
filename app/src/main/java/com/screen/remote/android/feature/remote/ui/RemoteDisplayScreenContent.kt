package com.screen.remote.android.feature.remote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import com.screen.remote.android.core.common.manager.rememberText
import com.screen.remote.android.core.common.util.FilePickerHelper
import com.screen.remote.android.core.i18n.RemoteTexts
import com.screen.remote.android.feature.remote.presentation.ConnectionViewModel
import com.screen.remote.android.feature.remote.presentation.ControlViewModel
import com.screen.remote.android.feature.remote.ui.internal.RemoteLayoutInspectorOverlay
import com.screen.remote.android.feature.remote.widget.connection.ConnectionActionOverlay
import com.screen.remote.android.feature.remote.widget.connection.ConnectionStateOverlay
import com.screen.remote.android.feature.remote.widget.floating.AutoFloatingMenu
import com.screen.remote.android.feature.remote.widget.touch.KeyboardInputHandler
import com.screen.remote.android.feature.remote.widget.video.RemotePerformanceStatsOverlay
import com.screen.remote.android.feature.remote.widget.video.VideoDisplayArea
import com.screen.remote.android.infrastructure.scrcpy.session.model.DecoderResolutionRecoveryRequest
import com.screen.remote.android.infrastructure.scrcpy.session.model.VideoResolutionRecoverySource
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

@Composable
internal fun RemoteDisplayScreenContent(
    sessionId: String,
    routeState: RemoteDisplayScreenRouteState,
    controlViewModel: ControlViewModel,
    connectionViewModel: ConnectionViewModel,
    onClose: () -> Unit,
) {
    val configuration = LocalConfiguration.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val uploadLauncher =
        FilePickerHelper.rememberImportFileLauncher { uri ->
            uri?.let(routeState.sendSelectedFile)
        }

    LaunchedEffect(routeState.uploadPickerRequestToken) {
        if (routeState.uploadPickerRequestToken > 0) {
            uploadLauncher.launch(arrayOf("*/*"))
        }
    }

    LaunchedEffect(routeState.layoutInspectorState.isOverlayVisible) {
        if (routeState.layoutInspectorState.isOverlayVisible) {
            while (true) {
                delay(1000.milliseconds)
                routeState.refreshLayoutInspectorOverlay()
            }
        }
    }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Color.Black),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (
                shouldShowFloatingMenu(
                    videoAvailable = routeState.videoStream != null || routeState.compatibilityFrame != null,
                    showFloatingBall = routeState.sessionData?.config?.showFloatingBall,
                )
            ) {
                AutoFloatingMenu(actions = routeState.floatingMenuActions)
            }

            VideoDisplayArea(
                controlViewModel = controlViewModel,
                sessionData = routeState.sessionData,
                videoAspectRatio = routeState.videoAspectRatio,
                videoWidth = routeState.videoWidth,
                videoHeight = routeState.videoHeight,
                compatibilityFrame = routeState.compatibilityFrame,
                configuration = configuration,
                isMirrorMode = routeState.isMirrorMode,
                onSurfaceHolderChanged = routeState.onSurfaceHolderChanged,
                onRenderSurfaceChanged = routeState.onRenderSurfaceChanged,
                videoDecoderManager = routeState.videoDecoderManager,
            ) {
                if (routeState.layoutInspectorState.isOverlayVisible) {
                    RemoteLayoutInspectorOverlay(
                        snapshot = routeState.layoutInspectorState.snapshot,
                        nodes = routeState.layoutInspectorState.nodes,
                        isLoading = routeState.layoutInspectorState.isLoading,
                        onRefresh = routeState.refreshLayoutInspectorOverlay,
                        onClose = routeState.hideLayoutInspectorOverlay,
                    )
                }

                if (
                    routeState.layoutInspectorState.isOverlayVisible &&
                    routeState.layoutInspectorState.isTargetKeyboardVisible
                ) {
                    Surface(
                        modifier =
                            Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 40.dp),
                        color = Color(0xCC1F2937),
                        shape = RoundedCornerShape(12.dp),
                        tonalElevation = 0.dp,
                    ) {
                        Text(
                            text = RemoteTexts.REMOTE_TARGET_KEYBOARD_OPEN.get(),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }

            if (
                routeState.settings.showPerformanceStats &&
                routeState.videoStream != null
            // && routeState.sessionData?.config?.gameMode != true // 游戏模式禁用帧率显示和网络速率
            ) {
                RemotePerformanceStatsOverlay(
                    videoDecoderManager = routeState.videoDecoderManager,
                    isNetworkSession = routeState.sessionData?.isUsbConnection() != true,
                    modifier =
                        Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp),
                )
            }

            ConnectionStateOverlay(
                connectionState =
                    connectionStateForRemoteOverlay(
                        connectionState = routeState.connectionState,
                        compatibilityMode = routeState.sessionData?.config?.compatibilityMode == true,
                        compatibilityFrameAvailable = routeState.compatibilityFrame != null,
                    ),
                sessionName = routeState.sessionData?.name.orEmpty(),
                messageListState = routeState.messageListState,
                onReconnect = connectionViewModel::reconnectActiveSession,
                onClose = onClose,
            )

            if (routeState.showKeyboardInput) {
                KeyboardInputHandler(
                    controlViewModel = controlViewModel,
                    keyboardController = keyboardController,
                    requestToken = routeState.keyboardRequestToken,
                    onDismiss = { routeState.onKeyboardInputVisibleChange(false) },
                )
            }
        }
    }

    routeState.decoderResolutionRecoveryRequest?.let { request ->
        DecoderResolutionRecoveryOverlay(
            request = request,
            onConfirm = connectionViewModel::confirmDecoderResolutionRecovery,
            onDismiss = {
                connectionViewModel.dismissDecoderResolutionRecovery()
                onClose()
            },
        )
    }
}

@Composable
private fun DecoderResolutionRecoveryOverlay(
    request: DecoderResolutionRecoveryRequest,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isServerCaptureFailure = request.source == VideoResolutionRecoverySource.ServerCapture
    val title =
        rememberText(
            if (isServerCaptureFailure) {
                RemoteTexts.REMOTE_CAPTURE_SIZE_UNSUPPORTED_TITLE
            } else {
                RemoteTexts.REMOTE_DECODER_SIZE_UNSUPPORTED_TITLE
            },
        )
    val confirm = rememberText(RemoteTexts.REMOTE_DECODER_SIZE_RECOVERY_CONFIRM)
    val cancel = rememberText(RemoteTexts.REMOTE_DECODER_SIZE_RECOVERY_CANCEL)

    ConnectionActionOverlay(
        title = title,
        message =
            if (isServerCaptureFailure) {
                RemoteTexts.REMOTE_CAPTURE_SIZE_UNSUPPORTED_MESSAGE.format(request.suggestedMaxSize)
            } else {
                RemoteTexts.REMOTE_DECODER_SIZE_UNSUPPORTED_MESSAGE.format(
                    request.decoderName,
                    request.width,
                    request.height,
                    request.suggestedMaxSize,
                )
            },
        confirmText = confirm,
        dismissText = cancel,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

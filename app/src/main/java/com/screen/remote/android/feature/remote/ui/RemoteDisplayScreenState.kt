package com.screen.remote.android.feature.remote.ui

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.view.Surface
import android.view.SurfaceHolder
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import com.screen.remote.android.core.common.util.resolveLocalDisplaySpec
import com.screen.remote.android.core.data.repository.SessionData
import com.screen.remote.android.core.data.repository.SessionRepository
import com.screen.remote.android.core.designsystem.component.MessageListState
import com.screen.remote.android.core.designsystem.component.rememberMessageListState
import com.screen.remote.android.core.domain.model.AppSettings
import com.screen.remote.android.core.domain.model.ConnectionProgress
import com.screen.remote.android.core.i18n.RemoteTexts
import com.screen.remote.android.feature.remote.model.RemoteUiLayoutNode
import com.screen.remote.android.feature.remote.model.RemoteUiLayoutSnapshot
import com.screen.remote.android.feature.remote.presentation.ConnectStatus
import com.screen.remote.android.feature.remote.presentation.ConnectionViewModel
import com.screen.remote.android.feature.remote.presentation.ControlViewModel
import com.screen.remote.android.feature.remote.presentation.RemoteFileSendResult
import com.screen.remote.android.feature.remote.presentation.VideoDecoderManager
import com.screen.remote.android.feature.remote.presentation.rememberAudioDecoderManager
import com.screen.remote.android.feature.remote.presentation.rememberVideoDecoderManager
import com.screen.remote.android.feature.remote.widget.floating.FloatingMenuActions
import com.screen.remote.android.feature.settings.viewmodel.SettingsViewModel
import com.screen.remote.android.infrastructure.media.audio.AudioStream
import com.screen.remote.android.infrastructure.scrcpy.connection.ConnectionState
import com.screen.remote.android.infrastructure.scrcpy.protocol.VideoStream
import com.screen.remote.android.infrastructure.scrcpy.session.model.DecoderResolutionRecoveryRequest
import kotlinx.coroutines.launch

internal data class HardwareKeyEventData(
    val keyCode: Int,
    val action: Int,
    val metaState: Int,
    val repeat: Int,
)

internal data class RemoteLayoutInspectorUiState(
    val isLoading: Boolean,
    val isOverlayVisible: Boolean,
    val isTargetKeyboardVisible: Boolean,
    val snapshot: RemoteUiLayoutSnapshot?,
    val nodes: List<RemoteUiLayoutNode>,
)

internal data class RemoteDisplayScreenRouteState(
    val videoStream: VideoStream?,
    val compatibilityFrame: Bitmap?,
    val audioStream: AudioStream?,
    val connectionState: ConnectionState,
    val connectStatus: ConnectStatus,
    val connectionProgress: List<ConnectionProgress>,
    val decoderResolutionRecoveryRequest: DecoderResolutionRecoveryRequest?,
    val settings: AppSettings,
    val sessionData: SessionData?,
    val messageListState: MessageListState,
    val videoDecoderManager: VideoDecoderManager,
    val floatingMenuActions: FloatingMenuActions,
    val uploadPickerRequestToken: Int,
    val keyboardRequestToken: Int,
    val layoutInspectorState: RemoteLayoutInspectorUiState,
    val sendSelectedFile: (Uri) -> Unit,
    val refreshLayoutInspectorOverlay: () -> Unit,
    val hideLayoutInspectorOverlay: () -> Unit,
    val showKeyboardInput: Boolean,
    val onKeyboardInputVisibleChange: (Boolean) -> Unit,
    val surfaceHolder: SurfaceHolder?,
    val onSurfaceHolderChanged: (SurfaceHolder?) -> Unit,
    val renderSurface: Surface?,
    val onRenderSurfaceChanged: (Surface?) -> Unit,
    val lifecycleState: Lifecycle.Event,
    val onLifecycleStateChanged: (Lifecycle.Event) -> Unit,
    val videoAspectRatio: Float,
    val videoWidth: Int,
    val videoHeight: Int,
    val isMirrorMode: Boolean,
    val onVideoMetricsChanged: (Int, Int, Float) -> Unit,
    val showPatternLockDialog: androidx.compose.runtime.MutableState<Boolean>,
    val usePatternLockCache: androidx.compose.runtime.MutableState<Boolean>,
)

@Composable
internal fun rememberRemoteDisplayScreenRouteState(
    context: Context,
    sessionId: String,
    sessionRepository: SessionRepository,
    controlViewModel: ControlViewModel,
    connectionViewModel: ConnectionViewModel,
    settingsViewModel: SettingsViewModel,
    onBackToApp: () -> Unit = {},
): RemoteDisplayScreenRouteState {
    val videoStream by connectionViewModel.getVideoStream().collectAsState()
    val compatibilityFrame by connectionViewModel.getCompatibilityFrame().collectAsState()
    val videoResolution by connectionViewModel.getVideoResolution().collectAsState()
    val audioStream by connectionViewModel.getAudioStream().collectAsState()
    val connectionState by connectionViewModel.getConnectionState().collectAsState()
    val connectStatus by connectionViewModel.connectStatus.collectAsState()
    val connectionProgress by connectionViewModel.connectionProgress.collectAsState()
    val decoderResolutionRecoveryRequest by connectionViewModel.decoderResolutionRecoveryRequest.collectAsState()
    val settings by settingsViewModel.settings.collectAsState()
    val sessionData by remember(sessionId, sessionRepository) {
        sessionRepository.getSessionDataFlow(sessionId)
    }.collectAsState(initial = null)
    val activeSessionData by connectionViewModel.activeSessionData.collectAsState()
    val resolvedSessionData = activeSessionData?.takeIf { it.id == sessionId } ?: sessionData
    val scope = rememberCoroutineScope()

    DisposableEffect(resolvedSessionData?.config?.keepDeviceAwake) {
        val activity = context as? ComponentActivity
        if (resolvedSessionData?.config?.keepDeviceAwake == true) {
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val messageListState = rememberMessageListState()

    var showKeyboardInput by remember { mutableStateOf(false) }
    var keyboardRequestToken by remember { mutableIntStateOf(0) }
    var isLayoutInspectorLoading by remember { mutableStateOf(false) }
    var isSendingFile by remember { mutableStateOf(false) }
    var uploadPickerRequestToken by remember { mutableIntStateOf(0) }
    var isLayoutInspectorVisible by remember { mutableStateOf(false) }
    var isLayoutInspectorAutoRefreshEnabled by remember { mutableStateOf(false) }
    var isTargetKeyboardVisible by remember { mutableStateOf(false) }
    var layoutInspectorSnapshot by remember { mutableStateOf<RemoteUiLayoutSnapshot?>(null) }
    var layoutInspectorNodes by remember { mutableStateOf<List<RemoteUiLayoutNode>>(emptyList()) }
    var surfaceHolder by remember { mutableStateOf<SurfaceHolder?>(null) }
    var renderSurface by remember { mutableStateOf<Surface?>(null) }
    var lifecycleState by remember { mutableStateOf(Lifecycle.Event.ON_ANY) }
    var videoAspectRatio by remember { mutableFloatStateOf(9f / 16f) }
    var videoWidth by remember { mutableIntStateOf(0) }
    var videoHeight by remember { mutableIntStateOf(0) }
    var isMirrorMode by remember { mutableStateOf(false) }
    val deviceResolutionAdaptedState = remember { mutableStateOf(false) }
    val showPatternLockDialog = remember { mutableStateOf(false) }
    val usePatternLockCache = remember { mutableStateOf(true) }

    LaunchedEffect(resolvedSessionData?.config?.compatibilityMode, videoResolution) {
        if (resolvedSessionData?.config?.compatibilityMode == true) {
            videoResolution?.let { (width, height) ->
                if (width > 0 && height > 0) {
                    videoWidth = width
                    videoHeight = height
                    videoAspectRatio = width.toFloat() / height.toFloat()
                }
            }
        }
    }

    LaunchedEffect(connectionState) {
        if (connectionState is ConnectionState.Connected) {
            controlViewModel.getTargetDisplayInfo()
                .onSuccess { displayInfo ->
                    deviceResolutionAdaptedState.value =
                        isDisplayAdaptedToLocalDevice(displayInfo, context.resolveLocalDisplaySpec())
                }
        } else {
            deviceResolutionAdaptedState.value = false
        }
    }

    rememberAudioDecoderManager(
        connectionViewModel = connectionViewModel,
        audioStream = audioStream,
        audioVolume = 1.0f,
    )

    val videoDecoderManager =
        rememberVideoDecoderManager(
            connectionViewModel = connectionViewModel,
            videoStream = videoStream,
            surfaceHolder = surfaceHolder,
            renderSurface = renderSurface,
            usePersistentSurface =
                resolvedSessionData?.config?.let { it.useFullScreen && !it.gameMode } ?: false,
            lifecycleState = lifecycleState,
            onVideoSizeChanged = { width, height, aspectRatio ->
                videoWidth = width
                videoHeight = height
                videoAspectRatio = aspectRatio
            },
        )

    fun requestLayoutInspectorRender(showOverlayOnSuccess: Boolean) {
        if (isLayoutInspectorLoading) {
            return
        }

        scope.launch {
            isLayoutInspectorLoading = true

            val result = controlViewModel.captureCurrentUiLayout()
            result
                .onSuccess { snapshot ->
                    if (snapshot.nodes.isEmpty()) {
                        layoutInspectorSnapshot = snapshot
                        layoutInspectorNodes = emptyList()
                        isLayoutInspectorVisible = false
                        isLayoutInspectorAutoRefreshEnabled = false
                        Toast.makeText(context, RemoteTexts.REMOTE_LAYOUT_RENDER_EMPTY.get(), Toast.LENGTH_SHORT).show()
                    } else {
                        layoutInspectorSnapshot = snapshot
                        layoutInspectorNodes = snapshot.nodes
                        if (showOverlayOnSuccess || isLayoutInspectorAutoRefreshEnabled) {
                            isLayoutInspectorVisible = true
                        }
                    }
                }.onFailure { error ->
                    val message =
                        error.message?.takeIf { it.isNotBlank() }
                            ?: RemoteTexts.REMOTE_LAYOUT_RENDER_FAILED.get()
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                }

            controlViewModel.isTargetDeviceKeyboardVisible()
                .onSuccess { visible ->
                    isTargetKeyboardVisible = visible
                }

            isLayoutInspectorLoading = false
        }
    }

    val floatingMenuActions =
        remember(controlViewModel, settings.enableFloatingHapticFeedback, connectionViewModel) {
            FloatingMenuActions(
                controlViewModel = controlViewModel,
                captureTargetDeviceScreenshot = {
                    controlViewModel.captureTargetDeviceScreenshot()
                },
                toggleDeviceResolutionAdaptation = {
                    val display = context.resolveLocalDisplaySpec()
                    controlViewModel.getTargetDisplayInfo(refresh = true).fold(
                        onSuccess = { currentDisplayInfo ->
                            val shouldAdapt = !isDisplayAdaptedToLocalDevice(currentDisplayInfo, display)
                            controlViewModel.setTargetDisplayResolution(
                                width = display.width,
                                height = display.height,
                                densityDpi = display.densityDpi,
                                adapted = shouldAdapt,
                            ).onSuccess { displayInfo ->
                                deviceResolutionAdaptedState.value =
                                    isDisplayAdaptedToLocalDevice(displayInfo, display)
                                val message =
                                    if (shouldAdapt) {
                                        RemoteTexts.REMOTE_DEVICE_RESOLUTION_ADAPTED.get()
                                    } else {
                                        RemoteTexts.REMOTE_DEVICE_RESOLUTION_RESTORED.get()
                                    }
                                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                            }.onFailure { error ->
                                val message =
                                    error.message?.takeIf { it.isNotBlank() }
                                        ?: RemoteTexts.REMOTE_DEVICE_RESOLUTION_CHANGE_FAILED.get()
                                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                            }.map { shouldAdapt }
                        },
                        onFailure = { error ->
                            val message =
                                error.message?.takeIf { it.isNotBlank() }
                                    ?: RemoteTexts.REMOTE_DEVICE_RESOLUTION_CHANGE_FAILED.get()
                            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                            Result.failure(error)
                        },
                    )
                },
                isDeviceResolutionAdapted = { deviceResolutionAdaptedState.value },
                toggleMirrorMode = {
                    isMirrorMode = !isMirrorMode
                    val message =
                        if (isMirrorMode) {
                            RemoteTexts.REMOTE_MIRROR_MODE_ENABLED.get()
                        } else {
                            RemoteTexts.REMOTE_MIRROR_MODE_DISABLED.get()
                        }
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                },
                isMirrorMode = { isMirrorMode },
                disconnect = {
                    connectionViewModel.clearConnectStatus()
                    connectionViewModel.disconnectFromDevice()
                },
                reconnect = {
                    connectionViewModel.reconnectActiveSession()
                },
                backToApp = {
                    onBackToApp()
                },
                disableStayAwake = {
                    val result = connectionViewModel.disableStayAwake()
                    result.onSuccess {
                        Toast.makeText(context, "已关闭屏幕常亮", Toast.LENGTH_SHORT).show()
                    }.onFailure { error ->
                        Toast.makeText(context, "关闭失败：${error.message}", Toast.LENGTH_SHORT).show()
                    }
                    result
                },
                showPatternLock = {
                    showPatternLockDialog.value = true
                },
                showKeyboardInput = {
                    showKeyboardInput = true
                    keyboardRequestToken += 1
                },
                requestUploadFilePicker = {
                    if (!isSendingFile) {
                        uploadPickerRequestToken += 1
                    }
                },
                requestLayoutInspectorRender = {
                    isLayoutInspectorAutoRefreshEnabled = true
                    requestLayoutInspectorRender(showOverlayOnSuccess = true)
                },
                rotateTargetDevice = controlViewModel::rotateTargetDevice,
                hapticEnabled = settings.enableFloatingHapticFeedback,
            )
        }

    fun sendSelectedFile(uri: Uri) {
        if (isSendingFile) {
            return
        }

        scope.launch {
            isSendingFile = true

            val result = controlViewModel.sendFileToDevice(context, uri)
            result
                .onSuccess { sendResult ->
                    val message =
                        when (sendResult) {
                            is RemoteFileSendResult.FileUploaded ->
                                RemoteTexts.REMOTE_FILE_UPLOADED.get().format(sendResult.remotePath)

                            is RemoteFileSendResult.ApkInstalled ->
                                RemoteTexts.REMOTE_APK_INSTALLED.get().format(sendResult.fileName)
                        }
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                }.onFailure { error ->
                    val message = error.message?.ifBlank { null } ?: RemoteTexts.REMOTE_FILE_SEND_FAILED.get()
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                }

            isSendingFile = false
        }
    }

    return RemoteDisplayScreenRouteState(
        videoStream = videoStream,
        compatibilityFrame = compatibilityFrame,
        audioStream = audioStream,
        connectionState = connectionState,
        connectStatus = connectStatus,
        connectionProgress = connectionProgress,
        decoderResolutionRecoveryRequest = decoderResolutionRecoveryRequest,
        settings = settings,
        sessionData = resolvedSessionData,
        messageListState = messageListState,
        videoDecoderManager = videoDecoderManager,
        floatingMenuActions = floatingMenuActions,
        uploadPickerRequestToken = uploadPickerRequestToken,
        keyboardRequestToken = keyboardRequestToken,
        layoutInspectorState =
            RemoteLayoutInspectorUiState(
                isLoading = isLayoutInspectorLoading,
                isOverlayVisible = isLayoutInspectorVisible && isLayoutInspectorAutoRefreshEnabled,
                isTargetKeyboardVisible = isTargetKeyboardVisible,
                snapshot = layoutInspectorSnapshot,
                nodes = layoutInspectorNodes,
            ),
        sendSelectedFile = ::sendSelectedFile,
        refreshLayoutInspectorOverlay = {
            requestLayoutInspectorRender(showOverlayOnSuccess = false)
        },
        hideLayoutInspectorOverlay = {
            isLayoutInspectorVisible = false
            isLayoutInspectorAutoRefreshEnabled = false
            isTargetKeyboardVisible = false
        },
        showKeyboardInput = showKeyboardInput,
        onKeyboardInputVisibleChange = { showKeyboardInput = it },
        showPatternLockDialog = showPatternLockDialog,
        usePatternLockCache = usePatternLockCache,
        surfaceHolder = surfaceHolder,
        onSurfaceHolderChanged = { surfaceHolder = it },
        renderSurface = renderSurface,
        onRenderSurfaceChanged = { renderSurface = it },
        lifecycleState = lifecycleState,
        onLifecycleStateChanged = { lifecycleState = it },
        videoAspectRatio = videoAspectRatio,
        videoWidth = videoWidth,
        videoHeight = videoHeight,
        isMirrorMode = isMirrorMode,
        onVideoMetricsChanged = { width, height, aspectRatio ->
            videoWidth = width
            videoHeight = height
            videoAspectRatio = aspectRatio
        },
    )
}

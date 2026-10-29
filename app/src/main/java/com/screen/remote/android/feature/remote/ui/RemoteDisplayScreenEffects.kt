package com.screen.remote.android.feature.remote.ui

import android.content.pm.ActivityInfo
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.screen.remote.android.core.common.LogTags
import com.screen.remote.android.core.common.manager.LogManager
import com.screen.remote.android.core.common.util.ApiCompatHelper
import com.screen.remote.android.core.designsystem.component.MessageItem
import com.screen.remote.android.core.domain.model.ScreenRotationPolicy
import com.screen.remote.android.core.domain.model.getDisplayText
import com.screen.remote.android.core.domain.model.getIcon
import com.screen.remote.android.core.i18n.RemoteTexts
import com.screen.remote.android.feature.remote.input.RemoteHardwareKeyEventHandler
import com.screen.remote.android.feature.remote.input.RemoteHardwareKeyEventHost
import com.screen.remote.android.feature.remote.presentation.ConnectionViewModel
import com.screen.remote.android.feature.remote.presentation.ControlViewModel
import com.screen.remote.android.infrastructure.adb.mdns.MdnsSessionDiscoveryManager
import com.screen.remote.android.infrastructure.scrcpy.connection.ConnectionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

@Composable
internal fun RemoteDisplayScreenEffects(
    routeState: RemoteDisplayScreenRouteState,
    controlViewModel: ControlViewModel,
    connectionViewModel: ConnectionViewModel,
    scope: CoroutineScope,
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val containerSize = LocalWindowInfo.current.containerSize
    val lifecycleOwner = LocalLifecycleOwner.current
    val activity = context as? ComponentActivity
    val originalRequestedOrientation =
        remember(activity) {
            activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    val gameMode = routeState.sessionData?.config?.gameMode == true
    val gameRuntimeActive = gameMode && routeState.connectionState is ConnectionState.Connected

    DisposableEffect(activity, originalRequestedOrientation) {
        onDispose {
            activity?.requestedOrientation =
                requestedOrientationAfterRemoteSession(originalRequestedOrientation)
        }
    }

    LaunchedEffect(
        activity,
        originalRequestedOrientation,
        routeState.sessionData?.config?.screenRotationPolicy,
        configuration.orientation,
        routeState.connectionState,
        routeState.videoWidth,
        routeState.videoHeight,
    ) {
        val rotationPolicy =
            routeState.sessionData?.config?.screenRotationPolicy ?: ScreenRotationPolicy.NONE
        val remoteOrientation = remoteScreenOrientation(routeState.videoWidth, routeState.videoHeight)
        val targetOrientation =
            requestedOrientationForRotationPolicy(
                policy = rotationPolicy,
                remoteOrientation = remoteOrientation,
                originalRequestedOrientation = originalRequestedOrientation,
            )

        if (targetOrientation != null && activity?.requestedOrientation != targetOrientation) {
            activity?.requestedOrientation = targetOrientation
            LogManager.d(
                LogTags.REMOTE_DISPLAY,
                "Screen rotation policy applied: policy=${rotationPolicy.name.lowercase()}, " +
                    "remote=${routeState.videoWidth}x${routeState.videoHeight}, requestedOrientation=$targetOrientation",
            )
        }

        if (
            routeState.connectionState is ConnectionState.Connected &&
            shouldRotateTargetForLocalPolicy(
                policy = rotationPolicy,
                localOrientation = localScreenOrientation(configuration.orientation),
                remoteOrientation = remoteOrientation,
            )
        ) {
            controlViewModel.rotateTargetDevice().onFailure { error ->
                LogManager.e(
                    LogTags.REMOTE_DISPLAY,
                    "Failed to synchronize target rotation with the local device: ${error.message}",
                    error,
                )
            }
        }
    }

    DisposableEffect(gameRuntimeActive) {
        if (gameRuntimeActive) {
            LogManager.setRuntimeLoggingSuppressed(true)
            MdnsSessionDiscoveryManager.get().setGameModePaused(true)
        }
        onDispose {
            if (gameRuntimeActive) {
                LogManager.setRuntimeLoggingSuppressed(false)
                MdnsSessionDiscoveryManager.get().setGameModePaused(false)
            }
        }
    }

    LaunchedEffect(routeState.connectionState) {
        if (
            routeState.connectionState is ConnectionState.Connecting ||
            routeState.connectionState is ConnectionState.Reconnecting
        ) {
            routeState.messageListState.clear()
        }
    }

    DisposableEffect(Unit) {
        val activity = context as? ComponentActivity
        activity?.window?.let { window ->
            ApiCompatHelper.setDecorFitsSystemWindows(window, decorFitsSystemWindows = false)
            ApiCompatHelper.setFullScreen(window, true)
        }
        onDispose {
            activity?.window?.let { window ->
                ApiCompatHelper.setFullScreen(window, false)
                ApiCompatHelper.setDecorFitsSystemWindows(window, decorFitsSystemWindows = true)
            }
        }
    }

    LaunchedEffect(routeState.connectionProgress) {
        if (routeState.connectionProgress.isEmpty()) {
            routeState.messageListState.clear()
        } else {
            routeState.connectionProgress.forEach { progress ->
                val messageId = progress.step.name
                val newMessage =
                    MessageItem(
                        id = messageId,
                        icon = progress.status.getIcon(),
                        title = progress.step.getDisplayText(),
                        subtitle = progress.message,
                        error = progress.error,
                    )
                val existingMessage = routeState.messageListState.messages.find { it.id == messageId }
                if (existingMessage == null) {
                    routeState.messageListState.addMessage(newMessage)
                } else {
                    routeState.messageListState.updateMessage(messageId) { newMessage }
                }
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, event ->
                routeState.onLifecycleStateChanged(event)
                if (event == Lifecycle.Event.ON_RESUME) {
                    scope.launch {
                        runCatching { controlViewModel.wakeUpScreen() }
                    }
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val isALandscape = containerSize.width > containerSize.height
    LaunchedEffect(containerSize, routeState.videoWidth, routeState.videoHeight) {
        if (routeState.videoWidth > 0 && routeState.videoHeight > 0) {
            val aspectRatio = routeState.videoWidth.toFloat() / routeState.videoHeight.toFloat()
            routeState.onVideoMetricsChanged(routeState.videoWidth, routeState.videoHeight, aspectRatio)

            val isBLandscape = routeState.videoWidth > routeState.videoHeight
            val containerAspectRatio =
                if (containerSize.height > 0) {
                    containerSize.width.toFloat() / containerSize.height.toFloat()
                } else {
                    aspectRatio
                }
            val matchHeightFirst = aspectRatio < containerAspectRatio

            LogManager.d(
                LogTags.REMOTE_DISPLAY,
                "🔄 ${RemoteTexts.REMOTE_SCREEN_ROTATION_A.english}: A${
                    if (isALandscape) {
                        RemoteTexts.REMOTE_LANDSCAPE.english
                    } else {
                        RemoteTexts.REMOTE_PORTRAIT.english
                    }
                }, B${
                    if (isBLandscape) {
                        RemoteTexts.REMOTE_LANDSCAPE.english
                    } else {
                        RemoteTexts.REMOTE_PORTRAIT.english
                    }
                }, ${RemoteTexts.REMOTE_ASPECT_RATIO.english}=$aspectRatio, ${RemoteTexts.REMOTE_SCALE_STRATEGY.english}: ${
                    if (matchHeightFirst) {
                        RemoteTexts.REMOTE_FILL_HEIGHT.english
                    } else {
                        RemoteTexts.REMOTE_FILL_WIDTH.english
                    }
                }",
            )
        }
    }

    BackHandler(
        enabled = shouldInterceptRemoteBack(routeState.connectionState, routeState.connectStatus),
    ) {
        LogManager.d(
            LogTags.REMOTE_DISPLAY,
            "The return key is triggered, current status: ${routeState.connectionState}"
        )
        if (shouldCancelConnectionOnBack(routeState.connectionState, routeState.connectStatus)) {
            LogManager.d(LogTags.REMOTE_DISPLAY, "Connecting/reconnecting, canceling connection")
            connectionViewModel.cancelConnect()
        } else when (routeState.connectionState) {
            is ConnectionState.Connected -> {
                scope.launch {
                    val result = controlViewModel.sendKeyEvent(4)
                    if (result.isFailure) {
                        LogManager.e(
                            LogTags.REMOTE_DISPLAY,
                            "Failed to send return key: ${result.exceptionOrNull()?.message}",
                        )
                    } else {
                        LogManager.d(LogTags.REMOTE_DISPLAY, "Return key sent successfully")
                    }
                }
            }

            else -> Unit
        }
    }

    val hardwareKeyEvents = remember { Channel<HardwareKeyEventData>(Channel.UNLIMITED) }
    LaunchedEffect(hardwareKeyEvents, controlViewModel) {
        for (event in hardwareKeyEvents) {
            controlViewModel.sendKeyEvent(
                keyCode = event.keyCode,
                action = event.action,
                metaState = event.metaState,
                repeat = event.repeat,
            ).onFailure { error ->
                LogManager.e(
                    LogTags.REMOTE_DISPLAY,
                    "Failed to forward hardware volume key: keyCode=${event.keyCode} action=${event.action}: ${error.message}",
                    error,
                )
            }
        }
    }

    val hardwareKeyEventHost = context as? RemoteHardwareKeyEventHost
    DisposableEffect(hardwareKeyEventHost, routeState.connectionState) {
        val captureVolumeKeys = routeState.connectionState is ConnectionState.Connected
        val handler =
            if (captureVolumeKeys) {
                var volumePressCount = 0
                var passCurrentPressToLocal = false

                RemoteHardwareKeyEventHandler { event ->
                    val remoteKeyCode =
                        when (event.keyCode) {
                            KeyEvent.KEYCODE_VOLUME_UP -> KeyEvent.KEYCODE_VOLUME_UP
                            KeyEvent.KEYCODE_VOLUME_DOWN -> KeyEvent.KEYCODE_VOLUME_DOWN
                            else -> return@RemoteHardwareKeyEventHandler false
                        }
                    val action = event.action
                    val metaState = event.metaState
                    val repeatCount = event.repeatCount
                    val passThroughToLocal =
                        when (action) {
                            KeyEvent.ACTION_DOWN -> {
                                if (repeatCount == 0) {
                                    volumePressCount += 1
                                    passCurrentPressToLocal = volumePressCount % 2 == 0
                                }
                                passCurrentPressToLocal
                            }

                            KeyEvent.ACTION_UP -> passCurrentPressToLocal
                            else -> false
                        }

                    hardwareKeyEvents.trySend(
                        HardwareKeyEventData(
                            keyCode = remoteKeyCode,
                            action = action,
                            metaState = metaState,
                            repeat = repeatCount,
                        ),
                    )
                    if (action == KeyEvent.ACTION_UP) {
                        passCurrentPressToLocal = false
                    }
                    !passThroughToLocal
                }
            } else {
                null
            }
        hardwareKeyEventHost?.setRemoteHardwareKeyEventHandler(handler)
        onDispose {
            hardwareKeyEventHost?.setRemoteHardwareKeyEventHandler(null)
        }
    }
}

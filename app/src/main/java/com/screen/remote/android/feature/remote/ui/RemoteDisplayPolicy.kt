package com.screen.remote.android.feature.remote.ui

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import com.screen.remote.android.core.common.util.LocalDisplaySpec
import com.screen.remote.android.core.domain.model.ScreenRotationPolicy
import com.screen.remote.android.feature.remote.presentation.ConnectStatus
import com.screen.remote.android.infrastructure.adb.connection.AdbDisplayInfo
import com.screen.remote.android.infrastructure.scrcpy.connection.ConnectionState

internal enum class RemoteScreenOrientation {
    PORTRAIT,
    LANDSCAPE,
}

internal fun isDisplayAdaptedToLocalDevice(
    target: AdbDisplayInfo,
    local: LocalDisplaySpec,
): Boolean =
    target.currentWidth == local.width &&
        target.currentHeight == local.height &&
        target.currentDensityDpi == local.densityDpi

internal fun remoteScreenOrientation(
    width: Int,
    height: Int,
): RemoteScreenOrientation? =
    when {
        width <= 0 || height <= 0 || width == height -> null
        width > height -> RemoteScreenOrientation.LANDSCAPE
        else -> RemoteScreenOrientation.PORTRAIT
    }

internal fun requestedOrientationForRemoteScreen(orientation: RemoteScreenOrientation?): Int? =
    when (orientation) {
        RemoteScreenOrientation.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        RemoteScreenOrientation.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        null -> null
    }

internal fun requestedOrientationForRotationPolicy(
    policy: ScreenRotationPolicy,
    remoteOrientation: RemoteScreenOrientation?,
    originalRequestedOrientation: Int,
): Int? =
    when (policy) {
        ScreenRotationPolicy.NONE -> originalRequestedOrientation
        ScreenRotationPolicy.LOCAL -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        ScreenRotationPolicy.TARGET -> requestedOrientationForRemoteScreen(remoteOrientation)
    }

internal fun localScreenOrientation(configurationOrientation: Int): RemoteScreenOrientation? =
    when (configurationOrientation) {
        Configuration.ORIENTATION_LANDSCAPE -> RemoteScreenOrientation.LANDSCAPE
        Configuration.ORIENTATION_PORTRAIT -> RemoteScreenOrientation.PORTRAIT
        else -> null
    }

internal fun shouldRotateTargetForLocalPolicy(
    policy: ScreenRotationPolicy,
    localOrientation: RemoteScreenOrientation?,
    remoteOrientation: RemoteScreenOrientation?,
): Boolean =
    policy == ScreenRotationPolicy.LOCAL &&
        localOrientation != null &&
        remoteOrientation != null &&
        localOrientation != remoteOrientation

internal fun requestedOrientationAfterRemoteSession(originalRequestedOrientation: Int): Int =
    if (originalRequestedOrientation == ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED) {
        ActivityInfo.SCREEN_ORIENTATION_USER
    } else {
        originalRequestedOrientation
    }

internal fun shouldCancelConnectionOnBack(
    connectionState: ConnectionState,
    connectStatus: ConnectStatus,
): Boolean =
    connectionState !is ConnectionState.Connected &&
        (connectionState is ConnectionState.Connecting ||
            connectionState is ConnectionState.Reconnecting ||
            connectStatus is ConnectStatus.Connecting)

internal fun shouldInterceptRemoteBack(
    connectionState: ConnectionState,
    connectStatus: ConnectStatus,
): Boolean =
    connectionState is ConnectionState.Connected || shouldCancelConnectionOnBack(connectionState, connectStatus)

internal fun connectionStateForRemoteOverlay(
    connectionState: ConnectionState,
    compatibilityMode: Boolean,
    compatibilityFrameAvailable: Boolean,
): ConnectionState =
    if (
        compatibilityMode &&
        !compatibilityFrameAvailable &&
        connectionState is ConnectionState.Connected
    ) {
        ConnectionState.Connecting
    } else {
        connectionState
    }

internal fun shouldShowFloatingMenu(
    videoAvailable: Boolean,
    showFloatingBall: Boolean?,
): Boolean = videoAvailable && showFloatingBall == true

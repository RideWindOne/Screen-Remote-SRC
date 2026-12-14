package com.screen.remote.android.feature.remote.ui

import android.annotation.SuppressLint
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.screen.remote.android.core.data.datastore.PreferencesManager
import com.screen.remote.android.core.data.repository.SessionRepository
import com.screen.remote.android.feature.remote.presentation.ConnectionViewModel
import com.screen.remote.android.feature.remote.presentation.ControlViewModel
import com.screen.remote.android.feature.session.viewmodel.MainViewModel
import com.screen.remote.android.feature.settings.viewmodel.SettingsViewModel
import com.screen.remote.android.infrastructure.adb.connection.AdbConnectionManager

@SuppressLint("ClickableViewAccessibility", "ConfigurationScreenWidthHeight")
@Composable
fun RemoteDisplayScreen(
    sessionId: String,
    mainViewModel: MainViewModel,
    onClose: () -> Unit,
    onBackToApp: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val sessionRepository = remember { SessionRepository(context) }
    val appContext = context.applicationContext
    val adbConnectionManager = remember(appContext) { AdbConnectionManager.getInstance(appContext) }
    val preferencesManager = remember { PreferencesManager(context) }

    val scrcpyClient = mainViewModel.scrcpyClient
    val connectionViewModel = mainViewModel.connectionViewModel
    val controlViewModel: ControlViewModel =
        viewModel(
            factory = ControlViewModel.provideFactory(scrcpyClient, adbConnectionManager),
        )
    val settingsViewModel: SettingsViewModel =
        viewModel(
            factory = SettingsViewModel.provideFactory(preferencesManager),
        )

    val routeState =
        rememberRemoteDisplayScreenRouteState(
            context = context,
            sessionId = sessionId,
            sessionRepository = sessionRepository,
            controlViewModel = controlViewModel,
            connectionViewModel = connectionViewModel,
            settingsViewModel = settingsViewModel,
            onBackToApp = onBackToApp,
        )

    RemoteDisplayScreenEffects(
        routeState = routeState,
        controlViewModel = controlViewModel,
        connectionViewModel = connectionViewModel,
        scope = scope,
    )

    RemoteDisplayScreenContent(
        sessionId = sessionId,
        routeState = routeState,
        controlViewModel = controlViewModel,
        connectionViewModel = connectionViewModel,
        onClose = onClose,
    )
}

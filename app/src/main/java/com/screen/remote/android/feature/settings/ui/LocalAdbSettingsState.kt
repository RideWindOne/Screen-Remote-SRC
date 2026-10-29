package com.screen.remote.android.feature.settings.ui

import androidx.compose.runtime.MutableState
import com.screen.remote.android.core.domain.model.AppSettings
import com.screen.remote.android.feature.session.viewmodel.MainViewModel
import com.screen.remote.android.infrastructure.adb.local.LocalAdbManager

internal class LocalAdbSettingsState(
    val isAdbUsbEnabled: MutableState<Boolean>,
    val isAdbWifiEnabled: MutableState<Boolean>,
    val hasPermission: MutableState<Boolean>,
    val isAdbAuthTimeoutDisabled: MutableState<Boolean>,
    val isIgnoringBattery: MutableState<Boolean>,
    val isDevSettingsEnabled: MutableState<Boolean>,
    val isRootAvailable: MutableState<Boolean>,
    val isAccessibilityEnabled: MutableState<Boolean>,
    val fixedPortText: MutableState<String>,
    val isGrantingPermission: MutableState<Boolean>,
    val isActivatingAccessibility: MutableState<Boolean>,
    val isFixingPort: MutableState<Boolean>,
    val detectedPort: MutableState<Int?>,
    val isDetectingPort: MutableState<Boolean>,
    val settings: AppSettings,
    val viewModel: MainViewModel,
    val localAdbManager: LocalAdbManager,
    val onDetectPort: () -> Unit,
    val onApplyFixedPort: () -> Unit,
)

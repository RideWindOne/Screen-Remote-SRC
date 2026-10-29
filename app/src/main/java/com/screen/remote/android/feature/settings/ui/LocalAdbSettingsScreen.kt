package com.screen.remote.android.feature.settings.ui

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.screen.remote.android.core.common.AppDimens
import com.screen.remote.android.core.common.constants.AppTextSizes
import com.screen.remote.android.core.common.constants.IosDesignTokens
import com.screen.remote.android.core.data.repository.LOCAL_DEVICE_ID
import com.screen.remote.android.core.designsystem.component.DialogPage
import com.screen.remote.android.core.designsystem.component.HelpIcon
import com.screen.remote.android.core.designsystem.component.IOSSwitch
import com.screen.remote.android.core.designsystem.component.SectionTitle
import com.screen.remote.android.core.designsystem.theme.ScreenRemoteMiuixTheme
import com.screen.remote.android.core.i18n.SettingsTexts
import com.screen.remote.android.feature.session.viewmodel.MainViewModel
import com.screen.remote.android.infrastructure.accessibility.AdbAuthAccessibilityService
import com.screen.remote.android.infrastructure.adb.local.LocalAdbManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun LocalAdbSettingsScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
) {
    val settings by viewModel.settings.collectAsState()
    val sessions by viewModel.sessionRepository.sessionDataFlow.collectAsState(initial = emptyList())
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val localAdbManager = remember { LocalAdbManager.getInstance(context) }

    val isAdbUsbEnabledState = remember { mutableStateOf(false) }
    var isAdbUsbEnabled by isAdbUsbEnabledState
    val isAdbWifiEnabledState = remember { mutableStateOf(false) }
    var isAdbWifiEnabled by isAdbWifiEnabledState
    val hasPermissionState = remember { mutableStateOf(false) }
    var hasPermission by hasPermissionState
    val isAdbAuthTimeoutDisabledState = remember { mutableStateOf(false) }
    var isAdbAuthTimeoutDisabled by isAdbAuthTimeoutDisabledState
    val isIgnoringBatteryState = remember { mutableStateOf(localAdbManager.isIgnoringBatteryOptimizations()) }
    var isIgnoringBattery by isIgnoringBatteryState
    val isDevSettingsEnabledState = remember { mutableStateOf(true) }
    var isDevSettingsEnabled by isDevSettingsEnabledState
    val isRootAvailableState = remember { mutableStateOf(false) }
    var isRootAvailable by isRootAvailableState
    val isAccessibilityEnabledState = remember { mutableStateOf(false) }
    var isAccessibilityEnabled by isAccessibilityEnabledState
    val fixedPortTextState = remember(settings.localAdbFixedPort) { mutableStateOf(settings.localAdbFixedPort.toString()) }
    var fixedPortText by fixedPortTextState
    val isGrantingPermissionState = remember { mutableStateOf(false) }
    var isGrantingPermission by isGrantingPermissionState
    val isActivatingAccessibilityState = remember { mutableStateOf(false) }
    var isActivatingAccessibility by isActivatingAccessibilityState
    val isFixingPortState = remember { mutableStateOf(false) }
    var isFixingPort by isFixingPortState
    val detectedPortState = remember { mutableStateOf<Int?>(null) }
    var detectedPort by detectedPortState
    val isDetectingPortState = remember { mutableStateOf(false) }
    var isDetectingPort by isDetectingPortState
    var redirectJob by remember { mutableStateOf<Job?>(null) }
    var detectPortJob by remember { mutableStateOf<Job?>(null) }

    // Sync in-memory accessibility enabled gate with user settings
    DisposableEffect(settings.localAdbAutoConfirmAuth) {
        AdbAuthAccessibilityService.isAutoConfirmEnabled = settings.localAdbAutoConfirmAuth
        onDispose {}
    }

    fun detectPort() {
        detectPortJob?.cancel()
        detectPortJob = scope.launch {
            isDetectingPort = true
            val targetPort = fixedPortText.toIntOrNull()?.takeIf { it in 1024..65535 } ?: settings.localAdbFixedPort
            val port = localAdbManager.detectActiveAdbPort(targetFixedPort = targetPort)
            detectedPort = port
            if (port != null) {
                viewModel.syncLocalDevicePort(port)
                if (!settings.localAdbListenWifiState) {
                    localAdbManager.disarmWifiListener()
                }
            } else if (settings.localAdbAutoConfigure || settings.localAdbListenWifiState) {
                localAdbManager.armWifiListenerIfNeeded(targetFixedPort = targetPort)
            }
            isDetectingPort = false
        }
    }

    fun refreshStatus() {
        scope.launch(Dispatchers.IO) {
            val usb = localAdbManager.isAdbUsbEnabled()
            val wifi = localAdbManager.isAdbWifiEnabled()
            val perm = localAdbManager.hasWriteSecureSettingsPermission()
            val batt = localAdbManager.isIgnoringBatteryOptimizations()
            val timeout = localAdbManager.isAdbAuthTimeoutDisabled()
            val devSettings = localAdbManager.isDevelopmentSettingsEnabled()
            val root = localAdbManager.isRootAvailable()
            val a11y = AdbAuthAccessibilityService.isServiceEnabled(context)
            withContext(Dispatchers.Main) {
                isAdbUsbEnabled = usb
                isAdbWifiEnabled = wifi
                hasPermission = perm
                isIgnoringBattery = batt
                isAdbAuthTimeoutDisabled = timeout
                isDevSettingsEnabled = devSettings
                isRootAvailable = root
                isAccessibilityEnabled = a11y

                // 自检回滚：若系统层服务已被关闭或权限失效，自动将 App 记录的开启状态关闭，绝不显示假阳性
                if (!a11y && settings.localAdbAutoConfirmAuth) {
                    viewModel.updateSettings(settings.copy(localAdbAutoConfirmAuth = false))
                }
                if (!root && settings.localAdbUseRoot) {
                    viewModel.updateSettings(settings.copy(localAdbUseRoot = false))
                }

                detectPort()
            }
        }
    }

    fun applyFixedPort() {
        if (isFixingPort || isDetectingPort) return
        val targetFixedPort = fixedPortText.toIntOrNull()
        if (targetFixedPort == null || targetFixedPort !in 1024..65535) {
            Toast.makeText(
                context,
                SettingsTexts.LOCAL_ADB_PORT_INVALID.get(),
                Toast.LENGTH_SHORT,
            ).show()
            return
        }
        val port = detectedPort
        if (port == null) {
            Toast.makeText(
                context,
                SettingsTexts.LOCAL_ADB_PORT_NOT_DETECTED_PROMPT.get(),
                Toast.LENGTH_SHORT,
            ).show()
            detectPort()
            return
        }
        viewModel.updateSettings(settings.copy(localAdbFixedPort = targetFixedPort))
        isFixingPort = true
        scope.launch(Dispatchers.IO) {
            val result = localAdbManager.fixAdbPort(
                activePort = port,
                targetFixedPort = targetFixedPort,
                useRoot = settings.localAdbUseRoot,
            )
            val wifi = localAdbManager.isAdbWifiEnabled()
            val perm = localAdbManager.hasWriteSecureSettingsPermission()
            val batt = localAdbManager.isIgnoringBatteryOptimizations()
            val devSettings = localAdbManager.isDevelopmentSettingsEnabled()
            withContext(Dispatchers.Main) {
                isFixingPort = false
                isAdbWifiEnabled = wifi
                hasPermission = perm
                isIgnoringBattery = batt
                isDevSettingsEnabled = devSettings
                if (result.isSuccess) {
                    viewModel.syncLocalDevicePort(targetFixedPort)
                }
                Toast.makeText(
                    context,
                    if (result.isSuccess) {
                        SettingsTexts.LOCAL_ADB_APPLY_PORT_SUCCESS.get()
                    } else {
                        SettingsTexts.LOCAL_ADB_APPLY_PORT_FAILED.format(result.exceptionOrNull()?.message ?: "")
                    },
                    Toast.LENGTH_SHORT,
                ).show()
                detectPort()
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    refreshStatus()
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            redirectJob?.cancel()
            detectPortJob?.cancel()
            if (!settings.localAdbListenWifiState) {
                localAdbManager.disarmWifiListener()
            }
        }
    }

    ScreenRemoteMiuixTheme(themeMode = settings.themeMode) {
        DialogPage(
            title = SettingsTexts.LOCAL_ADB_TITLE.get(),
            onDismiss = onBack,
            showBackButton = true,
            enableScroll = true,
            scrollContentTopPadding = IosDesignTokens.dialogCompactHeaderSpacerHeight,
            scrollContentBottomPadding = IosDesignTokens.dialogCompactBottomSpacerHeight,
        ) {

            val stateHolder = remember(
                isAdbUsbEnabledState, isAdbWifiEnabledState, hasPermissionState,
                isAdbAuthTimeoutDisabledState, isIgnoringBatteryState, isDevSettingsEnabledState,
                isRootAvailableState, isAccessibilityEnabledState, fixedPortTextState,
                isGrantingPermissionState, isActivatingAccessibilityState, isFixingPortState,
                detectedPortState, isDetectingPortState, settings, viewModel, localAdbManager
            ) {
                LocalAdbSettingsState(
                    isAdbUsbEnabled = isAdbUsbEnabledState,
                    isAdbWifiEnabled = isAdbWifiEnabledState,
                    hasPermission = hasPermissionState,
                    isAdbAuthTimeoutDisabled = isAdbAuthTimeoutDisabledState,
                    isIgnoringBattery = isIgnoringBatteryState,
                    isDevSettingsEnabled = isDevSettingsEnabledState,
                    isRootAvailable = isRootAvailableState,
                    isAccessibilityEnabled = isAccessibilityEnabledState,
                    fixedPortText = fixedPortTextState,
                    isGrantingPermission = isGrantingPermissionState,
                    isActivatingAccessibility = isActivatingAccessibilityState,
                    isFixingPort = isFixingPortState,
                    detectedPort = detectedPortState,
                    isDetectingPort = isDetectingPortState,
                    settings = settings,
                    viewModel = viewModel,
                    localAdbManager = localAdbManager,
                    onDetectPort = ::detectPort,
                    onApplyFixedPort = ::applyFixedPort,
                )
            }

            LocalAdbStatusSection(stateHolder)
            LocalAdbPortSection(stateHolder)
            LocalAdbAdvancedSections(stateHolder)
        }
    }
}

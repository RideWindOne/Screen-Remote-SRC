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

    var isAdbUsbEnabled by remember { mutableStateOf(false) }
    var isAdbWifiEnabled by remember { mutableStateOf(false) }
    var hasPermission by remember { mutableStateOf(false) }
    var isAdbAuthTimeoutDisabled by remember { mutableStateOf(false) }
    var isIgnoringBattery by remember { mutableStateOf(localAdbManager.isIgnoringBatteryOptimizations()) }
    var isDevSettingsEnabled by remember { mutableStateOf(true) }
    var isRootAvailable by remember { mutableStateOf(false) }
    var isAccessibilityEnabled by remember { mutableStateOf(false) }
    var fixedPortText by remember(settings.localAdbFixedPort) { mutableStateOf(settings.localAdbFixedPort.toString()) }
    var isGrantingPermission by remember { mutableStateOf(false) }
    var isActivatingAccessibility by remember { mutableStateOf(false) }
    var isFixingPort by remember { mutableStateOf(false) }
    var detectedPort by remember { mutableStateOf<Int?>(null) }
    var isDetectingPort by remember { mutableStateOf(false) }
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
            LocalAdbCard(title = SettingsTexts.LOCAL_ADB_STATUS_SECTION.get()) {
                // Developer Options Switch
                LocalAdbActionSwitch(
                    title = SettingsTexts.LOCAL_ADB_DEV_SETTINGS.get(),
                    checked = isDevSettingsEnabled,
                    helpText = SettingsTexts.LOCAL_ADB_DEV_SETTINGS_HELP.get(),
                    actionText = SettingsTexts.LOCAL_ADB_CONFIGURE.get(),
                    onActionClick = {
                        localAdbManager.openDevelopmentSettings(context)
                    },
                    onCheckedChange = { targetState ->
                        if (!hasPermission && !isRootAvailable) {
                            Toast.makeText(
                                context,
                                SettingsTexts.LOCAL_ADB_MISSING_PERMISSION.get(),
                                Toast.LENGTH_SHORT,
                            ).show()
                            isDevSettingsEnabled = false
                            viewModel.updateSettings(settings.copy(localAdbDevSettingsEnabled = false))
                        } else {
                            scope.launch(Dispatchers.IO) {
                                val result = localAdbManager.setDevelopmentSettingsEnabled(targetState)
                                val verified = localAdbManager.isDevelopmentSettingsEnabled()
                                withContext(Dispatchers.Main) {
                                    isDevSettingsEnabled = verified
                                    viewModel.updateSettings(settings.copy(localAdbDevSettingsEnabled = verified))
                                    if (!result.isSuccess || verified != targetState) {
                                        Toast.makeText(
                                            context,
                                            SettingsTexts.LOCAL_ADB_TOGGLE_FAILED.format(result.exceptionOrNull()?.message ?: ""),
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                                }
                            }
                        }
                    },
                )

                LocalAdbDivider()

                // USB Debugging Switch
                LocalAdbActionSwitch(
                    title = SettingsTexts.LOCAL_ADB_USB_DEBUG.get(),
                    checked = isAdbUsbEnabled,
                    helpText = SettingsTexts.LOCAL_ADB_USB_DEBUG_HELP.get(),
                    actionText = SettingsTexts.LOCAL_ADB_CONFIGURE.get(),
                    onActionClick = {
                        localAdbManager.openDevelopmentSettings(context)
                    },
                    onCheckedChange = { targetState ->
                        if (!hasPermission && !isRootAvailable) {
                            Toast.makeText(
                                context,
                                SettingsTexts.LOCAL_ADB_MISSING_PERMISSION.get(),
                                Toast.LENGTH_SHORT,
                            ).show()
                            isAdbUsbEnabled = false
                            viewModel.updateSettings(settings.copy(localAdbUsbDebugEnabled = false))
                        } else {
                            scope.launch(Dispatchers.IO) {
                                val result = localAdbManager.setAdbUsbEnabled(targetState)
                                val verified = localAdbManager.isAdbUsbEnabled()
                                withContext(Dispatchers.Main) {
                                    isAdbUsbEnabled = verified
                                    viewModel.updateSettings(settings.copy(localAdbUsbDebugEnabled = verified))
                                    if (!result.isSuccess || verified != targetState) {
                                        Toast.makeText(
                                            context,
                                            SettingsTexts.LOCAL_ADB_TOGGLE_FAILED.format(result.exceptionOrNull()?.message ?: ""),
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                                }
                            }
                        }
                    },
                )

                LocalAdbDivider()

                LocalAdbActionSwitch(
                    title = SettingsTexts.LOCAL_ADB_WIFI_DEBUG.get(),
                    checked = isAdbWifiEnabled,
                    helpText = SettingsTexts.LOCAL_ADB_WIFI_DEBUG_HELP.get(),
                    actionText = SettingsTexts.LOCAL_ADB_CONFIGURE.get(),
                    onActionClick = {
                        localAdbManager.openWirelessDebuggingSettings(context)
                    },
                    onCheckedChange = { targetState ->
                        if (!hasPermission && !isRootAvailable) {
                            if (targetState) {
                                redirectJob?.cancel()
                                Toast.makeText(
                                    context,
                                    SettingsTexts.LOCAL_ADB_MISSING_PERMISSION_REDIRECT.get(),
                                    Toast.LENGTH_SHORT,
                                ).show()
                                redirectJob = scope.launch {
                                    delay(2000L)
                                    localAdbManager.openWirelessDebuggingSettings(context)
                                }
                            } else {
                                Toast.makeText(
                                    context,
                                    SettingsTexts.LOCAL_ADB_MISSING_PERMISSION.get(),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                            isAdbWifiEnabled = false
                            viewModel.updateSettings(settings.copy(localAdbWifiDebugEnabled = false))
                        } else {
                            scope.launch(Dispatchers.IO) {
                                val result = localAdbManager.setAdbWifiEnabled(targetState)
                                val verified = localAdbManager.isAdbWifiEnabled()
                                withContext(Dispatchers.Main) {
                                    isAdbWifiEnabled = verified
                                    viewModel.updateSettings(settings.copy(localAdbWifiDebugEnabled = verified))
                                    if (verified) {
                                        detectPort()
                                    }
                                    if (!result.isSuccess || verified != targetState) {
                                        Toast.makeText(
                                            context,
                                            SettingsTexts.LOCAL_ADB_TOGGLE_FAILED.format(result.exceptionOrNull()?.message ?: ""),
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                                }
                            }
                        }
                    },
                )

                LocalAdbDivider()

                // One-click grant permissions row
                BasicComponent(
                    modifier = Modifier.height(AppDimens.listItemHeight),
                    insideMargin = PaddingValues(horizontal = IosDesignTokens.standardHorizontalPadding),
                    enabled = !hasPermission && !isGrantingPermission && !isDetectingPort,
                    onClick = {
                        if (hasPermission) return@BasicComponent
                        val port = detectedPort
                        if (port == null) {
                            Toast.makeText(
                                context,
                                SettingsTexts.LOCAL_ADB_PORT_NOT_DETECTED_PROMPT.get(),
                                Toast.LENGTH_SHORT,
                            ).show()
                            detectPort()
                            return@BasicComponent
                        }
                        isGrantingPermission = true
                        scope.launch(Dispatchers.IO) {
                            val result = localAdbManager.grantSecureSettingsPermission(
                                activePort = port,
                                enableAccessibility = settings.localAdbAutoConfirmAuth,
                            )
                            val wifi = localAdbManager.isAdbWifiEnabled()
                            val perm = localAdbManager.hasWriteSecureSettingsPermission()
                            val batt = localAdbManager.isIgnoringBatteryOptimizations()
                            val devSettings = localAdbManager.isDevelopmentSettingsEnabled()
                            withContext(Dispatchers.Main) {
                                isGrantingPermission = false
                                isAdbWifiEnabled = wifi
                                hasPermission = perm
                                isIgnoringBattery = batt
                                isDevSettingsEnabled = devSettings
                                Toast.makeText(
                                    context,
                                    if (result.isSuccess) {
                                        SettingsTexts.LOCAL_ADB_GRANT_SUCCESS.get()
                                    } else {
                                        SettingsTexts.LOCAL_ADB_GRANT_FAILED.format(result.exceptionOrNull()?.message ?: "")
                                    },
                                    Toast.LENGTH_SHORT,
                                ).show()
                                detectPort()
                            }
                        }
                    },
                    endActions = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (!hasPermission && !isGrantingPermission) {
                                Text(
                                    text = SettingsTexts.LOCAL_ADB_ONE_CLICK_ACTIVATE.get(),
                                    fontSize = AppTextSizes.caption,
                                    fontWeight = FontWeight.Medium,
                                    color = MiuixTheme.colorScheme.primary,
                                    modifier = Modifier.padding(vertical = 4.dp, horizontal = 2.dp),
                                )
                            }
                            if (isGrantingPermission) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MiuixTheme.colorScheme.primary,
                                )
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (hasPermission) Color(0xFF00C853).copy(alpha = 0.15f) else Color(0xFFFF9800).copy(alpha = 0.15f),
                                ) {
                                    Text(
                                        text = if (hasPermission) {
                                            SettingsTexts.LOCAL_ADB_PERMISSION_GRANTED.get()
                                        } else {
                                            SettingsTexts.LOCAL_ADB_PERMISSION_DENIED.get()
                                        },
                                        color = if (hasPermission) Color(0xFF00C853) else Color(0xFFFF9800),
                                        fontSize = AppTextSizes.caption,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                    },
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(IosDesignTokens.compactInlineSpacing),
                        ) {
                            Text(
                                text = SettingsTexts.LOCAL_ADB_ONE_CLICK_GRANT.get(),
                                fontSize = AppTextSizes.body,
                                fontWeight = FontWeight.Normal,
                                color = MiuixTheme.colorScheme.onBackground,
                            )
                            HelpIcon(helpText = SettingsTexts.LOCAL_ADB_ONE_CLICK_GRANT_HELP.get())
                        }
                    }
                }
            }

            LocalAdbCard(title = SettingsTexts.LOCAL_ADB_PORT_SECTION.get()) {
                // Active Port detection display row
                BasicComponent(
                    modifier = Modifier.height(AppDimens.listItemHeight),
                    insideMargin = PaddingValues(horizontal = IosDesignTokens.standardHorizontalPadding),
                    onClick = {
                        if (!isDetectingPort) {
                            detectPort()
                        }
                    },
                    endActions = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (isDetectingPort) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = MiuixTheme.colorScheme.primary,
                                )
                            }
                            val (statusText, statusColor) = when {
                                isDetectingPort -> Pair(
                                    SettingsTexts.LOCAL_ADB_PORT_DETECTING.get(),
                                    MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                                detectedPort != null -> {
                                    val text = if (detectedPort == settings.localAdbFixedPort) {
                                        SettingsTexts.LOCAL_ADB_PORT_READY.format(detectedPort!!)
                                    } else {
                                        SettingsTexts.LOCAL_ADB_PORT_DETECTED.format(detectedPort!!)
                                    }
                                    Pair(text, Color(0xFF00C853))
                                }
                                else -> Pair(
                                    SettingsTexts.LOCAL_ADB_PORT_NOT_DETECTED.get(),
                                    Color(0xFFFF9800),
                                )
                            }
                            Text(
                                text = statusText,
                                fontSize = AppTextSizes.caption,
                                color = statusColor,
                            )
                        }
                    },
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(IosDesignTokens.compactInlineSpacing),
                    ) {
                        Text(
                            text = SettingsTexts.LOCAL_ADB_ACTIVE_PORT.get(),
                            fontSize = AppTextSizes.body,
                            fontWeight = FontWeight.Normal,
                            color = MiuixTheme.colorScheme.onBackground,
                        )
                        HelpIcon(helpText = SettingsTexts.LOCAL_ADB_ACTIVE_PORT_HELP.get())
                    }
                }

                LocalAdbDivider()

                BasicComponent(
                    modifier = Modifier.height(AppDimens.listItemHeight),
                    insideMargin = PaddingValues(horizontal = IosDesignTokens.standardHorizontalPadding),
                    endActions = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            BasicTextField(
                                value = fixedPortText,
                                onValueChange = { fixedPortText = it },
                                textStyle =
                                    TextStyle(
                                        fontSize = AppTextSizes.body,
                                        color = MiuixTheme.colorScheme.onBackground,
                                        textAlign = TextAlign.End,
                                    ),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.widthIn(min = 60.dp, max = 100.dp),
                                decorationBox = { innerTextField ->
                                    Box(contentAlignment = Alignment.CenterEnd) {
                                        if (fixedPortText.isEmpty()) {
                                            Text(
                                                text = "5555",
                                                fontSize = AppTextSizes.body,
                                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                            )
                                        }
                                        innerTextField()
                                    }
                                },
                            )
                            if (isFixingPort) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MiuixTheme.colorScheme.primary,
                                )
                            } else {
                                IconButton(
                                    onClick = { applyFixedPort() },
                                    modifier = Modifier.size(28.dp),
                                    enabled = !isDetectingPort && fixedPortText.isNotBlank(),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = SettingsTexts.LOCAL_ADB_APPLY_PORT.get(),
                                        tint =
                                            if (!isDetectingPort && fixedPortText.isNotBlank()) {
                                                MiuixTheme.colorScheme.primary
                                            } else {
                                                MiuixTheme.colorScheme.onSurfaceVariantSummary
                                            },
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    },
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(IosDesignTokens.compactInlineSpacing),
                    ) {
                        Text(
                            text = SettingsTexts.LOCAL_ADB_TARGET_FIXED_PORT.get(),
                            fontSize = AppTextSizes.body,
                            fontWeight = FontWeight.Normal,
                            color = MiuixTheme.colorScheme.onBackground,
                        )
                        HelpIcon(helpText = SettingsTexts.LOCAL_ADB_TARGET_FIXED_PORT_HELP.get())
                    }
                }

                LocalAdbDivider()

                // WiFi state auto-configure switch
                LocalAdbActionSwitch(
                    title = SettingsTexts.LOCAL_ADB_AUTO_CONFIGURE.get(),
                    checked = settings.localAdbAutoConfigure,
                    helpText = SettingsTexts.LOCAL_ADB_AUTO_CONFIGURE_HELP.get(),
                    onCheckedChange = { isEnabled ->
                        viewModel.updateSettings(settings.copy(localAdbAutoConfigure = isEnabled))
                        if (isEnabled) {
                            if (detectedPort == null) {
                                val targetPort = fixedPortText.toIntOrNull()?.takeIf { it in 1024..65535 } ?: settings.localAdbFixedPort
                                localAdbManager.armWifiListenerIfNeeded(targetFixedPort = targetPort)
                            }
                        } else if (!settings.localAdbListenWifiState) {
                            localAdbManager.disarmWifiListener()
                        }
                    },
                )

                LocalAdbDivider()

                // WiFi state listener switch
                LocalAdbActionSwitch(
                    title = SettingsTexts.LOCAL_ADB_LISTEN_WIFI_STATE.get(),
                    checked = settings.localAdbListenWifiState,
                    helpText = SettingsTexts.LOCAL_ADB_LISTEN_WIFI_STATE_HELP.get(),
                    onCheckedChange = { isEnabled ->
                        viewModel.updateSettings(settings.copy(localAdbListenWifiState = isEnabled))
                        if (isEnabled) {
                            val targetPort = fixedPortText.toIntOrNull()?.takeIf { it in 1024..65535 } ?: settings.localAdbFixedPort
                            localAdbManager.armWifiListenerIfNeeded(targetFixedPort = targetPort)
                        } else if (!settings.localAdbAutoConfigure) {
                            localAdbManager.disarmWifiListener()
                        }
                    },
                )
            }

            LocalAdbCard(title = SettingsTexts.LOCAL_ADB_BATTERY_SECTION.get()) {
                // Disable ADB auth timeout switch
                LocalAdbActionSwitch(
                    title = SettingsTexts.LOCAL_ADB_DISABLE_AUTH_TIMEOUT.get(),
                    checked = isAdbAuthTimeoutDisabled,
                    helpText = SettingsTexts.LOCAL_ADB_DISABLE_AUTH_TIMEOUT_HELP.get(),
                    onCheckedChange = { targetState ->
                        if (!hasPermission && !isRootAvailable) {
                            Toast.makeText(
                                context,
                                SettingsTexts.LOCAL_ADB_MISSING_PERMISSION.get(),
                                Toast.LENGTH_SHORT,
                            ).show()
                            isAdbAuthTimeoutDisabled = false
                        } else {
                            scope.launch(Dispatchers.IO) {
                                val result = localAdbManager.setAdbAuthTimeoutDisabled(targetState)
                                val verified = localAdbManager.isAdbAuthTimeoutDisabled()
                                withContext(Dispatchers.Main) {
                                    isAdbAuthTimeoutDisabled = verified
                                    if (!result.isSuccess || verified != targetState) {
                                        Toast.makeText(
                                            context,
                                            SettingsTexts.LOCAL_ADB_TOGGLE_FAILED.format(result.exceptionOrNull()?.message ?: ""),
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                                }
                            }
                        }
                    },
                )

                LocalAdbDivider()

                // Battery optimization switch
                LocalAdbActionSwitch(
                    title = SettingsTexts.LOCAL_ADB_BATTERY_OPTIMIZATION.get(),
                    checked = isIgnoringBattery,
                    helpText = SettingsTexts.LOCAL_ADB_BATTERY_OPTIMIZATION_HELP.get(),
                    actionText = SettingsTexts.LOCAL_ADB_CONFIGURE.get(),
                    onActionClick = {
                        localAdbManager.openBatteryOptimizationSettings(context)
                    },
                    onCheckedChange = { targetState ->
                        if (targetState) {
                            localAdbManager.requestIgnoreBatteryOptimizations()
                        } else {
                            scope.launch {
                                val revoked =
                                    localAdbManager
                                        .revokeBatteryOptimization(targetPort = settings.localAdbFixedPort)
                                        .getOrDefault(false)
                                if (revoked) {
                                    isIgnoringBattery = localAdbManager.isIgnoringBatteryOptimizations()
                                    Toast.makeText(
                                        context,
                                        SettingsTexts.LOCAL_ADB_BATTERY_REVOKED_SUCCESS.get(),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                } else {
                                    Toast.makeText(
                                        context,
                                        SettingsTexts.LOCAL_ADB_BATTERY_RESTORE_PROMPT.get(),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                    localAdbManager.openBatteryOptimizationSettings(context)
                                }
                            }
                        }
                    },
                )

                LocalAdbDivider()

                // Software boot auto-start switch
                LocalAdbActionSwitch(
                    title = SettingsTexts.LOCAL_ADB_BOOT_START.get(),
                    checked = settings.localAdbBootStart,
                    helpText = SettingsTexts.LOCAL_ADB_BOOT_START_HELP.get(),
                    actionText = SettingsTexts.LOCAL_ADB_CONFIGURE.get(),
                    onActionClick = {
                        localAdbManager.openSystemAutoStartSettings(context)
                    },
                    onCheckedChange = { isEnabled ->
                        viewModel.updateSettings(settings.copy(localAdbBootStart = isEnabled))
                    },
                )
            }

            LocalAdbCard(title = SettingsTexts.LOCAL_ADB_ROOT_SECTION.get()) {
                // Root Helper Switch
                LocalAdbActionSwitch(
                    title = SettingsTexts.LOCAL_ADB_USE_ROOT.get(),
                    checked = settings.localAdbUseRoot,
                    helpText = SettingsTexts.LOCAL_ADB_USE_ROOT_HELP.get(),
                    enabled = isRootAvailable,
                    onCheckedChange = { isEnabled ->
                        if (isEnabled && !localAdbManager.isRootAvailable()) {
                            Toast.makeText(
                                context,
                                SettingsTexts.LOCAL_ADB_ROOT_NOT_AVAILABLE_PROMPT.get(),
                                Toast.LENGTH_SHORT,
                            ).show()
                            viewModel.updateSettings(settings.copy(localAdbUseRoot = false))
                        } else {
                            viewModel.updateSettings(settings.copy(localAdbUseRoot = isEnabled))
                        }
                    },
                )

                LocalAdbDivider()

                // Accessibility Service Permission row with visible action button
                BasicComponent(
                    modifier = Modifier.height(AppDimens.listItemHeight),
                    insideMargin = PaddingValues(horizontal = IosDesignTokens.standardHorizontalPadding),
                    enabled = !isAccessibilityEnabled && !isActivatingAccessibility,
                    onClick = {
                        if (isAccessibilityEnabled) return@BasicComponent
                        if (isRootAvailable || detectedPort != null) {
                            isActivatingAccessibility = true
                            scope.launch(Dispatchers.IO) {
                                val res = localAdbManager.grantAccessibilityPermission(detectedPort)
                                withContext(Dispatchers.Main) {
                                    isActivatingAccessibility = false
                                    isAccessibilityEnabled = AdbAuthAccessibilityService.isServiceEnabled(context)
                                    Toast.makeText(
                                        context,
                                        if (res.isSuccess) {
                                            SettingsTexts.LOCAL_ADB_ACTIVATE_SUCCESS.get()
                                        } else {
                                            SettingsTexts.LOCAL_ADB_ACTIVATE_FAILED.format(res.exceptionOrNull()?.message ?: "")
                                        },
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            }
                        } else {
                            localAdbManager.openAccessibilitySettings(context)
                        }
                    },
                    endActions = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (!isAccessibilityEnabled && !isActivatingAccessibility) {
                                Text(
                                    text = if (isRootAvailable || detectedPort != null) {
                                        SettingsTexts.LOCAL_ADB_ONE_CLICK_ACTIVATE.get()
                                    } else {
                                        SettingsTexts.LOCAL_ADB_OPEN_SETTINGS.get()
                                    },
                                    fontSize = AppTextSizes.caption,
                                    fontWeight = FontWeight.Medium,
                                    color = MiuixTheme.colorScheme.primary,
                                    modifier = Modifier.padding(vertical = 4.dp, horizontal = 2.dp),
                                )
                            }
                            if (isActivatingAccessibility) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MiuixTheme.colorScheme.primary,
                                )
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isAccessibilityEnabled) Color(0xFF00C853).copy(alpha = 0.15f) else Color(0xFFFF9800).copy(alpha = 0.15f),
                                ) {
                                    Text(
                                        text = if (isAccessibilityEnabled) {
                                            SettingsTexts.LOCAL_ADB_PERMISSION_GRANTED.get()
                                        } else {
                                            SettingsTexts.LOCAL_ADB_PERMISSION_DENIED.get()
                                        },
                                        color = if (isAccessibilityEnabled) Color(0xFF00C853) else Color(0xFFFF9800),
                                        fontSize = AppTextSizes.caption,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                    },
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(IosDesignTokens.compactInlineSpacing),
                        ) {
                            Text(
                                text = SettingsTexts.LOCAL_ADB_ACCESSIBILITY_PERMISSION.get(),
                                fontSize = AppTextSizes.body,
                                fontWeight = FontWeight.Normal,
                                color = MiuixTheme.colorScheme.onBackground,
                            )
                            HelpIcon(helpText = SettingsTexts.LOCAL_ADB_ACCESSIBILITY_PERMISSION_HELP.get())
                        }
                    }
                }

                LocalAdbDivider()

                // Accessibility auto-confirm switch
                LocalAdbActionSwitch(
                    title = SettingsTexts.LOCAL_ADB_ACCESSIBILITY_AUTH.get(),
                    checked = settings.localAdbAutoConfirmAuth,
                    helpText = SettingsTexts.LOCAL_ADB_ACCESSIBILITY_AUTH_HELP.get(),
                    subtitle = if (!isAccessibilityEnabled) SettingsTexts.LOCAL_ADB_ACCESSIBILITY_DISABLED.get() else null,
                    subtitleColor = Color(0xFFFF9800),
                    actionText = SettingsTexts.LOCAL_ADB_CONFIGURE.get(),
                    onActionClick = {
                        localAdbManager.openAccessibilitySettings(context)
                    },
                    onCheckedChange = { isEnabled ->
                        if (isEnabled) {
                            val a11yActive = AdbAuthAccessibilityService.isServiceEnabled(context)
                            isAccessibilityEnabled = a11yActive
                            if (!a11yActive) {
                                viewModel.updateSettings(settings.copy(localAdbAutoConfirmAuth = false))
                                Toast.makeText(
                                    context,
                                    SettingsTexts.LOCAL_ADB_ACCESSIBILITY_NOT_ENABLED_PROMPT.get(),
                                    Toast.LENGTH_SHORT,
                                ).show()
                                return@LocalAdbActionSwitch
                            }
                        }
                        viewModel.updateSettings(settings.copy(localAdbAutoConfirmAuth = isEnabled))
                    },
                )
            }

            LocalAdbCard(title = SettingsTexts.LOCAL_ADB_SESSION_SECTION.get()) {
                // Add to Session list row
                BasicComponent(
                    modifier = Modifier.height(AppDimens.listItemHeight),
                    insideMargin = PaddingValues(horizontal = IosDesignTokens.standardHorizontalPadding),
                    onClick = {
                        val port = fixedPortText.toIntOrNull()
                        if (port == null || port !in 1024..65535) {
                            Toast.makeText(
                                context,
                                SettingsTexts.LOCAL_ADB_PORT_INVALID.get(),
                                Toast.LENGTH_SHORT,
                            ).show()
                            return@BasicComponent
                        }
                        if (sessions.any { it.isLocalDevice || it.id == LOCAL_DEVICE_ID }) {
                            Toast.makeText(
                                context,
                                SettingsTexts.LOCAL_ADB_ALREADY_IN_SESSIONS.get(),
                                Toast.LENGTH_SHORT,
                            ).show()
                            return@BasicComponent
                        }
                        viewModel.addLocalDeviceSession(port)
                        Toast.makeText(
                            context,
                            SettingsTexts.LOCAL_ADB_ADD_TO_SESSIONS_SUCCESS.get(),
                            Toast.LENGTH_SHORT,
                        ).show()
                    },
                ) {
                    Text(
                        text = SettingsTexts.LOCAL_ADB_ADD_TO_SESSIONS.get(),
                        fontSize = AppTextSizes.body,
                        fontWeight = FontWeight.Normal,
                        color = MiuixTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun LocalAdbActionSwitch(
    title: String,
    checked: Boolean,
    helpText: String? = null,
    subtitle: String? = null,
    subtitleColor: Color? = null,
    onSubtitleClick: (() -> Unit)? = null,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    val currentOnCheckedChange = rememberUpdatedState(onCheckedChange)
    BasicComponent(
        modifier = if (subtitle != null) Modifier.heightIn(min = AppDimens.listItemHeight) else Modifier.height(AppDimens.listItemHeight),
        insideMargin = PaddingValues(
            horizontal = IosDesignTokens.standardHorizontalPadding,
            vertical = if (subtitle != null) 3.dp else 0.dp,
        ),
        enabled = enabled,
        onClick = {
            if (enabled) {
                currentOnCheckedChange.value(!checked)
            }
        },
        role = Role.Switch,
        endActions = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (actionText != null && onActionClick != null) {
                    Text(
                        text = actionText,
                        fontSize = AppTextSizes.caption,
                        fontWeight = FontWeight.Medium,
                        color = MiuixTheme.colorScheme.primary,
                        modifier = Modifier
                            .clickable(onClick = onActionClick)
                            .padding(vertical = 4.dp, horizontal = 2.dp),
                    )
                }
                IOSSwitch(
                    checked = checked,
                    enabled = enabled,
                    onCheckedChange = { currentOnCheckedChange.value(it) },
                )
            }
        },
    ) {
        Column(
            verticalArrangement = Arrangement.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(IosDesignTokens.compactInlineSpacing),
            ) {
                Text(
                    text = title,
                    fontSize = AppTextSizes.body,
                    fontWeight = FontWeight.Normal,
                    color = if (enabled) MiuixTheme.colorScheme.onBackground else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                if (helpText != null) {
                    HelpIcon(helpText = helpText)
                }
            }
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    fontSize = AppTextSizes.caption,
                    color = subtitleColor ?: MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.then(
                        if (onSubtitleClick != null) {
                            Modifier.clickable(onClick = onSubtitleClick)
                        } else {
                            Modifier
                        }
                    ),
                )
            }
        }
    }
}

@Composable
private fun LocalAdbActionRow(
    title: String,
    helpText: String? = null,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null,
    statusText: String? = null,
    statusColor: Color? = null,
    startIcon: ImageVector? = null,
    onClick: (() -> Unit)? = onActionClick,
) {
    BasicComponent(
        modifier = Modifier.height(AppDimens.listItemHeight),
        insideMargin = PaddingValues(horizontal = IosDesignTokens.standardHorizontalPadding),
        onClick = onClick,
        startAction = if (startIcon != null) {
            {
                Icon(
                    imageVector = startIcon,
                    contentDescription = null,
                    tint = statusColor ?: Color(0xFFFF9800),
                    modifier = Modifier
                        .padding(end = 12.dp)
                        .size(18.dp),
                )
            }
        } else null,
        endActions = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (actionText != null && onActionClick != null) {
                    Text(
                        text = actionText,
                        fontSize = AppTextSizes.caption,
                        fontWeight = FontWeight.Medium,
                        color = MiuixTheme.colorScheme.primary,
                        modifier = Modifier
                            .clickable(onClick = onActionClick)
                            .padding(vertical = 4.dp, horizontal = 2.dp),
                    )
                }
                if (statusText != null) {
                    Text(
                        text = statusText,
                        fontSize = AppTextSizes.caption,
                        color = statusColor ?: MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(IosDesignTokens.compactInlineSpacing),
        ) {
            Text(
                text = title,
                fontSize = if (statusText == null && statusColor != null) AppTextSizes.caption else AppTextSizes.body,
                fontWeight = FontWeight.Normal,
                color = if (statusText == null && statusColor != null) statusColor else MiuixTheme.colorScheme.onBackground,
            )
            if (helpText != null) {
                HelpIcon(helpText = helpText)
            }
        }
    }
}

@Composable
private fun LocalAdbCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionTitle(title)
        Card(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = AppDimens.cardCornerRadius,
            content = content,
        )
    }
}

@Composable
private fun LocalAdbDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = IosDesignTokens.standardHorizontalPadding),
        thickness = 0.5.dp,
        color = MiuixTheme.colorScheme.dividerLine,
    )
}

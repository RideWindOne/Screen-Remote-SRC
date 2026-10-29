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
internal fun LocalAdbAdvancedSections(state: LocalAdbSettingsState) {
    val context = LocalContext.current
    val sessions by state.viewModel.sessionRepository.sessionDataFlow.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()

            LocalAdbCard(title = SettingsTexts.LOCAL_ADB_BATTERY_SECTION.get()) {
                // Disable ADB auth timeout switch
                LocalAdbActionSwitch(
                    title = SettingsTexts.LOCAL_ADB_DISABLE_AUTH_TIMEOUT.get(),
                    checked = state.isAdbAuthTimeoutDisabled.value,
                    helpText = SettingsTexts.LOCAL_ADB_DISABLE_AUTH_TIMEOUT_HELP.get(),
                    onCheckedChange = { targetState ->
                        if (!state.hasPermission.value && !state.isRootAvailable.value) {
                            Toast.makeText(
                                context,
                                SettingsTexts.LOCAL_ADB_MISSING_PERMISSION.get(),
                                Toast.LENGTH_SHORT,
                            ).show()
                            state.isAdbAuthTimeoutDisabled.value = false
                        } else {
                            scope.launch(Dispatchers.IO) {
                                val result = state.localAdbManager.setAdbAuthTimeoutDisabled(targetState)
                                val verified = state.localAdbManager.isAdbAuthTimeoutDisabled()
                                withContext(Dispatchers.Main) {
                                    state.isAdbAuthTimeoutDisabled.value = verified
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
                    checked = state.isIgnoringBattery.value,
                    helpText = SettingsTexts.LOCAL_ADB_BATTERY_OPTIMIZATION_HELP.get(),
                    actionText = SettingsTexts.LOCAL_ADB_CONFIGURE.get(),
                    onActionClick = {
                        state.localAdbManager.openBatteryOptimizationSettings(context)
                    },
                    onCheckedChange = { targetState ->
                        if (targetState) {
                            state.localAdbManager.requestIgnoreBatteryOptimizations()
                        } else {
                            scope.launch {
                                val revoked =
                                    state.localAdbManager
                                        .revokeBatteryOptimization(targetPort = state.settings.localAdbFixedPort)
                                        .getOrDefault(false)
                                if (revoked) {
                                    state.isIgnoringBattery.value = state.localAdbManager.isIgnoringBatteryOptimizations()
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
                                    state.localAdbManager.openBatteryOptimizationSettings(context)
                                }
                            }
                        }
                    },
                )

                LocalAdbDivider()

                // Software boot auto-start switch
                LocalAdbActionSwitch(
                    title = SettingsTexts.LOCAL_ADB_BOOT_START.get(),
                    checked = state.settings.localAdbBootStart,
                    helpText = SettingsTexts.LOCAL_ADB_BOOT_START_HELP.get(),
                    actionText = SettingsTexts.LOCAL_ADB_CONFIGURE.get(),
                    onActionClick = {
                        state.localAdbManager.openSystemAutoStartSettings(context)
                    },
                    onCheckedChange = { isEnabled ->
                        state.viewModel.updateSettings(state.settings.copy(localAdbBootStart = isEnabled))
                    },
                )
            }

            LocalAdbCard(title = SettingsTexts.LOCAL_ADB_ROOT_SECTION.get()) {
                // Root Helper Switch
                LocalAdbActionSwitch(
                    title = SettingsTexts.LOCAL_ADB_USE_ROOT.get(),
                    checked = state.settings.localAdbUseRoot,
                    helpText = SettingsTexts.LOCAL_ADB_USE_ROOT_HELP.get(),
                    enabled = state.isRootAvailable.value,
                    onCheckedChange = { isEnabled ->
                        if (isEnabled && !state.localAdbManager.isRootAvailable()) {
                            Toast.makeText(
                                context,
                                SettingsTexts.LOCAL_ADB_ROOT_NOT_AVAILABLE_PROMPT.get(),
                                Toast.LENGTH_SHORT,
                            ).show()
                            state.viewModel.updateSettings(state.settings.copy(localAdbUseRoot = false))
                        } else {
                            state.viewModel.updateSettings(state.settings.copy(localAdbUseRoot = isEnabled))
                        }
                    },
                )

                LocalAdbDivider()

                // Accessibility Service Permission row with visible action button
                BasicComponent(
                    modifier = Modifier.height(AppDimens.listItemHeight),
                    insideMargin = PaddingValues(horizontal = IosDesignTokens.standardHorizontalPadding),
                    enabled = !state.isAccessibilityEnabled.value && !state.isActivatingAccessibility.value,
                    onClick = {
                        if (state.isAccessibilityEnabled.value) return@BasicComponent
                        if (state.isRootAvailable.value || state.detectedPort.value != null) {
                            state.isActivatingAccessibility.value = true
                            scope.launch(Dispatchers.IO) {
                                val res = state.localAdbManager.grantAccessibilityPermission(state.detectedPort.value)
                                withContext(Dispatchers.Main) {
                                    state.isActivatingAccessibility.value = false
                                    state.isAccessibilityEnabled.value = AdbAuthAccessibilityService.isServiceEnabled(context)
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
                            state.localAdbManager.openAccessibilitySettings(context)
                        }
                    },
                    endActions = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (!state.isAccessibilityEnabled.value && !state.isActivatingAccessibility.value) {
                                Text(
                                    text = if (state.isRootAvailable.value || state.detectedPort.value != null) {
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
                            if (state.isActivatingAccessibility.value) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MiuixTheme.colorScheme.primary,
                                )
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (state.isAccessibilityEnabled.value) Color(0xFF00C853).copy(alpha = 0.15f) else Color(0xFFFF9800).copy(alpha = 0.15f),
                                ) {
                                    Text(
                                        text = if (state.isAccessibilityEnabled.value) {
                                            SettingsTexts.LOCAL_ADB_PERMISSION_GRANTED.get()
                                        } else {
                                            SettingsTexts.LOCAL_ADB_PERMISSION_DENIED.get()
                                        },
                                        color = if (state.isAccessibilityEnabled.value) Color(0xFF00C853) else Color(0xFFFF9800),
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
                    checked = state.settings.localAdbAutoConfirmAuth,
                    helpText = SettingsTexts.LOCAL_ADB_ACCESSIBILITY_AUTH_HELP.get(),
                    subtitle = if (!state.isAccessibilityEnabled.value) SettingsTexts.LOCAL_ADB_ACCESSIBILITY_DISABLED.get() else null,
                    subtitleColor = Color(0xFFFF9800),
                    actionText = SettingsTexts.LOCAL_ADB_CONFIGURE.get(),
                    onActionClick = {
                        state.localAdbManager.openAccessibilitySettings(context)
                    },
                    onCheckedChange = { isEnabled ->
                        if (isEnabled) {
                            val a11yActive = AdbAuthAccessibilityService.isServiceEnabled(context)
                            state.isAccessibilityEnabled.value = a11yActive
                            if (!a11yActive) {
                                state.viewModel.updateSettings(state.settings.copy(localAdbAutoConfirmAuth = false))
                                Toast.makeText(
                                    context,
                                    SettingsTexts.LOCAL_ADB_ACCESSIBILITY_NOT_ENABLED_PROMPT.get(),
                                    Toast.LENGTH_SHORT,
                                ).show()
                                return@LocalAdbActionSwitch
                            }
                        }
                        state.viewModel.updateSettings(state.settings.copy(localAdbAutoConfirmAuth = isEnabled))
                    },
                )
            }

            LocalAdbCard(title = SettingsTexts.LOCAL_ADB_SESSION_SECTION.get()) {
                // Add to Session list row
                BasicComponent(
                    modifier = Modifier.height(AppDimens.listItemHeight),
                    insideMargin = PaddingValues(horizontal = IosDesignTokens.standardHorizontalPadding),
                    onClick = {
                        val port = state.fixedPortText.value.toIntOrNull()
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
                        state.viewModel.addLocalDeviceSession(port)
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

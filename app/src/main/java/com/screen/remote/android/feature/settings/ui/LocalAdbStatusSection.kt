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
internal fun LocalAdbStatusSection(state: LocalAdbSettingsState) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var redirectJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

            LocalAdbCard(title = SettingsTexts.LOCAL_ADB_STATUS_SECTION.get()) {
                // Developer Options Switch
                LocalAdbActionSwitch(
                    title = SettingsTexts.LOCAL_ADB_DEV_SETTINGS.get(),
                    checked = state.isDevSettingsEnabled.value,
                    helpText = SettingsTexts.LOCAL_ADB_DEV_SETTINGS_HELP.get(),
                    actionText = SettingsTexts.LOCAL_ADB_CONFIGURE.get(),
                    onActionClick = {
                        state.localAdbManager.openDevelopmentSettings(context)
                    },
                    onCheckedChange = { targetState ->
                        if (!state.hasPermission.value && !state.isRootAvailable.value) {
                            Toast.makeText(
                                context,
                                SettingsTexts.LOCAL_ADB_MISSING_PERMISSION.get(),
                                Toast.LENGTH_SHORT,
                            ).show()
                            state.isDevSettingsEnabled.value = false
                            state.viewModel.updateSettings(state.settings.copy(localAdbDevSettingsEnabled = false))
                        } else {
                            scope.launch(Dispatchers.IO) {
                                val result = state.localAdbManager.setDevelopmentSettingsEnabled(targetState)
                                val verified = state.localAdbManager.isDevelopmentSettingsEnabled()
                                withContext(Dispatchers.Main) {
                                    state.isDevSettingsEnabled.value = verified
                                    state.viewModel.updateSettings(state.settings.copy(localAdbDevSettingsEnabled = verified))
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
                    checked = state.isAdbUsbEnabled.value,
                    helpText = SettingsTexts.LOCAL_ADB_USB_DEBUG_HELP.get(),
                    actionText = SettingsTexts.LOCAL_ADB_CONFIGURE.get(),
                    onActionClick = {
                        state.localAdbManager.openDevelopmentSettings(context)
                    },
                    onCheckedChange = { targetState ->
                        if (!state.hasPermission.value && !state.isRootAvailable.value) {
                            Toast.makeText(
                                context,
                                SettingsTexts.LOCAL_ADB_MISSING_PERMISSION.get(),
                                Toast.LENGTH_SHORT,
                            ).show()
                            state.isAdbUsbEnabled.value = false
                            state.viewModel.updateSettings(state.settings.copy(localAdbUsbDebugEnabled = false))
                        } else {
                            scope.launch(Dispatchers.IO) {
                                val result = state.localAdbManager.setAdbUsbEnabled(targetState)
                                val verified = state.localAdbManager.isAdbUsbEnabled()
                                withContext(Dispatchers.Main) {
                                    state.isAdbUsbEnabled.value = verified
                                    state.viewModel.updateSettings(state.settings.copy(localAdbUsbDebugEnabled = verified))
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
                    checked = state.isAdbWifiEnabled.value,
                    helpText = SettingsTexts.LOCAL_ADB_WIFI_DEBUG_HELP.get(),
                    actionText = SettingsTexts.LOCAL_ADB_CONFIGURE.get(),
                    onActionClick = {
                        state.localAdbManager.openWirelessDebuggingSettings(context)
                    },
                    onCheckedChange = { targetState ->
                        if (!state.hasPermission.value && !state.isRootAvailable.value) {
                            if (targetState) {
                                redirectJob?.cancel()
                                Toast.makeText(
                                    context,
                                    SettingsTexts.LOCAL_ADB_MISSING_PERMISSION_REDIRECT.get(),
                                    Toast.LENGTH_SHORT,
                                ).show()
                                redirectJob = scope.launch {
                                    delay(2000L)
                                    state.localAdbManager.openWirelessDebuggingSettings(context)
                                }
                            } else {
                                Toast.makeText(
                                    context,
                                    SettingsTexts.LOCAL_ADB_MISSING_PERMISSION.get(),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                            state.isAdbWifiEnabled.value = false
                            state.viewModel.updateSettings(state.settings.copy(localAdbWifiDebugEnabled = false))
                        } else {
                            scope.launch(Dispatchers.IO) {
                                val result = state.localAdbManager.setAdbWifiEnabled(targetState)
                                val verified = state.localAdbManager.isAdbWifiEnabled()
                                withContext(Dispatchers.Main) {
                                    state.isAdbWifiEnabled.value = verified
                                    state.viewModel.updateSettings(state.settings.copy(localAdbWifiDebugEnabled = verified))
                                    if (verified) {
                                        state.onDetectPort()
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
                    enabled = !state.hasPermission.value && !state.isGrantingPermission.value && !state.isDetectingPort.value,
                    onClick = {
                        if (state.hasPermission.value) return@BasicComponent
                        val port = state.detectedPort.value
                        if (port == null) {
                            Toast.makeText(
                                context,
                                SettingsTexts.LOCAL_ADB_PORT_NOT_DETECTED_PROMPT.get(),
                                Toast.LENGTH_SHORT,
                            ).show()
                            state.onDetectPort()
                            return@BasicComponent
                        }
                        state.isGrantingPermission.value = true
                        scope.launch(Dispatchers.IO) {
                            val result = state.localAdbManager.grantSecureSettingsPermission(
                                activePort = port,
                                enableAccessibility = state.settings.localAdbAutoConfirmAuth,
                            )
                            val wifi = state.localAdbManager.isAdbWifiEnabled()
                            val perm = state.localAdbManager.hasWriteSecureSettingsPermission()
                            val batt = state.localAdbManager.isIgnoringBatteryOptimizations()
                            val devSettings = state.localAdbManager.isDevelopmentSettingsEnabled()
                            withContext(Dispatchers.Main) {
                                state.isGrantingPermission.value = false
                                state.isAdbWifiEnabled.value = wifi
                                state.hasPermission.value = perm
                                state.isIgnoringBattery.value = batt
                                state.isDevSettingsEnabled.value = devSettings
                                Toast.makeText(
                                    context,
                                    if (result.isSuccess) {
                                        SettingsTexts.LOCAL_ADB_GRANT_SUCCESS.get()
                                    } else {
                                        SettingsTexts.LOCAL_ADB_GRANT_FAILED.format(result.exceptionOrNull()?.message ?: "")
                                    },
                                    Toast.LENGTH_SHORT,
                                ).show()
                                state.onDetectPort()
                            }
                        }
                    },
                    endActions = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (!state.hasPermission.value && !state.isGrantingPermission.value) {
                                Text(
                                    text = SettingsTexts.LOCAL_ADB_ONE_CLICK_ACTIVATE.get(),
                                    fontSize = AppTextSizes.caption,
                                    fontWeight = FontWeight.Medium,
                                    color = MiuixTheme.colorScheme.primary,
                                    modifier = Modifier.padding(vertical = 4.dp, horizontal = 2.dp),
                                )
                            }
                            if (state.isGrantingPermission.value) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MiuixTheme.colorScheme.primary,
                                )
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (state.hasPermission.value) Color(0xFF00C853).copy(alpha = 0.15f) else Color(0xFFFF9800).copy(alpha = 0.15f),
                                ) {
                                    Text(
                                        text = if (state.hasPermission.value) {
                                            SettingsTexts.LOCAL_ADB_PERMISSION_GRANTED.get()
                                        } else {
                                            SettingsTexts.LOCAL_ADB_PERMISSION_DENIED.get()
                                        },
                                        color = if (state.hasPermission.value) Color(0xFF00C853) else Color(0xFFFF9800),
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

}

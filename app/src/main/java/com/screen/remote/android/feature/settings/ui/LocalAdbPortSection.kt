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
internal fun LocalAdbPortSection(state: LocalAdbSettingsState) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

            LocalAdbCard(title = SettingsTexts.LOCAL_ADB_PORT_SECTION.get()) {
                // Active Port detection display row
                BasicComponent(
                    modifier = Modifier.height(AppDimens.listItemHeight),
                    insideMargin = PaddingValues(horizontal = IosDesignTokens.standardHorizontalPadding),
                    onClick = {
                        if (!state.isDetectingPort.value) {
                            state.onDetectPort()
                        }
                    },
                    endActions = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (state.isDetectingPort.value) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = MiuixTheme.colorScheme.primary,
                                )
                            }
                            val (statusText, statusColor) = when {
                                state.isDetectingPort.value -> Pair(
                                    SettingsTexts.LOCAL_ADB_PORT_DETECTING.get(),
                                    MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                                state.detectedPort.value != null -> {
                                    val text = if (state.detectedPort.value == state.settings.localAdbFixedPort) {
                                        SettingsTexts.LOCAL_ADB_PORT_READY.format(state.detectedPort.value!!)
                                    } else {
                                        SettingsTexts.LOCAL_ADB_PORT_DETECTED.format(state.detectedPort.value!!)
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
                                value = state.fixedPortText.value,
                                onValueChange = { state.fixedPortText.value = it },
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
                                        if (state.fixedPortText.value.isEmpty()) {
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
                            if (state.isFixingPort.value) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MiuixTheme.colorScheme.primary,
                                )
                            } else {
                                IconButton(
                                    onClick = { state.onApplyFixedPort() },
                                    modifier = Modifier.size(28.dp),
                                    enabled = !state.isDetectingPort.value && state.fixedPortText.value.isNotBlank(),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = SettingsTexts.LOCAL_ADB_APPLY_PORT.get(),
                                        tint =
                                            if (!state.isDetectingPort.value && state.fixedPortText.value.isNotBlank()) {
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
                    checked = state.settings.localAdbAutoConfigure,
                    helpText = SettingsTexts.LOCAL_ADB_AUTO_CONFIGURE_HELP.get(),
                    onCheckedChange = { isEnabled ->
                        state.viewModel.updateSettings(state.settings.copy(localAdbAutoConfigure = isEnabled))
                        if (isEnabled) {
                            if (state.detectedPort.value == null) {
                                val targetPort = state.fixedPortText.value.toIntOrNull()?.takeIf { it in 1024..65535 } ?: state.settings.localAdbFixedPort
                                state.localAdbManager.armWifiListenerIfNeeded(targetFixedPort = targetPort)
                            }
                        } else if (!state.settings.localAdbListenWifiState) {
                            state.localAdbManager.disarmWifiListener()
                        }
                    },
                )

                LocalAdbDivider()

                // WiFi state listener switch
                LocalAdbActionSwitch(
                    title = SettingsTexts.LOCAL_ADB_LISTEN_WIFI_STATE.get(),
                    checked = state.settings.localAdbListenWifiState,
                    helpText = SettingsTexts.LOCAL_ADB_LISTEN_WIFI_STATE_HELP.get(),
                    onCheckedChange = { isEnabled ->
                        state.viewModel.updateSettings(state.settings.copy(localAdbListenWifiState = isEnabled))
                        if (isEnabled) {
                            val targetPort = state.fixedPortText.value.toIntOrNull()?.takeIf { it in 1024..65535 } ?: state.settings.localAdbFixedPort
                            state.localAdbManager.armWifiListenerIfNeeded(targetFixedPort = targetPort)
                        } else if (!state.settings.localAdbAutoConfigure) {
                            state.localAdbManager.disarmWifiListener()
                        }
                    },
                )
            }

}

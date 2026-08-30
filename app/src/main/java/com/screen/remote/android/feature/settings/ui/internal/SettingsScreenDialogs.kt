package com.screen.remote.android.feature.settings.ui.internal

import androidx.compose.runtime.Composable
import com.screen.remote.android.core.common.manager.LogManager
import com.screen.remote.android.core.designsystem.miuix.MiuixDangerButton
import com.screen.remote.android.core.designsystem.miuix.MiuixSecondaryButton
import com.screen.remote.android.feature.device.ui.component.AdbPairingDialog
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.screen.remote.android.core.designsystem.component.IOSAlertDialog as AlertDialog

@Composable
internal fun SettingsScreenDialogs(
    routeState: SettingsScreenRouteState,
    texts: SettingsScreenTexts,
    devicePairingHostPort: String,
) {
    if (routeState.showDevicePairingDialog) {
        AdbPairingDialog(
            onDismiss = routeState::closeDevicePairingDialog,
            initialHostPort = devicePairingHostPort,
        )
    }

    if (routeState.showClearLogsDialog) {
        AlertDialog(
            onDismissRequest = routeState::closeClearLogsDialog,
            containerColor = MiuixTheme.colorScheme.surface,
            title = { MiuixText(texts.clearLogsTitle) },
            text = { MiuixText(texts.clearLogsMessage) },
            confirmButton = {
                MiuixDangerButton(
                    text = texts.clearLogsConfirm,
                    onClick = {
                        LogManager.clearAllLogs()
                        routeState.closeClearLogsDialog()
                    },
                )
            },
            dismissButton = {
                MiuixSecondaryButton(
                    text = texts.cancel,
                    onClick = routeState::closeClearLogsDialog,
                )
            },
        )
    }

}

package com.screen.remote.android.feature.settings.ui

import android.content.ActivityNotFoundException
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.screen.remote.android.core.common.AppDimens
import com.screen.remote.android.core.common.IosDesignTokens
import com.screen.remote.android.core.common.manager.rememberText
import com.screen.remote.android.core.common.util.FilePickerHelper
import com.screen.remote.android.core.designsystem.component.DialogPage
import com.screen.remote.android.core.designsystem.component.HelpIcon
import com.screen.remote.android.core.designsystem.component.SectionTitle
import com.screen.remote.android.core.designsystem.theme.ScreenRemoteMiuixTheme
import com.screen.remote.android.core.i18n.CommonTexts
import com.screen.remote.android.core.i18n.SettingsTexts
import com.screen.remote.android.feature.session.viewmodel.MainViewModel
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import com.screen.remote.android.core.designsystem.component.IOSAlertDialog as AlertDialog

@Composable
fun BackupRestoreScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by viewModel.settings.collectAsState()
    var dialogState by remember { mutableStateOf(BackupRestoreDialogState()) }

    val exportLauncher =
        FilePickerHelper.rememberExportFileLauncher(
            mimeType = "application/json",
            initialDirectoryUri = FilePickerHelper.DOWNLOADS_DIRECTORY_URI,
        ) { uri ->
            uri ?: return@rememberExportFileLauncher
            scope.launch {
                dialogState =
                    runBackupAction(
                        onSuccess = { BackupManager.exportData(context, viewModel, uri) },
                    )
            }
        }

    val importLauncher =
        FilePickerHelper.rememberImportFileLauncher(
            initialDirectoryUri = FilePickerHelper.DOWNLOADS_DIRECTORY_URI,
        ) { uri ->
            uri ?: return@rememberImportFileLauncher
            scope.launch {
                dialogState =
                    runBackupAction(
                        onSuccess = { BackupManager.importData(context, viewModel, uri) },
                    )
            }
        }

    val txtTitle = rememberText(SettingsTexts.BACKUP_RESTORE_TITLE)
    val txtDone = rememberText(CommonTexts.BUTTON_DONE)
    val txtBackupData = rememberText(SettingsTexts.BACKUP_DATA)
    val txtRestoreData = rememberText(SettingsTexts.RESTORE_DATA)
    val txtBackupInfo = rememberText(SettingsTexts.BACKUP_INFO)

    ScreenRemoteMiuixTheme(themeMode = settings.themeMode) {
        DialogPage(
            title = txtTitle,
            onDismiss = onBack,
            showBackButton = false,
            rightButtonText = txtDone,
            onRightButtonClick = onBack,
            enableScroll = true,
        ) {
            BackupRestoreSettingsCard(title = txtBackupInfo) {
                BackupRestoreSettingsItem(
                    title = txtBackupData,
                    helpText = SettingsTexts.HELP_BACKUP_DATA.get(),
                    onClick = {
                        val timestamp = System.currentTimeMillis()
                        try {
                            exportLauncher.launch("screen_remote_backup_$timestamp.json")
                        } catch (_: ActivityNotFoundException) {
                            dialogState =
                                BackupRestoreDialogState(
                                    errorMessage = SettingsTexts.FILE_PICKER_UNAVAILABLE.get(),
                                )
                        }
                    },
                )
                BackupRestoreSettingsDivider()
                BackupRestoreSettingsItem(
                    title = txtRestoreData,
                    helpText = SettingsTexts.HELP_RESTORE_DATA.get(),
                    onClick = {
                        try {
                            importLauncher.launch(arrayOf("*/*"))
                        } catch (_: ActivityNotFoundException) {
                            dialogState =
                                BackupRestoreDialogState(
                                    errorMessage = SettingsTexts.FILE_PICKER_UNAVAILABLE.get(),
                                )
                        }
                    },
                )
            }
        }

        BackupRestoreResultDialogs(
            dialogState = dialogState,
            onDismiss = { dialogState = BackupRestoreDialogState() },
        )
    }
}

@Composable
private fun BackupRestoreSettingsCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionTitle(title)
        Card(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = AppDimens.cardCornerRadius,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                content = content,
            )
        }
    }
}

@Composable
private fun BackupRestoreSettingsItem(
    title: String,
    helpText: String,
    onClick: () -> Unit,
) {
    BasicComponent(
        title = title,
        modifier = Modifier.height(AppDimens.listItemHeight),
        insideMargin = PaddingValues(horizontal = IosDesignTokens.standardHorizontalPadding),
        onClick = onClick,
        endActions = {
            HelpIcon(helpText = helpText)
        },
    )
}

@Composable
private fun BackupRestoreSettingsDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = IosDesignTokens.standardHorizontalPadding),
        thickness = 0.5.dp,
    )
}

@Composable
private fun BackupRestoreResultDialogs(
    dialogState: BackupRestoreDialogState,
    onDismiss: () -> Unit,
) {
    val txtConfirm = rememberText(CommonTexts.BUTTON_CONFIRM)

    if (dialogState.successMessage != null) {
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = MiuixTheme.colorScheme.surface,
            title = { MiuixText(dialogState.successMessage) },
            confirmButton = {
                MiuixTextButton(
                    text = txtConfirm,
                    onClick = onDismiss,
                    colors = MiuixButtonDefaults.textButtonColors(
                        color = androidx.compose.ui.graphics.Color.Transparent,
                        disabledColor = androidx.compose.ui.graphics.Color.Transparent,
                        textColor = MiuixTheme.colorScheme.primary,
                    ),
                )
            },
        )
    }

    if (dialogState.errorMessage != null) {
        val txtError = rememberText(CommonTexts.ERROR_LABEL)
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = MiuixTheme.colorScheme.surface,
            title = { MiuixText(txtError) },
            text = { MiuixText(dialogState.errorMessage) },
            confirmButton = {
                MiuixTextButton(
                    text = txtConfirm,
                    onClick = onDismiss,
                    colors = MiuixButtonDefaults.textButtonColors(
                        color = androidx.compose.ui.graphics.Color.Transparent,
                        disabledColor = androidx.compose.ui.graphics.Color.Transparent,
                        textColor = MiuixTheme.colorScheme.primary,
                    ),
                )
            },
        )
    }
}

private suspend fun runBackupAction(
    onSuccess: suspend () -> String,
): BackupRestoreDialogState =
    try {
        BackupRestoreDialogState(successMessage = onSuccess())
    } catch (e: Exception) {
        BackupRestoreDialogState(errorMessage = e.message ?: "Unknown error")
    }

private data class BackupRestoreDialogState(
    val successMessage: String? = null,
    val errorMessage: String? = null,
)

package com.screen.remote.android.feature.session.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.screen.remote.android.core.common.util.FilePickerHelper
import com.screen.remote.android.core.i18n.ManagementTexts
import com.screen.remote.android.infrastructure.adb.connection.installApkFromUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Stable
internal class SessionManagementAppsDialogState {
    var appAddDialogOpen by mutableStateOf(false)
    var localAppPickerOpen by mutableStateOf(false)
    var localAppsLoading by mutableStateOf(false)
    var localApps by mutableStateOf<List<LocalInstalledApp>>(emptyList())
    var localAppsError by mutableStateOf<String?>(null)
    var selectedAppForActions by mutableStateOf<AppInventoryEntry?>(null)
    var selectedAppForDetails by mutableStateOf<AppInventoryEntry?>(null)
    var clearDataAppState by mutableStateOf<AppInventoryEntry?>(null)
    var forceStopAppState by mutableStateOf<AppInventoryEntry?>(null)
    var batchDialogOpen by mutableStateOf(false)
    var pendingBatchAction by mutableStateOf<AppBatchAction?>(null)
    var uninstallAppState by mutableStateOf<AppInventoryEntry?>(null)
    var appActionProgress by mutableStateOf<String?>(null)
    var appActionResult by mutableStateOf<String?>(null)
    var pendingApkExport by mutableStateOf<AppInventoryEntry?>(null)
}

@Composable
internal fun rememberSessionManagementAppsDialogState(): SessionManagementAppsDialogState =
    remember { SessionManagementAppsDialogState() }

@Composable
internal fun SessionManagementAppsDialogHost(
    dialogState: SessionManagementAppsDialogState,
    inventoryApps: List<AppInventoryEntry>,
    selectedPackages: Set<String>,
    onClearSelectedPackages: () -> Unit,
    runningPackages: Set<String>,
    onRefreshInventory: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    fun launchAppAction(
        progress: String,
        block: suspend () -> Result<String>,
    ) {
        dialogState.appActionProgress = progress
        scope.launch {
            val result = block()
            dialogState.appActionProgress = null
            dialogState.appActionResult =
                result.getOrNull() ?: (result.exceptionOrNull()?.message ?: ManagementTexts.Apps.ACTION_FAILED.get())
            onRefreshInventory()
        }
    }

    val apkImportLauncher =
        FilePickerHelper.rememberImportFileLauncher { uri ->
            uri ?: return@rememberImportFileLauncher
            scope.launch {
                dialogState.appActionProgress = ManagementTexts.Apps.PREPARING_APK.get()
                val result =
                    runCatching {
                        val connection =
                            SessionManagementAdbConnection.current()
                                ?: error(ManagementTexts.Apps.NO_ADB_CONNECTION_AVAILABLE.get())
                        installApkFromUri(context, connection, uri).getOrThrow()
                        ManagementTexts.Apps.INSTALL_SUCCEEDED.get()
                    }
                dialogState.appActionProgress = null
                dialogState.appActionResult =
                    result.getOrNull() ?: (result.exceptionOrNull()?.message
                        ?: ManagementTexts.Apps.INSTALL_FAILED.get())
                onRefreshInventory()
            }
        }

    val apkExportLauncher =
        FilePickerHelper.rememberExportFileLauncher(
            mimeType = "application/octet-stream",
            initialDirectoryUri = FilePickerHelper.DOWNLOADS_DIRECTORY_URI,
        ) { destinationUri ->
            val entry = dialogState.pendingApkExport
            dialogState.pendingApkExport = null
            if (destinationUri != null && entry != null) {
                launchAppAction(progress = ManagementTexts.Apps.EXPORTING_APK.format(entry.appTitle)) {
                    exportPackageApk(
                        context = context,
                        packageName = entry.packageName,
                        destinationUri = destinationUri,
                    )
                }
            }
        }

    val batchExportLauncher =
        FilePickerHelper.rememberExportFileLauncher(
            mimeType = "application/zip",
            initialDirectoryUri = FilePickerHelper.DOWNLOADS_DIRECTORY_URI,
        ) { destinationUri ->
            if (destinationUri != null) {
                val packages = selectedPackages.sorted()
                launchAppAction(progress = ManagementTexts.Apps.BATCH_PROGRESS.format(packages.size)) {
                    exportPackagesArchive(context, packages, destinationUri)
                }
                onClearSelectedPackages()
            }
        }

    if (dialogState.appAddDialogOpen) {
        SessionManagementAppAddDialog(
            onDismiss = { dialogState.appAddDialogOpen = false },
            onPickApk = {
                dialogState.appAddDialogOpen = false
                apkImportLauncher.launch(
                    arrayOf("application/vnd.android.package-archive", "application/octet-stream", "*/*"),
                )
            },
            onPickInstalledApp = {
                dialogState.appAddDialogOpen = false
                dialogState.localAppPickerOpen = true
                dialogState.localAppsLoading = true
                dialogState.localAppsError = null
                scope.launch {
                    val result = withContext(Dispatchers.IO) { runCatching { loadLocalInstalledApps(context) } }
                    dialogState.localApps = result.getOrDefault(emptyList())
                    dialogState.localAppsError =
                        result.exceptionOrNull()?.message
                            ?: if (result.isFailure) ManagementTexts.Apps.LOCAL_APPS_LOAD_FAILED.get() else null
                    dialogState.localAppsLoading = false
                }
            },
        )
    }

    if (dialogState.localAppPickerOpen) {
        SessionManagementLocalAppPickerDialog(
            apps = dialogState.localApps,
            isLoading = dialogState.localAppsLoading,
            errorMessage = dialogState.localAppsError,
            onDismiss = { dialogState.localAppPickerOpen = false },
            onSelect = { app ->
                dialogState.localAppPickerOpen = false
                launchAppAction(progress = ManagementTexts.Apps.INSTALLING_LOCAL_APP.format(app.label)) {
                    runCatching {
                        val connection =
                            SessionManagementAdbConnection.current()
                                ?: error(ManagementTexts.Apps.NO_ADB_CONNECTION_AVAILABLE.get())
                        connection.installApks(app.apkPaths).getOrThrow()
                        ManagementTexts.Apps.LOCAL_APP_INSTALLED.format(app.label)
                    }
                }
            },
        )
    }

    dialogState.selectedAppForActions?.let { entry ->
        SessionManagementAppActionDialog(
            entry = entry,
            isRunning = entry.packageName in runningPackages,
            onDismiss = { dialogState.selectedAppForActions = null },
            onDetails = {
                dialogState.selectedAppForActions = null
                dialogState.selectedAppForDetails = entry
            },
            onLaunch = {
                dialogState.selectedAppForActions = null
                launchAppAction(progress = ManagementTexts.Apps.LAUNCHING.format(entry.appTitle)) {
                    runPackageAction(
                        command = "monkey -p ${entry.packageName} -c android.intent.category.LAUNCHER 1",
                        successMessage = ManagementTexts.Apps.TRIED_LAUNCH_DEVICE.format(entry.packageName),
                    )
                }
            },
            onToggleEnabled = {
                dialogState.selectedAppForActions = null
                launchAppAction(
                    progress =
                        if (entry.isEnabled) {
                            ManagementTexts.Apps.DISABLING.format(entry.appTitle)
                        } else {
                            ManagementTexts.Apps.ENABLING.format(entry.appTitle)
                        },
                ) {
                    runPackageAction(
                        command =
                            if (entry.isEnabled) {
                                "pm disable-user --user 0 ${entry.packageName}"
                            } else {
                                "pm enable ${entry.packageName}"
                            },
                        successMessage =
                            if (entry.isEnabled) {
                                ManagementTexts.Apps.TRIED_DISABLE.format(entry.packageName)
                            } else {
                                ManagementTexts.Apps.TRIED_ENABLE.format(entry.packageName)
                            },
                    )
                }
            },
            onUninstall = {
                dialogState.selectedAppForActions = null
                dialogState.uninstallAppState = entry
            },
            onClearData = {
                dialogState.selectedAppForActions = null
                dialogState.clearDataAppState = entry
            },
            onForceStop = {
                dialogState.selectedAppForActions = null
                dialogState.forceStopAppState = entry
            },
            onDownloadApk = {
                dialogState.selectedAppForActions = null
                scope.launch {
                    dialogState.appActionProgress = ManagementTexts.Apps.EXPORTING_APK.format(entry.appTitle)
                    val result = runCatching {
                        val connection = SessionManagementAdbConnection.current()
                            ?: error(ManagementTexts.Apps.NO_ADB_CONNECTION_AVAILABLE.get())
                        queryPackageApkPaths(connection, entry.packageName)
                    }
                    dialogState.appActionProgress = null
                    result.onSuccess { paths ->
                        dialogState.pendingApkExport = entry
                        apkExportLauncher.launch(packageExportFileName(entry.packageName, paths))
                    }.onFailure { error ->
                        dialogState.appActionResult = error.message ?: ManagementTexts.Files.COULDN_T_FIND_APK_PATH.get()
                    }
                }
            },
        )
    }

    dialogState.selectedAppForDetails?.let { entry ->
        SessionManagementAppDetailDialog(
            entry = entry,
            isRunning = entry.packageName in runningPackages,
            onDismiss = { dialogState.selectedAppForDetails = null },
        )
    }

    dialogState.clearDataAppState?.let { entry ->
        SessionManagementAppConfirmDialog(
            title = ManagementTexts.Apps.CLEAR_DATA.get(),
            message = ManagementTexts.Apps.CONFIRM_CLEAR_DATA.format(entry.packageName),
            confirmText = ManagementTexts.Apps.CLEAR_DATA.get(),
            onDismiss = { dialogState.clearDataAppState = null },
            onConfirm = {
                dialogState.clearDataAppState = null
                launchAppAction(progress = ManagementTexts.Apps.CLEARING_DATA.format(entry.appTitle)) {
                    runPackageAction(
                        command = "pm clear ${entry.packageName}",
                        successMessage = ManagementTexts.Apps.CLEARED_DATA.format(entry.packageName),
                    )
                }
            },
        )
    }

    dialogState.forceStopAppState?.let { entry ->
        SessionManagementAppConfirmDialog(
            title = ManagementTexts.Apps.FORCE_STOP.get(),
            message = ManagementTexts.Apps.BATCH_CONFIRM.format(1, entry.packageName),
            confirmText = ManagementTexts.Apps.FORCE_STOP.get(),
            onDismiss = { dialogState.forceStopAppState = null },
            onConfirm = {
                dialogState.forceStopAppState = null
                launchAppAction(progress = ManagementTexts.Apps.FORCE_STOPPING.format(entry.appTitle)) {
                    runPackageAction(
                        command = "am force-stop ${entry.packageName}",
                        successMessage = ManagementTexts.Apps.FORCE_STOPPED.format(entry.packageName),
                    )
                }
            },
        )
    }

    if (dialogState.batchDialogOpen) {
        SessionManagementAppBatchDialog(
            selectedCount = selectedPackages.size,
            onDismiss = { dialogState.batchDialogOpen = false },
            onEnable = { dialogState.batchDialogOpen = false; dialogState.pendingBatchAction = AppBatchAction.Enable },
            onDisable = { dialogState.batchDialogOpen = false; dialogState.pendingBatchAction = AppBatchAction.Disable },
            onForceStop = { dialogState.batchDialogOpen = false; dialogState.pendingBatchAction = AppBatchAction.ForceStop },
            onUninstall = { dialogState.batchDialogOpen = false; dialogState.pendingBatchAction = AppBatchAction.Uninstall },
            onExport = {
                dialogState.batchDialogOpen = false
                batchExportLauncher.launch("screen-remote-apps.zip")
            },
        )
    }

    dialogState.pendingBatchAction?.let { action ->
        SessionManagementAppConfirmDialog(
            title = action.label,
            message = ManagementTexts.Apps.BATCH_CONFIRM.format(selectedPackages.size, action.label),
            confirmText = action.label,
            onDismiss = { dialogState.pendingBatchAction = null },
            onConfirm = {
                val entries = inventoryApps.filter { it.packageName in selectedPackages }
                dialogState.pendingBatchAction = null
                onClearSelectedPackages()
                dialogState.appActionProgress = ManagementTexts.Apps.BATCH_PROGRESS.format(entries.size)
                scope.launch {
                    var successCount = 0
                    var failureCount = 0
                    entries.forEach { entry ->
                        runPackageAction(action.command(entry.packageName), action.label)
                            .onSuccess { successCount++ }
                            .onFailure { failureCount++ }
                    }
                    dialogState.appActionProgress = null
                    dialogState.appActionResult = ManagementTexts.Apps.BATCH_RESULT.format(successCount, failureCount)
                    onRefreshInventory()
                }
            },
        )
    }

    dialogState.uninstallAppState?.let { entry ->
        SessionManagementAppUninstallDialog(
            packageName = entry.packageName,
            onDismiss = { dialogState.uninstallAppState = null },
            onConfirm = { keepData ->
                dialogState.uninstallAppState = null
                launchAppAction(progress = ManagementTexts.Apps.UNINSTALLING.format(entry.appTitle)) {
                    runPackageAction(
                        command = "pm uninstall ${if (keepData) "-k " else ""}${entry.packageName}",
                        successMessage = ManagementTexts.Apps.TRIED_UNINSTALL.format(entry.packageName),
                    )
                }
            },
        )
    }

    dialogState.appActionProgress?.let { message ->
        SessionManagementProgressDialog(
            title = ManagementTexts.Apps.APPS.get(),
            message = message,
        )
    }

    dialogState.appActionResult?.let { message ->
        SessionManagementMessageDialog(
            title = ManagementTexts.Apps.APPS.get(),
            message = message,
            onDismiss = { dialogState.appActionResult = null },
        )
    }
}

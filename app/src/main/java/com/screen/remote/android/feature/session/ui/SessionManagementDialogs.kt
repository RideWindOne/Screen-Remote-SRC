package com.screen.remote.android.feature.session.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.screen.remote.android.core.designsystem.component.DialogContainer
import com.screen.remote.android.core.designsystem.component.DialogHeader
import com.screen.remote.android.core.i18n.ManagementTexts
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.CardDefaults as MiuixCardDefaults

private val ManagementDialogCardCornerRadius = 20.dp
private val ManagementCenteredDialogContentPadding = 16.dp
private val ManagementCenteredDialogContentSpacing = 12.dp
private val ManagementDialogMessageMaxHeight = 240.dp

@Composable
internal fun SessionManagementDialogCard(content: @Composable () -> Unit) {
    MiuixCard(
        cornerRadius = ManagementDialogCardCornerRadius,
    ) {
        content()
    }
}

@Composable
internal fun SessionManagementDialogMessage(
    text: String,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()

    SelectionContainer {
        Text(
            text = text,
            modifier =
                modifier
                    .fillMaxWidth()
                    .heightIn(max = ManagementDialogMessageMaxHeight)
                    .verticalScroll(scrollState),
        )
    }
}

@Composable
internal fun SessionManagementMessageDialog(
    title: String,
    message: String,
    onDismiss: () -> Unit,
) {
    SessionManagementCenteredDialog(
        title = title,
        onDismiss = onDismiss,
    ) {
        SessionManagementDialogMessage(message)
    }
}

@Composable
internal fun SessionManagementCenteredDialog(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    widthRatio: Float = 0.9f,
    maxHeightRatio: Float = 0.78f,
    contentPadding: Dp = ManagementCenteredDialogContentPadding,
    contentSpacing: Dp = ManagementCenteredDialogContentSpacing,
    leftButtonText: String? = ManagementTexts.Dialogs.CLOSE.get(),
    rightButtonText: String? = null,
    onRightButtonClick: (() -> Unit)? = null,
    rightButtonEnabled: Boolean = true,
    dismissOnBackPress: Boolean = true,
    dismissOnClickOutside: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties =
            DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnBackPress = dismissOnBackPress,
                dismissOnClickOutside = dismissOnClickOutside,
            ),
    ) {
        DialogContainer(
            modifier = modifier.imePadding(),
            widthRatio = widthRatio,
            maxHeightRatio = maxHeightRatio,
            backgroundColor = MaterialTheme.colorScheme.background,
        ) {
            DialogHeader(
                title = title,
                onDismiss = onDismiss,
                showBackButton = false,
                leftButtonText = leftButtonText,
                rightButtonText = rightButtonText,
                onRightButtonClick = onRightButtonClick,
                rightButtonEnabled = rightButtonEnabled,
            )
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(contentPadding),
                verticalArrangement = Arrangement.spacedBy(contentSpacing),
                content = content,
            )
        }
    }
}

@Composable
internal fun SessionManagementTextInputDialog(
    title: String,
    label: String,
    initialValue: String,
    confirmText: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var value by remember(title, initialValue) { mutableStateOf(initialValue) }
    val trimmed = value.trim()

    SessionManagementCenteredDialog(
        title = title,
        onDismiss = onDismiss,
        leftButtonText = ManagementTexts.Dialogs.CANCEL.get(),
        rightButtonText = confirmText,
        onRightButtonClick = { onConfirm(trimmed) },
        rightButtonEnabled = trimmed.isNotBlank(),
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = { value = it },
            label = { Text(label) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
internal fun SessionManagementAppAddDialog(
    onDismiss: () -> Unit,
    onPickApk: () -> Unit,
    onPickInstalledApp: () -> Unit,
) {
    SessionManagementCenteredDialog(
        title = ManagementTexts.Dialogs.INSTALL_APP.get(),
        onDismiss = onDismiss,
        leftButtonText = ManagementTexts.Dialogs.CANCEL.get(),
    ) {
        SessionManagementDialogCard {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SessionManagementActionRow(
                    icon = Icons.AutoMirrored.Filled.InsertDriveFile,
                    label = ManagementTexts.Dialogs.CHOOSE_APK_FILE.get(),
                    onClick = onPickApk,
                )
                SessionManagementActionRow(
                    icon = Icons.Default.Apps,
                    label = ManagementTexts.Dialogs.CHOOSE_INSTALLED_APP.get(),
                    onClick = onPickInstalledApp,
                )
            }
        }
    }
}

@Composable
internal fun SessionManagementLocalAppPickerDialog(
    apps: List<LocalInstalledApp>,
    isLoading: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSelect: (LocalInstalledApp) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val normalizedQuery = query.trim().lowercase()
    val visibleApps =
        remember(apps, normalizedQuery) {
            if (normalizedQuery.isBlank()) {
                apps
            } else {
                apps.filter { app ->
                    app.label.lowercase().contains(normalizedQuery) ||
                        app.packageName.lowercase().contains(normalizedQuery)
                }
            }
        }

    SessionManagementCenteredDialog(
        title = ManagementTexts.Dialogs.CHOOSE_INSTALLED_APP.get(),
        onDismiss = onDismiss,
        leftButtonText = ManagementTexts.Dialogs.CANCEL.get(),
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(ManagementTexts.Apps.SEARCH_LOCAL_APPS.get()) },
            singleLine = true,
        )

        when {
            isLoading -> Text(ManagementTexts.Apps.LOADING_LOCAL_APPS.get())
            errorMessage != null -> Text(errorMessage, color = MaterialTheme.colorScheme.error)
            visibleApps.isEmpty() -> Text(ManagementTexts.Apps.NO_LOCAL_APPS.get())
            else -> {
                LazyColumn(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = ManagementDialogOptionListMaxHeight),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(visibleApps, key = { app -> app.packageName }) { app ->
                        MiuixCard(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelect(app) },
                            cornerRadius = ManagementDialogOptionCornerRadius,
                            colors =
                                MiuixCardDefaults.defaultColors(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                ),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                )
                                Text(
                                    text = app.packageName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                                val metadata =
                                    buildList {
                                        if (app.isSystemApp) add(ManagementTexts.Apps.SYSTEM.get())
                                        if (app.apkPaths.size > 1) {
                                            add(ManagementTexts.Apps.SPLIT_APK_COUNT.format(app.apkPaths.size))
                                        }
                                    }.joinToString(" · ")
                                if (metadata.isNotEmpty()) {
                                    Text(
                                        text = metadata,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SessionManagementProgressDialog(
    title: String,
    message: String,
    progress: Float? = null,
    detail: String? = null,
) {
    SessionManagementCenteredDialog(
        title = title,
        onDismiss = {},
        widthRatio = 0.72f,
        dismissOnBackPress = false,
        dismissOnClickOutside = false,
        leftButtonText = null,
    ) {
        SessionManagementDialogMessage(message)
        if (detail != null || progress != null) {
            Spacer(modifier = Modifier.height(10.dp))
            if (progress != null) {
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(9.dp)
                            .clip(RoundedCornerShape(999.dp)),
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
            if (detail != null) {
                SessionManagementDialogMessage(detail)
            }
        }
    }
}

@Composable
internal fun SessionManagementExitConfirmDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    SessionManagementCenteredDialog(
        title = ManagementTexts.Dialogs.LEAVE_MANAGEMENT_PAGE.get(),
        onDismiss = onDismiss,
        widthRatio = SessionManagementContentWidthFraction,
        contentPadding = 24.dp,
        leftButtonText = ManagementTexts.Dialogs.CANCEL.get(),
        rightButtonText = ManagementTexts.Dialogs.LEAVE.get(),
        onRightButtonClick = onConfirm,
    ) {
        SessionManagementDialogMessage(
            text = ManagementTexts.Dialogs.WILL_LEAVE_CURRENT_DEVICE_MANAGEMENT_PAGE.get(),
            modifier = Modifier.padding(vertical = 8.dp),
        )
    }
}

@Composable

internal fun SessionManagementValueInputDialog(
    state: ManagementValueInputDialogState,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var value by remember(state) { mutableStateOf(state.initialValue) }
    val isValid = value.trim().toFloatOrNull() != null

    SessionManagementCenteredDialog(
        title = state.title,
        onDismiss = onDismiss,
        leftButtonText = ManagementTexts.Dialogs.CANCEL.get(),
        rightButtonText = state.confirmText,
        onRightButtonClick = { onConfirm(value.trim()) },
        rightButtonEnabled = isValid,
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = { value = it },
            label = { Text(state.label) },
            placeholder = state.placeholder?.let { placeholder -> { Text(placeholder) } },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

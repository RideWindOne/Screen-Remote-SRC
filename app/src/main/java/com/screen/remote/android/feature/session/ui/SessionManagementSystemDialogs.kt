package com.screen.remote.android.feature.session.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.screen.remote.android.core.i18n.ManagementTexts
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton

internal val ManagementDialogOptionCornerRadius = 14.dp
internal val ManagementDialogOptionListMaxHeight = 360.dp
private val ManagementDialogOptionShadowPadding = 2.dp
private val ManagementActivationDialogContentMaxHeight = 320.dp

@Composable
internal fun SessionManagementRebootDialog(
    onDismiss: () -> Unit,
    onAction: (RebootMode) -> Unit,
) {
    SessionManagementCenteredDialog(
        title = ManagementTexts.Dialogs.ADVANCED_REBOOT.get(),
        onDismiss = onDismiss,
        leftButtonText = ManagementTexts.Dialogs.CANCEL.get(),
    ) {
        LazyColumn(
            modifier = Modifier.heightIn(max = ManagementDialogOptionListMaxHeight),
            contentPadding = PaddingValues(vertical = ManagementDialogOptionShadowPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(
                items = RebootMode.entries,
                key = { it.name },
            ) { mode ->
                ManagementDialogOptionRow(onClick = { onAction(mode) }) {
                    Text(
                        text = mode.label,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable

internal fun SessionManagementResolutionDialog(
    state: ResolutionDialogState,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit,
) {
    var width by remember(state) { mutableStateOf(state.width) }
    var height by remember(state) { mutableStateOf(state.height) }
    val isValid = width.trim().toIntOrNull() != null && height.trim().toIntOrNull() != null

    SessionManagementCenteredDialog(
        title = ManagementTexts.Dialogs.CHANGE_RESOLUTION.get(),
        onDismiss = onDismiss,
        leftButtonText = ManagementTexts.Dialogs.CANCEL.get(),
        rightButtonText = ManagementTexts.Dialogs.APPLY.get(),
        onRightButtonClick = { onConfirm(width.trim(), height.trim()) },
        rightButtonEnabled = isValid,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = width,
                onValueChange = { width = it },
                label = { Text(ManagementTexts.Dialogs.WIDTH.get()) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = height,
                onValueChange = { height = it },
                label = { Text(ManagementTexts.Dialogs.HEIGHT.get()) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
internal fun SessionManagementScreenshotDialog(
    state: ScreenshotPreviewState,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onSave: () -> Unit,
) {
    SessionManagementCenteredDialog(
        title = ManagementTexts.Dialogs.SCREENSHOT_READY.get(),
        onDismiss = onDismiss,
        leftButtonText = ManagementTexts.Dialogs.CANCEL.get(),
        rightButtonText = ManagementTexts.Dialogs.SAVE.get(),
        onRightButtonClick = onSave,
    ) {
        SessionManagementDialogMessage(
            ManagementTexts.Dialogs.SAVED_LOCAL_CACHE.format(state.file.absolutePath),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            MiuixTextButton(
                text = ManagementTexts.Dialogs.OPEN.get(),
                onClick = onOpen,
                colors =
                    MiuixButtonDefaults.textButtonColors(
                        color = Color.Transparent,
                        disabledColor = Color.Transparent,
                        textColor = MaterialTheme.colorScheme.primary,
                    ),
            )
        }
    }
}

@Composable
internal fun SessionManagementAnimationDialog(
    state: AnimationScaleDialogState,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String) -> Unit,
) {
    var windowScale by remember(state) { mutableStateOf(state.windowScale) }
    var transitionScale by remember(state) { mutableStateOf(state.transitionScale) }
    var durationScale by remember(state) { mutableStateOf(state.durationScale) }
    val isValid =
        windowScale.trim().toFloatOrNull() != null &&
            transitionScale.trim().toFloatOrNull() != null &&
            durationScale.trim().toFloatOrNull() != null

    SessionManagementCenteredDialog(
        title = ManagementTexts.Dialogs.ANIMATION_SCALE.get(),
        onDismiss = onDismiss,
        leftButtonText = ManagementTexts.Dialogs.CANCEL.get(),
        rightButtonText = ManagementTexts.Dialogs.APPLY.get(),
        onRightButtonClick = { onConfirm(windowScale.trim(), transitionScale.trim(), durationScale.trim()) },
        rightButtonEnabled = isValid,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = windowScale,
                onValueChange = { windowScale = it },
                label = { Text(ManagementTexts.Dialogs.WINDOW_ANIMATION_SCALE.get()) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = transitionScale,
                onValueChange = { transitionScale = it },
                label = { Text(ManagementTexts.Dialogs.TRANSITION_ANIMATION_SCALE.get()) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = durationScale,
                onValueChange = { durationScale = it },
                label = { Text(ManagementTexts.Dialogs.ANIMATOR_DURATION_SCALE.get()) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
internal fun SessionManagementStandbyDialog(
    onDismiss: () -> Unit,
    onAction: (StandbyAction) -> Unit,
) {
    SessionManagementCenteredDialog(
        title = ManagementTexts.Dialogs.SCREEN_STANDBY.get(),
        onDismiss = onDismiss,
        leftButtonText = ManagementTexts.Dialogs.CANCEL.get(),
    ) {
        LazyColumn(
            modifier = Modifier.heightIn(max = ManagementDialogOptionListMaxHeight),
            contentPadding = PaddingValues(vertical = ManagementDialogOptionShadowPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(
                items = StandbyAction.entries,
                key = { it.name },
            ) { action ->
                ManagementDialogOptionRow(onClick = { onAction(action) }) {
                    Text(
                        text = action.label,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
internal fun SessionManagementActivationDialog(
    refreshToken: Int,
    onDismiss: () -> Unit,
    onAction: (ActivationTarget) -> Unit,
    onUnavailable: (String) -> Unit,
) {
    val context = LocalContext.current
    val appInventory by produceState(
        initialValue = AppInventorySnapshot.loading(),
        key1 = refreshToken,
    ) {
        value = loadAppInventorySnapshot(context, includeSystemApps = false)
    }
    val targets = supportedActivationTargets(appInventory.packages.toSet())
    val inventoryByPackage =
        remember(appInventory.apps) {
            appInventory.apps.associateBy { it.packageName }
        }

    SessionManagementCenteredDialog(
        title = ManagementTexts.Dialogs.ACTIVATE_APP.get(),
        onDismiss = onDismiss,
        leftButtonText = ManagementTexts.Dialogs.CANCEL.get(),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = ManagementActivationDialogContentMaxHeight),
        ) {
            when {
                appInventory.isLoading -> {
                    SessionManagementActivationLoadingList()
                }

                appInventory.errorMessage != null -> {
                    SessionManagementDialogMessage(
                        text = appInventory.errorMessage ?: ManagementTexts.Dialogs.COULDN_T_LOAD_APP_LIST.get(),
                        modifier = Modifier.align(Alignment.Center),
                    )
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(vertical = ManagementDialogOptionShadowPadding),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(
                            items = targets,
                            key = { it.packageName },
                        ) { target ->
                            SessionManagementActivationTargetRow(
                                target = target,
                                inventoryEntry = inventoryByPackage[target.packageName],
                                onAction = onAction,
                                onUnavailable = onUnavailable,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ManagementDialogOptionCard(
    content: @Composable ColumnScope.() -> Unit,
) {
    MiuixCard(
        cornerRadius = ManagementDialogOptionCornerRadius,
        content = content,
    )
}

@Composable
private fun SessionManagementActivationLoadingList() {
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(vertical = ManagementDialogOptionShadowPadding),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        userScrollEnabled = false,
    ) {
        items(4) {
            ManagementDialogOptionCard {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.background,
                    ) {
                        Box(modifier = Modifier.size(40.dp))
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.background,
                        ) {
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxWidth(0.58f)
                                        .height(18.dp),
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.background,
                        ) {
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxWidth(0.42f)
                                        .height(14.dp),
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.background,
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .width(54.dp)
                                    .height(22.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionManagementActivationTargetRow(
    target: ActivationTarget,
    inventoryEntry: AppInventoryEntry?,
    onAction: (ActivationTarget) -> Unit,
    onUnavailable: (String) -> Unit,
) {
    val context = LocalContext.current
    val installed = target.command.isNotBlank() && inventoryEntry != null
    val presentation by produceState(
        initialValue =
            RemoteAppPresentation(
                title =
                    inventoryEntry?.let { SessionManagementAppCache.appTitle(it.packageName, it.appTitle) }
                        ?: target.label,
                icon = inventoryEntry?.let { SessionManagementAppCache.cachedIcon(it.packageName) },
            ),
        key1 = inventoryEntry?.packageName,
        key2 = inventoryEntry?.apkPath,
    ) {
        if (inventoryEntry != null) {
            value = loadCachedAppPresentation(context, inventoryEntry, packageNameOnlyMode = false)
        }
    }
    val title = if (installed) presentation.title else target.label

    ManagementDialogOptionCard {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(ManagementDialogOptionCornerRadius))
                    .clickable {
                        if (installed) {
                            onAction(target)
                        } else {
                            onUnavailable(target.label)
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SessionManagementAppAvatar(
                    packageName = target.packageName,
                    appTitle = title,
                    isSystemApp = inventoryEntry?.isSystemApp == true,
                    iconBitmap = if (installed) presentation.icon else null,
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = target.packageName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            SessionManagementUtilityBadge(
                text = if (installed) ManagementTexts.Dialogs.INSTALLED.get() else ManagementTexts.Dialogs.NOT_INSTALLED.get(),
                accent = if (installed) MaterialTheme.colorScheme.primary else Color.Unspecified,
                available = installed,
            )
        }
    }
}

@Composable
private fun ManagementDialogOptionRow(
    onClick: () -> Unit,
    content: @Composable RowScope.() -> Unit,
) {
    ManagementDialogOptionCard {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(ManagementDialogOptionCornerRadius))
                    .clickable(onClick = onClick)
                    .padding(horizontal = 14.dp, vertical = 14.dp),
            content = content,
        )
    }
}

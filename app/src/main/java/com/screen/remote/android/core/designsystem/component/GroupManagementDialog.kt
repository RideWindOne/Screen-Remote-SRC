package com.screen.remote.android.core.designsystem.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.screen.remote.android.core.designsystem.component.tree.TreeActions
import com.screen.remote.android.core.designsystem.component.tree.TreeNodeItemForManagement
import com.screen.remote.android.core.designsystem.component.tree.TreeRootItemForManagement
import com.screen.remote.android.core.designsystem.theme.ScreenRemoteMiuixTheme
import com.screen.remote.android.core.domain.model.DeviceGroup
import com.screen.remote.android.core.domain.model.ThemeMode
import com.screen.remote.android.core.i18n.CommonTexts
import com.screen.remote.android.core.i18n.SessionTexts
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.HorizontalDivider as MiuixHorizontalDivider
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.screen.remote.android.core.designsystem.component.IOSAlertDialog as AlertDialog

/**
 * 分组管理对话框（树形展示）
 */
@Composable
fun GroupManagementDialog(
    groups: List<DeviceGroup>,
    themeMode: ThemeMode,
    onDismiss: () -> Unit,
    onAddGroup: (name: String, parentPath: String) -> Unit,
    onUpdateGroup: (DeviceGroup) -> Unit,
    onDeleteGroup: (String) -> Unit,
) {
    val state = rememberGroupManagementDialogState()
    val treeNodes = remember(groups) {
        TreeActions.buildGroupTree(groups)
    }

    ScreenRemoteMiuixTheme(themeMode = themeMode) {
        DialogPage(
            title = SessionTexts.GROUP_MANAGE.get(),
            onDismiss = onDismiss,
            showBackButton = true,
            rightButtonText = SessionTexts.GROUP_ADD.get(),
            onRightButtonClick = state::startAdding,
            horizontalPadding = 0.dp,
        ) {
            MiuixCard(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .wrapContentHeight()
                        .padding(horizontal = 10.dp)
                        .padding(top = 8.dp),
            ) {
                LazyColumn {
                    item {
                        TreeRootItemForManagement(
                            hasChildren = treeNodes.isNotEmpty(),
                            isExpanded = "/" in state.expandedPaths,
                            onToggleExpand = { state.toggleExpanded("/") },
                        )
                    }

                    if ("/" in state.expandedPaths) {
                        items(treeNodes.size) { index ->
                            MiuixHorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                thickness = 0.5.dp,
                            )

                            TreeNodeItemForManagement(
                                node = treeNodes[index],
                                expandedPaths = state.expandedPaths,
                                onToggleExpand = state::toggleExpanded,
                                onEdit = state::startEditing,
                                onDelete = state::requestDelete,
                            )
                        }
                    }
                }
            }
        }

        if (state.showAddDialog) {
            key(state.editingGroup?.id ?: "new") {
                AddGroupDialog(
                    groups = groups,
                    initialName = state.editingGroup?.name ?: "",
                    initialParentPath = state.editingGroup?.parentPath ?: "/",
                    isEditMode = state.editingGroup != null,
                    onConfirm = { name, parentPath ->
                        val editingGroup = state.editingGroup
                        if (editingGroup != null) {
                            val path = if (parentPath == "/") "/$name" else "$parentPath/$name"
                            onUpdateGroup(
                                editingGroup.copy(
                                    name = name,
                                    path = path,
                                    parentPath = parentPath,
                                ),
                            )
                        } else {
                            onAddGroup(name, parentPath)
                        }
                        state.dismissAddDialog()
                    },
                    onDismiss = state::dismissAddDialog,
                )
            }
        }

        state.groupToDelete?.let { group ->
            AlertDialog(
                onDismissRequest = state::dismissDeleteDialog,
                containerColor = MiuixTheme.colorScheme.surface,
                icon = {
                    Icon(
                        Icons.Default.Warning,
                        contentDescription = null,
                        tint = com.screen.remote.android.core.common.AppColors.warning,
                        modifier = Modifier.size(48.dp),
                    )
                },
                title = { MiuixText(SessionTexts.GROUP_CONFIRM_DELETE.get()) },
                text = {
                    MiuixText(
                        String.format(
                            SessionTexts.GROUP_CONFIRM_DELETE_MESSAGE.get(),
                            group.name,
                        ),
                    )
                },
                confirmButton = {
                    MiuixTextButton(
                        text = SessionTexts.GROUP_DELETE.get(),
                        onClick = {
                            onDeleteGroup(group.id)
                            state.dismissDeleteDialog()
                        },
                        colors = MiuixButtonDefaults.textButtonColors(
                            color = com.screen.remote.android.core.common.AppColors.warning,
                            disabledColor = com.screen.remote.android.core.common.AppColors.warning.copy(alpha = 0.38f),
                            textColor = androidx.compose.ui.graphics.Color.White,
                        ),
                    )
                },
                dismissButton = {
                    MiuixTextButton(
                        text = CommonTexts.BUTTON_CANCEL.get(),
                        onClick = state::dismissDeleteDialog,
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
}

@Composable
internal fun rememberGroupManagementDialogState(): GroupManagementDialogState =
    remember { GroupManagementDialogState() }

@Stable
internal class GroupManagementDialogState {
    var showAddDialog by mutableStateOf(false)
    var editingGroup by mutableStateOf<DeviceGroup?>(null)
    var groupToDelete by mutableStateOf<DeviceGroup?>(null)
    var expandedPaths by mutableStateOf(setOf<String>())
    fun startAdding() {
        editingGroup = null
        showAddDialog = true
    }

    fun startEditing(group: DeviceGroup) {
        editingGroup = group
        showAddDialog = true
    }

    fun requestDelete(group: DeviceGroup) {
        groupToDelete = group
    }

    fun dismissAddDialog() {
        showAddDialog = false
        editingGroup = null
    }

    fun dismissDeleteDialog() {
        groupToDelete = null
    }

    fun toggleExpanded(path: String) {
        expandedPaths =
            if (path in expandedPaths) {
                expandedPaths - path
            } else {
                expandedPaths + path
            }
    }
}

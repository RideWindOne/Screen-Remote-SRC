package com.screen.remote.android.feature.settings.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.screen.remote.android.core.common.AppColors
import com.screen.remote.android.core.common.AppDimens
import com.screen.remote.android.core.common.IosDesignTokens
import com.screen.remote.android.core.common.manager.LogManager
import com.screen.remote.android.core.common.manager.rememberText
import com.screen.remote.android.core.designsystem.component.DialogPage
import com.screen.remote.android.core.designsystem.component.LogFileItem
import com.screen.remote.android.core.designsystem.component.LogViewerDialog
import com.screen.remote.android.core.designsystem.component.SectionTitle
import com.screen.remote.android.core.designsystem.component.formatFileSize
import com.screen.remote.android.core.designsystem.theme.ScreenRemoteMiuixTheme
import com.screen.remote.android.core.domain.model.ThemeMode
import com.screen.remote.android.core.i18n.CommonTexts
import com.screen.remote.android.core.i18n.LogTexts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.screen.remote.android.core.designsystem.component.IOSAlertDialog as AlertDialog

/**
 * 日志管理屏幕
 *
 * 功能：
 * - 日志文件统计（文件数量、总大小、当前日志大小）
 * - 快捷操作（清除旧日志，保留当前）
 * - 日志文件列表（查看、删除）
 * - 日志查看器（搜索、按 TAG 筛选、分享）
 */
@Composable
fun LogManagementScreen(
    themeMode: ThemeMode,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var logFiles by remember { mutableStateOf<List<File>>(emptyList()) }
    var totalSize by remember { mutableLongStateOf(0L) }
    var currentLogSize by remember { mutableLongStateOf(0L) }
    var fileCount by remember { mutableIntStateOf(0) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var selectedFile by remember { mutableStateOf<File?>(null) }
    var showLogViewer by remember { mutableStateOf(false) }

    val txtTitle = rememberText(LogTexts.LOG_MANAGEMENT_TITLE)

    fun loadLogFiles() {
        scope.launch {
            withContext(Dispatchers.IO) {
                logFiles = LogManager.getLogFiles()
                totalSize = LogManager.getTotalLogSize()
                fileCount = logFiles.size
                currentLogSize = logFiles.firstOrNull()?.length() ?: 0L
            }
        }
    }

    LaunchedEffect(Unit) {
        loadLogFiles()
    }

    ScreenRemoteMiuixTheme(themeMode = themeMode) {
        DialogPage(
            title = txtTitle,
            onDismiss = onDismiss,
            showBackButton = true,
            trailingContent = {
                MiuixTextButton(
                    text = LogTexts.LOG_REFRESH_BUTTON.get(),
                    onClick = { loadLogFiles() },
                    minWidth = 48.dp,
                    minHeight = 40.dp,
                    insideMargin = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    colors =
                        ButtonDefaults.textButtonColors(
                            color = Color.Transparent,
                            disabledColor = Color.Transparent,
                            textColor = MiuixTheme.colorScheme.primary,
                        ),
                )
            },
            enableScroll = true,
            verticalSpacing = 10.dp,
        ) {
            // 日志文件统计
            LogSection(title = LogTexts.LOG_STATS_TITLE.get()) {
                LogStatItem(
                    label = LogTexts.LOG_FILE_COUNT.get() + "：",
                    value = fileCount.toString(),
                )
                LogDivider()
                LogStatItem(
                    label = LogTexts.LOG_TOTAL_SIZE.get() + "：",
                    value = formatFileSize(totalSize),
                )
                LogDivider()
                LogStatItem(
                    label = LogTexts.LOG_CURRENT_SIZE.get() + "：",
                    value = formatFileSize(currentLogSize),
                )
            }

            // 快捷操作
            LogSection(title = LogTexts.LOG_QUICK_ACTIONS.get()) {
                BasicComponent(
                    title = LogTexts.LOG_CLEAR_OLD_LOGS.get(),
                    summary = LogTexts.LOG_KEEP_CURRENT_ONLY.get(),
                    modifier = Modifier.height(AppDimens.listItemHeight),
                    insideMargin = PaddingValues(horizontal = IosDesignTokens.standardHorizontalPadding),
                    titleColor = BasicComponentDefaults.titleColor(color = AppColors.warning),
                    startAction = {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = null,
                            tint = AppColors.warning,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                    onClick = {
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                LogManager.clearOldLogs()
                            }
                            loadLogFiles()
                        }
                    },
                )
            }

            // 日志文件列表
            if (logFiles.isNotEmpty()) {
                LogSection(title = LogTexts.LOG_FILES_SECTION.get()) {
                    logFiles.forEach { file ->
                        LogFileItem(
                            file = file,
                            isCurrent = file == logFiles.firstOrNull(),
                            onView = {
                                selectedFile = file
                                showLogViewer = true
                            },
                            onDelete = {
                                selectedFile = file
                                showDeleteDialog = true
                            },
                        )
                    }
                }
            }
            LogDivider()
        }

        // 删除确认对话框
        if (showDeleteDialog && selectedFile != null) {
            AlertDialog(
                onDismissRequest = { showDeleteDialog = false },
                containerColor = MiuixTheme.colorScheme.surface,
                title = { MiuixText(LogTexts.LOG_DELETE_CONFIRM_TITLE.get()) },
                text = {
                    MiuixText(
                        LogTexts.LOG_DELETE_CONFIRM_MESSAGE
                            .get()
                            .replace("%s", selectedFile?.name ?: ""),
                    )
                },
                confirmButton = {
                    MiuixTextButton(
                        text = LogTexts.LOG_DELETE_BUTTON.get(),
                        onClick = {
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    selectedFile?.let { LogManager.deleteLogFile(it) }
                                }
                                loadLogFiles()
                                showDeleteDialog = false
                            }
                        },
                        colors = ButtonDefaults.textButtonColors(
                            color = Color.Transparent,
                            disabledColor = Color.Transparent,
                            textColor = AppColors.warning,
                        ),
                    )
                },
                dismissButton = {
                    MiuixTextButton(
                        text = CommonTexts.BUTTON_CANCEL.get(),
                        onClick = { showDeleteDialog = false },
                        colors = ButtonDefaults.textButtonColors(
                            color = Color.Transparent,
                            disabledColor = Color.Transparent,
                            textColor = MiuixTheme.colorScheme.primary,
                        ),
                    )
                },
            )
        }

        // 日志查看器
        if (showLogViewer && selectedFile != null) {
            LogViewerDialog(
                file = selectedFile!!,
                onDismiss = { showLogViewer = false },
            )
        }
    }
}

/**
 * 日志区域容器
 */
@Composable
private fun LogSection(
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

/**
 * 日志统计项
 */
@Composable
private fun LogStatItem(
    label: String,
    value: String,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(AppDimens.listItemHeight)
                .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MiuixText(
            text = label,
            style = MiuixTheme.textStyles.headline1,
        )
        MiuixText(
            text = value,
            style = MiuixTheme.textStyles.headline1,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun LogDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = IosDesignTokens.standardHorizontalPadding),
        thickness = 0.5.dp,
    )
}

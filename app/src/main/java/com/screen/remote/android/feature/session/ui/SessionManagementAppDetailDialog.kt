package com.screen.remote.android.feature.session.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.screen.remote.android.core.designsystem.component.AppDivider
import com.screen.remote.android.core.i18n.ManagementTexts

private val AppsInfoCardHorizontalPadding = 14.dp
private val AppsInfoCardVerticalPadding = 16.dp
private val AppsDetailLabelWidth = 92.dp
private val AppsDetailRowMinHeight = 38.dp
private val AppsDetailDividerInset = 110.dp
private val AppsDetailContentHeight = 344.dp

@Composable
internal fun SessionManagementAppDetailDialog(
    entry: AppInventoryEntry,
    isRunning: Boolean,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val detail by produceState(
        initialValue = SessionManagementAppCache.cachedAppDetail(entry.packageName) ?: AppDetailSnapshot.loading(entry),
        key1 = entry.packageName,
    ) {
        value = loadAppDetailSnapshot(context, entry)
    }
    val iconBitmap = SessionManagementAppCache.cachedIcon(entry.packageName)

    SessionManagementCenteredDialog(
        title = ManagementTexts.Apps.APP_DETAILS.get(),
        onDismiss = onDismiss,
        widthRatio = SessionManagementContentWidthFraction,
    ) {
        SessionManagementAppDialogHeader(
            appTitle = detail.appTitle,
            packageName = detail.packageName,
            isSystemApp = detail.isSystemApp,
            isEnabled = entry.isEnabled,
            isRunning = isRunning,
            iconBitmap = iconBitmap,
            showPackageName = false,
        )
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(AppsDetailContentHeight),
        ) {
            SessionManagementAppDetailContent(detail, isRunning)
        }
    }
}

@Composable

private fun SessionManagementInfoLoadingCard(labels: List<String>) {
    SessionManagementDialogCard {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(
                        horizontal = AppsInfoCardHorizontalPadding,
                        vertical = AppsInfoCardVerticalPadding,
                    ),
            verticalArrangement = Arrangement.Top,
        ) {
            labels.forEachIndexed { index, label ->
                SessionManagementInfoPlaceholderRow(
                    label = label,
                    labelWidth = AppsDetailLabelWidth,
                    rowMinHeight = AppsDetailRowMinHeight,
                )
                if (index != labels.lastIndex) {
                    AppDivider(modifier = Modifier.padding(start = AppsDetailDividerInset))
                }
            }
        }
    }
}

@Composable
private fun SessionManagementAppDetailContent(
    detail: AppDetailSnapshot,
    isRunning: Boolean,
) {
    val context = LocalContext.current
    when {
        detail.isLoading -> {
            SessionManagementInfoLoadingCard(
                labels =
                    listOf(
                        ManagementTexts.Apps.PACKAGE.get(),
                        ManagementTexts.Apps.APK_SIZE.get(),
                        ManagementTexts.Apps.VERSION.get(),
                        ManagementTexts.Apps.VERSION_CODE.get(),
                        ManagementTexts.Apps.NATIVE_ABIS.get(),
                        ManagementTexts.Apps.UID.get(),
                        ManagementTexts.Apps.RUNNING_STATE.get(),
                        ManagementTexts.Apps.ENABLED_STATE.get(),
                        ManagementTexts.Apps.SYSTEM_APP.get(),
                        ManagementTexts.Apps.MIN_SDK.get(),
                        ManagementTexts.Apps.TARGET_SDK.get(),
                        ManagementTexts.Apps.APK_PATH.get(),
                        ManagementTexts.Apps.FIRST_INSTALLED.get(),
                        ManagementTexts.Apps.LAST_UPDATED.get(),
                    ),
            )
        }

        detail.errorMessage != null -> {
            SessionManagementNoteCard(
                title = ManagementTexts.Apps.COULDN_T_LOAD_APP_DETAILS.get(),
                text = detail.errorMessage,
            )
        }

        else -> {
            val detailItems =
                listOf(
                    AppDetailItem(ManagementTexts.Apps.PACKAGE.get(), detail.packageName, useSmallText = true),
                    AppDetailItem(ManagementTexts.Apps.APK_SIZE.get(), detail.apkSize, fieldName = "apkSizeBytes"),
                    AppDetailItem(ManagementTexts.Apps.VERSION.get(), detail.versionName, fieldName = "versionName"),
                    AppDetailItem(
                        ManagementTexts.Apps.VERSION_CODE.get(),
                        detail.versionCode,
                        fieldName = "versionCode"
                    ),
                    AppDetailItem(ManagementTexts.Apps.NATIVE_ABIS.get(), detail.nativeAbis, fieldName = "nativeAbis"),
                    AppDetailItem(ManagementTexts.Apps.UID.get(), detail.uid, fieldName = "uid"),
                    AppDetailItem(
                        ManagementTexts.Apps.RUNNING_STATE.get(),
                        if (isRunning) ManagementTexts.Apps.RUNNING.get() else ManagementTexts.Apps.NOT_RUNNING.get(),
                    ),
                    AppDetailItem(
                        ManagementTexts.Apps.ENABLED_STATE.get(),
                        if (detail.isEnabled) ManagementTexts.Apps.ENABLED.get() else ManagementTexts.Apps.DISABLED.get(),
                        fieldName = "enabled",
                    ),
                    AppDetailItem(
                        ManagementTexts.Apps.SYSTEM_APP.get(),
                        if (detail.isSystemApp) ManagementTexts.Apps.YES.get() else ManagementTexts.Apps.NO.get(),
                        fieldName = "systemApp"
                    ),
                    AppDetailItem(ManagementTexts.Apps.MIN_SDK.get(), detail.minSdk, fieldName = "minSdk"),
                    AppDetailItem(ManagementTexts.Apps.TARGET_SDK.get(), detail.targetSdk, fieldName = "targetSdk"),
                    AppDetailItem(
                        ManagementTexts.Apps.APK_PATH.get(),
                        detail.apkPath,
                        useSmallText = true,
                        fieldName = "sourceDir"
                    ),
                    AppDetailItem(
                        ManagementTexts.Apps.FIRST_INSTALLED.get(),
                        detail.firstInstallTime,
                        useSmallText = true,
                        fieldName = "firstInstallTime"
                    ),
                    AppDetailItem(
                        ManagementTexts.Apps.LAST_UPDATED.get(),
                        detail.lastUpdateTime,
                        useSmallText = true,
                        fieldName = "lastUpdateTime"
                    ),
                ).map { item ->
                    val issue = item.fieldName?.let(detail.fieldErrors::get)
                    val issueLabel =
                        when {
                            item.fieldName == null || !detail.fieldErrors.containsKey(item.fieldName) -> null
                            issue.isNullOrBlank() -> ManagementTexts.Apps.FIELD_NOT_REPORTED.get()
                            else -> ManagementTexts.Apps.FIELD_READ_FAILED.format(issue)
                        }
                    item.copy(
                        value =
                            when {
                                item.value.isNotBlank() && issueLabel != null -> "${item.value} · $issueLabel"
                                item.value.isNotBlank() -> item.value
                                issueLabel != null -> issueLabel
                                else -> ManagementTexts.Apps.NOT_AVAILABLE.get()
                            },
                    )
                }
            SessionManagementDialogCard {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(
                                horizontal = AppsInfoCardHorizontalPadding,
                                vertical = AppsInfoCardVerticalPadding,
                            ),
                    verticalArrangement = Arrangement.Top,
                ) {
                    detailItems.forEachIndexed { index, item ->
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (index == 0) {
                                            Modifier.combinedClickable(
                                                onClick = {},
                                                onLongClickLabel = ManagementTexts.Apps.COPY_PACKAGE_NAME.get(),
                                                onLongClick = {
                                                    val clipboard =
                                                        context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                    clipboard.setPrimaryClip(
                                                        ClipData.newPlainText(
                                                            ManagementTexts.Apps.APP_PACKAGE_NAME.get(),
                                                            detail.packageName,
                                                        ),
                                                    )
                                                    Toast
                                                        .makeText(
                                                            context,
                                                            ManagementTexts.Apps.PACKAGE_NAME_COPIED.get(),
                                                            Toast.LENGTH_SHORT,
                                                        ).show()
                                                },
                                            )
                                        } else {
                                            Modifier
                                        },
                                    ),
                        ) {
                            SessionManagementInfoRow(
                                label = item.label,
                                value = item.value,
                                labelWidth = AppsDetailLabelWidth,
                                rowMinHeight = AppsDetailRowMinHeight,
                                valueTextStyle =
                                    if (item.useSmallText) {
                                        MaterialTheme.typography.bodySmall
                                    } else {
                                        MaterialTheme.typography.bodyMedium
                                    },
                                valueMaxLines = 1,
                            )
                        }
                        if (index != detailItems.lastIndex) {
                            AppDivider(modifier = Modifier.padding(start = AppsDetailDividerInset))
                        }
                    }
                }
            }
        }
    }
}

private data class AppDetailItem(
    val label: String,
    val value: String,
    val useSmallText: Boolean = false,
    val fieldName: String? = null,
)

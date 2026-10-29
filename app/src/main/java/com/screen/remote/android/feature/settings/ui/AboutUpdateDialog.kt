package com.screen.remote.android.feature.settings.ui

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.screen.remote.android.R
import com.screen.remote.android.core.common.AppColors
import com.screen.remote.android.core.common.AppConstants
import com.screen.remote.android.core.common.AppDimens
import com.screen.remote.android.core.common.AppTextSizes
import com.screen.remote.android.core.common.IosDesignTokens
import com.screen.remote.android.core.data.datastore.PreferencesManager
import com.screen.remote.android.core.designsystem.component.DialogPage
import com.screen.remote.android.core.designsystem.component.HelpIcon
import com.screen.remote.android.core.designsystem.component.IOSSwitch
import com.screen.remote.android.core.designsystem.theme.ScreenRemoteMiuixTheme
import com.screen.remote.android.core.domain.model.ThemeMode
import com.screen.remote.android.core.i18n.CommonTexts
import com.screen.remote.android.core.i18n.SettingsTexts
import com.screen.remote.android.core.telemetry.TelemetryJournal
import com.screen.remote.android.core.telemetry.TelemetryManager
import com.screen.remote.android.core.telemetry.TelemetryPreferences
import com.screen.remote.android.core.update.AppUpdateDownloader
import com.screen.remote.android.core.update.DownloadedUpdate
import com.screen.remote.android.core.update.GitHubReleaseInfo
import com.screen.remote.android.core.update.GitHubReleaseUpdateChecker
import com.screen.remote.android.core.update.selectApkAsset
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.HorizontalDivider as MiuixHorizontalDivider
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme

private const val RELEASES_URL = "https://github.com/XRSec/Screen-Remote/releases"


@Composable
internal fun UpdateAvailableDialog(
    release: GitHubReleaseInfo,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val downloader = remember(context) { AppUpdateDownloader(context.applicationContext) }
    val preferencesManager = remember(context) { PreferencesManager(context.applicationContext) }
    val asset = remember(release) { selectApkAsset(release, Build.SUPPORTED_ABIS.toList()) }
    var downloadProgress by remember { mutableStateOf<Int?>(null) }
    var downloadJob by remember { mutableStateOf<Job?>(null) }
    var pendingUpdate by remember { mutableStateOf<DownloadedUpdate?>(null) }
    val installPermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            val update = pendingUpdate ?: return@rememberLauncherForActivityResult
            if (AppUpdateDownloader.canInstallPackages(context)) {
                AppUpdateDownloader.install(context, update)
                pendingUpdate = null
                onDismiss()
            } else {
                Toast.makeText(context, SettingsTexts.ABOUT_UPDATE_INSTALL_PERMISSION.get(), Toast.LENGTH_LONG).show()
            }
        }

    fun installOrRequestPermission(update: DownloadedUpdate) {
        if (AppUpdateDownloader.canInstallPackages(context)) {
            AppUpdateDownloader.install(context, update)
            onDismiss()
        } else {
            pendingUpdate = update
            installPermissionLauncher.launch(AppUpdateDownloader.unknownSourcesSettingsIntent(context))
        }
    }

    fun startDownload() {
        if (downloadJob != null) return
        if (asset == null) {
            Toast.makeText(context, SettingsTexts.ABOUT_UPDATE_NO_APK.get(), Toast.LENGTH_LONG).show()
            return
        }
        downloadJob =
            scope.launch {
                try {
                    val update = downloader.download(asset) { downloadProgress = it }
                    installOrRequestPermission(update)
                } catch (_: CancellationException) {
                    // The user explicitly cancelled the download.
                } catch (_: Exception) {
                    Toast.makeText(context, SettingsTexts.ABOUT_UPDATE_DOWNLOAD_FAILED.get(), Toast.LENGTH_LONG).show()
                } finally {
                    downloadJob = null
                    downloadProgress = null
                }
            }
    }

    com.screen.remote.android.core.designsystem.component.IOSAlertDialog(
        onDismissRequest = {
            downloadJob?.cancel()
            onDismiss()
        },
        containerColor = MiuixTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(AppDimens.WINDOW_WIDTH_SMALL_RATIO),
        title = {
            Text(
                text = SettingsTexts.ABOUT_UPDATE_AVAILABLE.get(),
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            MiuixCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 8.dp,
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    UpdateVersionRow(
                        label = SettingsTexts.ABOUT_UPDATE_CURRENT_VERSION.format(""),
                        version = AppConstants.APP_VERSION,
                        highlight = false,
                    )
                    MiuixHorizontalDivider(
                        color = MiuixTheme.colorScheme.dividerLine,
                        thickness = 0.5.dp,
                    )
                    UpdateVersionRow(
                        label = SettingsTexts.ABOUT_UPDATE_LATEST_VERSION.format(""),
                        version = release.tagName,
                        highlight = true,
                    )
                }
            }
        },
        confirmButton = {
            top.yukonga.miuix.kmp.basic.TextButton(
                text =
                    if (downloadJob != null) {
                        SettingsTexts.ABOUT_UPDATE_DOWNLOADING.format(
                            downloadProgress?.let { "$it%" } ?: "…",
                        )
                    } else {
                        SettingsTexts.ABOUT_UPDATE_DOWNLOAD_INSTALL.get()
                    },
                enabled = downloadJob == null,
                onClick = ::startDownload,
                minHeight = 36.dp,
                colors = top.yukonga.miuix.kmp.basic.ButtonDefaults.textButtonColors(
                    color = androidx.compose.ui.graphics.Color.Transparent,
                    disabledColor = androidx.compose.ui.graphics.Color.Transparent,
                    textColor = MiuixTheme.colorScheme.primary,
                ),
            )
        },
        dismissButton = {
            Row {
                if (downloadJob == null) {
                    top.yukonga.miuix.kmp.basic.TextButton(
                        text = SettingsTexts.ABOUT_UPDATE_SKIP.get(),
                        onClick = {
                            scope.launch {
                                preferencesManager.markUpdateVersionSkipped(release.tagName)
                                onDismiss()
                            }
                        },
                        minHeight = 36.dp,
                        colors = top.yukonga.miuix.kmp.basic.ButtonDefaults.textButtonColors(
                            color = androidx.compose.ui.graphics.Color.Transparent,
                            disabledColor = androidx.compose.ui.graphics.Color.Transparent,
                            textColor = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        ),
                    )
                }
                top.yukonga.miuix.kmp.basic.TextButton(
                    text =
                        if (downloadJob != null) {
                            SettingsTexts.ABOUT_UPDATE_CANCEL_DOWNLOAD.get()
                        } else {
                            SettingsTexts.ABOUT_UPDATE_OPEN_RELEASES.get()
                        },
                    onClick = {
                        if (downloadJob != null) {
                            downloadJob?.cancel()
                        } else {
                            val url = release.htmlUrl.ifBlank { RELEASES_URL }
                            context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
                            onDismiss()
                        }
                    },
                    minHeight = 36.dp,
                    colors = top.yukonga.miuix.kmp.basic.ButtonDefaults.textButtonColors(
                        color = androidx.compose.ui.graphics.Color.Transparent,
                        disabledColor = androidx.compose.ui.graphics.Color.Transparent,
                        textColor = MiuixTheme.colorScheme.primary,
                    ),
                )
            }
        },
    )
}

@Composable
internal fun UpdateVersionRow(
    label: String,
    version: String,
    highlight: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label.trimEnd('：', ':', ' '),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = version,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (highlight) FontWeight.SemiBold else FontWeight.Normal,
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
    }
}


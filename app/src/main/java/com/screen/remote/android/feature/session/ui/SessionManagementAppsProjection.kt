package com.screen.remote.android.feature.session.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.screen.remote.android.core.common.util.FilePickerHelper
import com.screen.remote.android.core.i18n.ManagementTexts
import com.screen.remote.android.infrastructure.adb.connection.installApkFromUri

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

internal enum class AppBatchAction {
    Enable,
    Disable,
    ForceStop,
    Uninstall,
}

internal val AppBatchAction.label: String
    get() =
        when (this) {
            AppBatchAction.Enable -> ManagementTexts.Apps.BATCH_ENABLE.get()
            AppBatchAction.Disable -> ManagementTexts.Apps.BATCH_DISABLE.get()
            AppBatchAction.ForceStop -> ManagementTexts.Apps.BATCH_FORCE_STOP.get()
            AppBatchAction.Uninstall -> ManagementTexts.Apps.BATCH_UNINSTALL.get()
        }

internal fun AppBatchAction.command(packageName: String): String =
    when (this) {
        AppBatchAction.Enable -> "pm enable $packageName"
        AppBatchAction.Disable -> "pm disable-user --user 0 $packageName"
        AppBatchAction.ForceStop -> "am force-stop $packageName"
        AppBatchAction.Uninstall -> "pm uninstall $packageName"
    }

internal fun packageActionFailure(output: String): String? {
    val normalized = output.trim()
    return normalized.takeIf {
        it.startsWith("Failure", ignoreCase = true) ||
            it.startsWith("Error", ignoreCase = true) ||
            it.contains("Unknown package", ignoreCase = true) ||
            it.contains("not installed", ignoreCase = true)
    }
}

internal suspend fun runPackageAction(
    command: String,
    successMessage: String,
): Result<String> =
    runShellAction(command, successMessage).mapCatching { output ->
        packageActionFailure(output)?.let(::error)
        output
    }

internal data class AppListProjectionRequest(
    val apps: List<AppInventoryEntry>,
    val selectedFilters: Set<AppListFilter>,
    val sort: AppListSort,
    val sortAscending: Boolean,
    val packageNameOnlyMode: Boolean,
    val normalizedSearchQuery: String,
    val presentationGeneration: Int,
)

internal data class AppListProjection(
    val request: AppListProjectionRequest? = null,
    val apps: List<AppInventoryEntry> = emptyList(),
)

@Stable
internal class SessionManagementAppOptionsState {
    var expanded by mutableStateOf(false)
        private set

    fun show() {
        expanded = true
    }

    fun dismiss() {
        expanded = false
    }
}

internal fun projectVisibleApps(request: AppListProjectionRequest): List<AppInventoryEntry> {
    val query = request.normalizedSearchQuery

    return request.apps
        .asSequence()
        .map { entry ->
            entry.copy(appTitle = resolveAppListTitle(entry, request.packageNameOnlyMode))
        }.filter { entry -> matchesSelectedAppFilters(entry, request.selectedFilters) }
        .filter { entry -> matchesAppSearch(entry, request.packageNameOnlyMode, query) }
        .sortedWith(
            appListComparator(request.sort, request.sortAscending),
        ).toList()
}

internal fun appListComparator(
    sort: AppListSort,
    ascending: Boolean,
): Comparator<AppInventoryEntry> {
    val comparator =
        when (sort) {
            AppListSort.Title -> {
                compareBy<AppInventoryEntry> { it.appTitle.lowercase(Locale.getDefault()) }
                    .thenBy { it.packageName.lowercase(Locale.getDefault()) }
            }

            AppListSort.Package -> {
                compareBy<AppInventoryEntry> { it.packageName.lowercase(Locale.getDefault()) }
                    .thenBy { it.appTitle.lowercase(Locale.getDefault()) }
            }

            AppListSort.EnabledState -> {
                compareBy<AppInventoryEntry> { it.isEnabled }
                    .thenBy { it.appTitle.lowercase(Locale.getDefault()) }
            }

            AppListSort.Size -> {
                compareBy<AppInventoryEntry> { it.apkSizeBytes ?: -1L }
                    .thenBy { it.appTitle.lowercase(Locale.getDefault()) }
            }
        }
    return if (ascending) comparator else Comparator { left, right -> comparator.compare(right, left) }
}

internal fun matchesSelectedAppFilters(
    entry: AppInventoryEntry,
    selectedFilters: Set<AppListFilter>,
): Boolean {
    val matchesSource =
        if (entry.isSystemApp) {
            AppListFilter.ShowSystemApps in selectedFilters
        } else {
            AppListFilter.ShowUserApps in selectedFilters
        }
    val matchesEnabledState =
        if (entry.isEnabled) {
            AppListFilter.ShowEnabledApps in selectedFilters
        } else {
            AppListFilter.ShowDisabledApps in selectedFilters
        }
    return matchesSource && matchesEnabledState
}

internal fun matchesAppSearch(
    entry: AppInventoryEntry,
    packageNameOnlyMode: Boolean,
    normalizedQuery: String,
): Boolean {
    if (normalizedQuery.isBlank()) return true
    if (entry.packageName.lowercase(Locale.getDefault()).contains(normalizedQuery)) return true
    return !packageNameOnlyMode &&
        resolveAppListTitle(entry, packageNameOnlyMode = false)
            .lowercase(Locale.getDefault())
            .contains(normalizedQuery)
}

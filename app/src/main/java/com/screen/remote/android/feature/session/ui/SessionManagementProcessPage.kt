package com.screen.remote.android.feature.session.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.screen.remote.android.core.i18n.ManagementTexts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

@Composable
internal fun SessionManagementProcessPage(
    modifier: Modifier = Modifier,
    snapshot: DeviceDashboardSnapshot,
    refreshToken: Int,
    cacheScopeKey: String,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var helperJar by remember(context) { mutableStateOf<File?>(null) }
    val expandedPackages = remember { androidx.compose.runtime.mutableStateMapOf<String, Boolean>() }
    val appPresentationVersions = remember { androidx.compose.runtime.mutableStateMapOf<String, Int>() }
    var appPresentationGeneration by remember { mutableIntStateOf(0) }
    var actionProgress by remember { mutableStateOf<String?>(null) }
    var actionResult by remember { mutableStateOf<String?>(null) }
    val helperReady = helperJar != null
    var cacheReady by remember(cacheScopeKey) { mutableStateOf(false) }
    var searchQuery by remember(refreshToken) { mutableStateOf("") }
    var submittedSearchQuery by remember(refreshToken) { mutableStateOf("") }
    var processSnapshot by remember { mutableStateOf(ProcessListSnapshot.loading()) }
    var processMemorySnapshot by remember {
        mutableStateOf(
            ProcessMemorySnapshot(
                totalBytes = parseDisplayBytes(snapshot.memoryTotal),
                availableBytes = parseDisplayBytes(snapshot.memoryAvailable),
            ),
        )
    }
    var processRefreshing by remember { mutableStateOf(true) }

    LaunchedEffect(context, cacheScopeKey) {
        SessionManagementAppCache.prepareForSession(context, cacheScopeKey)
        cacheReady = true
        helperJar = withContext(Dispatchers.IO) { ensureLocalDadbHelperJar(context) }
    }

    LaunchedEffect(cacheReady, helperJar, refreshToken) {
        val localHelperJar = helperJar
        if (!cacheReady || localHelperJar == null) return@LaunchedEffect
        val canKeepCurrentContent = processSnapshot.entries.isNotEmpty() && processSnapshot.errorMessage == null
        processRefreshing = true
        // These commands share one ADB shell transport. Keep the helper response contiguous so
        // meminfo output cannot be interleaved into the tab-delimited process protocol.
        val nextSnapshot = loadProcessListSnapshot(localHelperJar)
        val nextMemorySnapshot = loadProcessMemorySnapshot()
        processRefreshing = false
        nextMemorySnapshot?.let { processMemorySnapshot = it }
        if (nextSnapshot.errorMessage != null && canKeepCurrentContent) {
            actionResult = nextSnapshot.errorMessage
        } else {
            processSnapshot = nextSnapshot
        }
    }

    LaunchedEffect(snapshot.memoryTotal, snapshot.memoryAvailable) {
        val totalBytes = parseDisplayBytes(snapshot.memoryTotal)
        val availableBytes = parseDisplayBytes(snapshot.memoryAvailable)
        if (totalBytes != null || availableBytes != null) {
            processMemorySnapshot =
                ProcessMemorySnapshot(
                    totalBytes = totalBytes,
                    availableBytes = availableBytes,
                )
        }
    }

    val totalMemoryBytes = processMemorySnapshot.totalBytes
    val availableMemoryBytes = processMemorySnapshot.availableBytes
    val usedMemoryBytes =
        if (totalMemoryBytes != null && availableMemoryBytes != null) {
            (totalMemoryBytes - availableMemoryBytes).coerceAtLeast(0L)
        } else {
            null
        }
    val progress =
        if (totalMemoryBytes != null && totalMemoryBytes > 0 && usedMemoryBytes != null) {
            usedMemoryBytes.toFloat() / totalMemoryBytes.toFloat()
        } else {
            0f
        }
    val processEntries = processSnapshot.entries
    val appCacheRevision = SessionManagementAppCache.revision()
    val processInventoryEntries =
        remember(processEntries, appCacheRevision) {
            val inventoryByPackage =
                SessionManagementAppCache.snapshot()
                    ?.apps
                    .orEmpty()
                    .associateBy(AppInventoryEntry::packageName)
            processEntries.map { process ->
                val inventoryEntry = inventoryByPackage[process.packageName]
                process.toAppInventoryEntry().copy(
                    versionCode = inventoryEntry?.versionCode ?: 0L,
                    versionName = inventoryEntry?.versionName.orEmpty(),
                    lastUpdateTime = inventoryEntry?.lastUpdateTime ?: 0L,
                )
            }
        }
    val normalizedSearchQuery by remember {
        derivedStateOf { submittedSearchQuery.trim().lowercase(Locale.getDefault()) }
    }
    val visibleEntries =
        remember(processEntries, normalizedSearchQuery, appPresentationGeneration) {
            projectVisibleProcesses(
                entries = processEntries,
                normalizedSearchQuery = normalizedSearchQuery,
            )
        }
    val appProcessCount by remember {
        derivedStateOf { processSnapshot.entries.sumOf { 1 + it.children.size } }
    }

    LaunchedEffect(helperReady, processInventoryEntries) {
        if (processEntries.isEmpty()) {
            return@LaunchedEffect
        }
        runCatching {
            val warmedPackages = warmCachedAppPresentations(
                context = context,
                entries = processInventoryEntries,
                packageNameOnlyMode = false,
            )
            if (warmedPackages.isNotEmpty()) {
                Snapshot.withMutableSnapshot {
                    warmedPackages.forEach { packageName ->
                        appPresentationVersions[packageName] = (appPresentationVersions[packageName] ?: 0) + 1
                    }
                    appPresentationGeneration += 1
                }
            }
            val readyHelperJar = helperJar
            if (!helperReady || readyHelperJar == null) {
                return@runCatching
            }
            prefetchAppIconsWithHelper(
                context = context,
                entries = processInventoryEntries,
                helperJar = readyHelperJar,
            ) { updatedPackages ->
                if (updatedPackages.isNotEmpty()) {
                    Snapshot.withMutableSnapshot {
                        updatedPackages.forEach { packageName ->
                            appPresentationVersions[packageName] = (appPresentationVersions[packageName] ?: 0) + 1
                        }
                        appPresentationGeneration += 1
                    }
                }
            }
        }
    }

    fun stopProcess(entry: ProcessEntry) {
        actionProgress = ManagementTexts.Processes.STOPPING.format(entry.appTitle)
        scope.launch {
            val result =
                runCatching {
                    val connection = SessionManagementAdbConnection.current()
                        ?: error(ManagementTexts.Processes.NO_ADB_CONNECTION_AVAILABLE.get())
                    connection
                        .executeShell("am force-stop ${entry.packageName}", retryOnFailure = false)
                        .getOrThrow()
                    ManagementTexts.Processes.TRIED_STOP_PROCESSES.format(entry.packageName)
                }
            actionProgress = null
            actionResult = result.getOrNull() ?: (result.exceptionOrNull()?.message
                ?: ManagementTexts.Processes.COULDN_T_STOP_PROCESS.get())
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding =
                PaddingValues(
                    top = SessionManagementPageInnerTopPadding,
                    bottom = SessionManagementPageInnerBottomPadding,
                ),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            item {
                SessionManagementProcessMemoryCard(
                    memoryTotal = totalMemoryBytes?.let(::formatBytes).orEmpty(),
                    usedMemory = usedMemoryBytes?.let(::formatBytes) ?: "--",
                    availableMemory = availableMemoryBytes?.let(::formatBytes) ?: "--",
                    appProcessCount = if (processEntries.isEmpty()) "--" else appProcessCount.toString(),
                    progress = progress,
                )
            }
            item {
                Box(modifier = Modifier.height(14.dp))
            }

            when {
                processSnapshot.isLoading -> {
                    item {
                        SessionManagementProcessListHeader(
                            entries = emptyList(),
                            searchQuery = searchQuery,
                            onSearchQueryChange = { searchQuery = it },
                            onSearch = { submittedSearchQuery = it.trim() },
                        )
                    }
                    item {
                        Box(modifier = Modifier.height(14.dp))
                    }
                    repeat(6) { index ->
                        item(key = "process-placeholder-$index") {
                            SessionManagementVirtualizedPanelRow(
                                index = index,
                                totalCount = 6,
                                dividerInsetStart = 66.dp,
                            ) {
                                SessionManagementProcessPlaceholderRow()
                            }
                        }
                    }
                }

                processSnapshot.errorMessage != null -> {
                    item {
                        SessionManagementNoteCard(
                            title = ManagementTexts.Processes.COULDN_T_LOAD_PROCESSES.get(),
                            text = processSnapshot.errorMessage
                                ?: ManagementTexts.Processes.COULDN_T_LOAD_PROCESS_LIST.get(),
                        )
                    }
                }

                else -> {
                    item {
                        SessionManagementProcessListHeader(
                            entries = visibleEntries,
                            searchQuery = searchQuery,
                            onSearchQueryChange = { searchQuery = it },
                            onSearch = { submittedSearchQuery = it.trim() },
                        )
                    }
                    item {
                        Box(modifier = Modifier.height(12.dp))
                    }
                    if (visibleEntries.isEmpty()) {
                        item {
                            SessionManagementNoteCard(
                                title = ManagementTexts.Processes.NO_RESULTS.get(),
                                text =
                                    if (processEntries.isEmpty()) {
                                        ManagementTexts.Processes.THERE_NO_APP_PROCESSES_SHOW.get()
                                    } else {
                                        ManagementTexts.Processes.TRY_DIFFERENT_KEYWORD.get()
                                    },
                            )
                        }
                    } else {
                        itemsIndexed(
                            items = visibleEntries,
                            key = { _, entry -> entry.packageName },
                        ) { index, entry ->
                            val expanded = expandedPackages[entry.packageName] == true
                            SessionManagementVirtualizedPanelRow(
                                index = index,
                                totalCount = visibleEntries.size,
                                dividerInsetStart = 66.dp,
                            ) {
                                SessionManagementProcessRow(
                                    entry = entry,
                                    rank = index + 1,
                                    expanded = expanded,
                                    presentationVersion = appPresentationVersions[entry.packageName] ?: 0,
                                    onToggleExpanded = {
                                        expandedPackages[entry.packageName] = !expanded
                                    },
                                    onStop = { stopProcess(entry) },
                                )
                            }
                        }
                    }
                }
            }
        }
        if (processRefreshing) {
            SessionManagementLoadingBar(modifier = Modifier.align(Alignment.TopCenter))
        }
    }

    actionProgress?.let { message ->
        SessionManagementProgressDialog(
            title = ManagementTexts.Processes.PROCESSES.get(),
            message = message,
        )
    }

    actionResult?.let { message ->
        SessionManagementMessageDialog(
            title = ManagementTexts.Processes.PROCESSES.get(),
            message = message,
            onDismiss = { actionResult = null },
        )
    }
}

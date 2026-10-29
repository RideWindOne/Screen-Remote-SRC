package com.screen.remote.android.feature.session.ui

import com.screen.remote.android.core.i18n.ManagementTexts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

internal data class ProcessMemorySnapshot(
    val totalBytes: Long?,
    val availableBytes: Long?,
)

internal data class ProcessChildEntry(
    val name: String,
    val pid: String,
    val memoryBytes: Long,
    val memory: String,
)

internal data class RawProcessEntry(
    val name: String,
    val pid: String,
    val memoryBytes: Long,
)

internal data class ProcessEntry(
    val packageName: String,
    val appTitle: String,
    val pid: String,
    val totalMemoryBytes: Long,
    val memory: String,
    val children: List<ProcessChildEntry>,
)

internal fun ProcessEntry.toAppInventoryEntry(): AppInventoryEntry =
    AppInventoryEntry(
        packageName = packageName,
        appTitle = appTitle,
        isSystemApp = packageName.startsWith("com.android") || packageName.startsWith("android"),
        apkPath = "",
        isEnabled = true,
    )

internal data class ProcessListSnapshot(
    val isLoading: Boolean,
    val entries: List<ProcessEntry>,
    val errorMessage: String? = null,
) {
    companion object {
        fun loading(): ProcessListSnapshot =
            ProcessListSnapshot(
                isLoading = true,
                entries = emptyList(),
            )
    }
}

internal fun projectVisibleProcesses(
    entries: List<ProcessEntry>,
    normalizedSearchQuery: String,
): List<ProcessEntry> {
    if (normalizedSearchQuery.isBlank()) {
        return entries
    }

    return entries.filter { entry ->
        val displayTitle = SessionManagementAppCache.appTitle(entry.packageName, entry.appTitle)
        matchesProcessSearch(
            displayTitle = displayTitle,
            packageName = entry.packageName,
            childNames = entry.children.map(ProcessChildEntry::name),
            query = normalizedSearchQuery,
        )
    }
}

internal fun matchesProcessSearch(
    displayTitle: String,
    packageName: String,
    childNames: List<String>,
    query: String,
): Boolean {
    val locale = Locale.getDefault()
    val normalizedQuery = query.trim().lowercase(locale)
    if (normalizedQuery.isBlank()) return true
    return displayTitle.lowercase(locale).contains(normalizedQuery) ||
        packageName.lowercase(locale).contains(normalizedQuery) ||
        childNames.any { name -> name.lowercase(locale).contains(normalizedQuery) }
}

internal suspend fun loadProcessMemorySnapshot(): ProcessMemorySnapshot? {
    val connection = SessionManagementAdbConnection.current() ?: return null
    val output =
        connection
            .executeShell(
                "cat /proc/meminfo | grep -E '^MemTotal:|^MemAvailable:'",
                retryOnFailure = false,
            ).getOrNull()
            .orEmpty()

    return withContext(Dispatchers.Default) {
        val values =
            output
                .lineSequence()
                .mapNotNull { line ->
                    val separator = line.indexOf(':')
                    if (separator <= 0) return@mapNotNull null
                    val key = line.substring(0, separator).trim()
                    val kilobytes =
                        line
                            .substring(separator + 1)
                            .trim()
                            .substringBefore(' ')
                            .toLongOrNull()
                            ?: return@mapNotNull null
                    key to kilobytes * 1024L
                }.toMap()
        val totalBytes = values["MemTotal"]
        val availableBytes = values["MemAvailable"]
        if (totalBytes == null && availableBytes == null) {
            null
        } else {
            ProcessMemorySnapshot(
                totalBytes = totalBytes,
                availableBytes = availableBytes,
            )
        }
    }
}

internal suspend fun loadProcessListSnapshot(helperJar: File): ProcessListSnapshot {
    val connection =
        SessionManagementAdbConnection.current()
            ?: return ProcessListSnapshot.loading().copy(
                isLoading = false,
                errorMessage = ManagementTexts.Processes.NO_ADB_CONNECTION_AVAILABLE_SO_PROCESS_LIST_CAN.get(),
            )

    return runCatching {
        val processes =
            connection
                .loadProcessesWithHelper(localHelperJar = helperJar)
                .getOrThrow()

        val entries =
            withContext(Dispatchers.Default) {
                processes
                    .asSequence()
                    .map { process ->
                        RawProcessEntry(
                            name = process.name,
                            pid = process.pid.toString(),
                            memoryBytes = process.rssBytes,
                        )
                    }
                    .filter { it.name.isAppProcessName() }
                    .groupBy { it.name.substringBefore(':') }
                    .map { (packageName, processes) ->
                        val sortedProcesses = processes.sortedByDescending { it.memoryBytes }
                        val children =
                            sortedProcesses.map { process ->
                                ProcessChildEntry(
                                    name = process.name,
                                    pid = process.pid,
                                    memoryBytes = process.memoryBytes,
                                    memory = formatProcessMemory(process.memoryBytes),
                                )
                            }
                        val totalMemoryBytes = processes.sumOf { it.memoryBytes }

                        ProcessEntry(
                            packageName = packageName,
                            appTitle = SessionManagementAppCache.appTitle(packageName, guessAppTitle(packageName)),
                            pid =
                                sortedProcesses
                                    .firstOrNull { it.name == packageName }
                                    ?.pid
                                    ?: sortedProcesses.firstOrNull()?.pid.orEmpty(),
                            totalMemoryBytes = totalMemoryBytes,
                            memory = formatProcessMemory(totalMemoryBytes),
                            children = if (children.size > 1) children else emptyList(),
                        )
                    }.sortedByDescending { it.totalMemoryBytes }
            }

        ProcessListSnapshot(
            isLoading = false,
            entries = entries,
            errorMessage = if (entries.isEmpty()) ManagementTexts.Processes.NO_RUNNING_APP_PROCESSES_WERE_FOUND.get() else null,
        )
    }.getOrElse { error ->
        ProcessListSnapshot.loading().copy(
            isLoading = false,
            errorMessage = error.message ?: ManagementTexts.Processes.COULDN_T_LOAD_PROCESS_LIST.get(),
        )
    }
}

internal fun String.isAppProcessName(): Boolean {
    val basePackage = substringBefore(':')
    return basePackage.contains('.') &&
        !basePackage.contains('/') &&
        !basePackage.startsWith("[") &&
        basePackage.any { it.isLetter() }
}

internal fun formatProcessMemory(bytes: Long): String {
    val mb = bytes / 1024.0 / 1024.0
    if (mb < 1024) {
        return String.format(Locale.US, "%.1f MB", mb)
    }
    return String.format(Locale.US, "%.2f GB", mb / 1024.0)
}

internal fun formatBytes(bytes: Long): String {
    val gb = bytes / 1024.0 / 1024.0 / 1024.0
    return String.format(Locale.US, "%.2f G", gb)
}

internal fun parseDisplayBytes(text: String): Long? {
    val match =
        Regex("""([0-9]+(?:\.[0-9]+)?)\s*([kmgt]?b?|[kmgt])""", RegexOption.IGNORE_CASE).find(text)
            ?: return null
    val value = match.groupValues[1].toDoubleOrNull() ?: return null
    val unit = match.groupValues[2].lowercase(Locale.US)
    val multiplier =
        when (unit) {
            "t", "tb" -> 1024.0 * 1024 * 1024 * 1024
            "g", "gb" -> 1024.0 * 1024 * 1024
            "m", "mb" -> 1024.0 * 1024
            "k", "kb" -> 1024.0
            "b", "" -> 1.0
            else -> return null
        }
    return (value * multiplier).toLong()
}

package com.screen.remote.android.feature.session.ui

import android.annotation.SuppressLint
import android.content.ClipData
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider as MiuixHorizontalDivider
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.screen.remote.android.core.domain.model.CustomShellCommand
import com.screen.remote.android.core.i18n.ManagementTexts
import com.screen.remote.android.core.i18n.SettingsTexts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds

internal data class ManagementCommandPreset(
    val title: String,
    val description: String,
    val command: String,
    val icon: ImageVector,
)

@Composable
internal fun SessionManagementCommandPresetDialog(
    isExecuting: Boolean,
    customCommands: List<CustomShellCommand>,
    replaceDefaultCommands: Boolean,
    onExecuteCommand: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val defaultPresets = managementCommandPresets()
    val customPresets =
        customCommands.map { custom ->
            ManagementCommandPreset(
                title = custom.name,
                description = SettingsTexts.SETTINGS_CUSTOM_COMMANDS.get(),
                command = custom.command,
                icon = Icons.Default.Code,
            )
        }
    val presets = combineShellCommandPresets(defaultPresets, customPresets, replaceDefaultCommands)

    SessionManagementCenteredDialog(
        title = ManagementTexts.Commands.QUICK_COMMANDS.get(),
        onDismiss = onDismiss,
        widthRatio = SessionManagementContentWidthFraction,
        maxHeightRatio = 0.72f,
    ) {
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (presets.isEmpty()) {
                item {
                    Text(
                        text = SettingsTexts.CUSTOM_COMMANDS_EMPTY.get(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
            itemsIndexed(
                items = presets,
                key = { index, preset -> "$index:${preset.command}" },
            ) { _, preset ->
                SessionManagementCommandPresetCard(
                    preset = preset,
                    isExecuting = isExecuting,
                    onExecuteCommand = onExecuteCommand,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
internal fun <T> combineShellCommandPresets(
    defaultCommands: List<T>,
    customCommands: List<T>,
    replaceDefaultCommands: Boolean,
): List<T> = if (replaceDefaultCommands) customCommands else defaultCommands + customCommands

@Composable
internal fun SessionManagementCommandPresetCard(
    preset: ManagementCommandPreset,
    isExecuting: Boolean,
    onExecuteCommand: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    SessionManagementCard(
        modifier = modifier,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(SessionManagementCardShape)
                    .clickable(enabled = !isExecuting) { onExecuteCommand(preset.command) }
                    .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                ) {
                    Icon(
                        imageVector = preset.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier =
                            Modifier
                                .padding(8.dp)
                                .size(18.dp),
                    )
                }

                Text(
                    text = preset.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Text(
                text = preset.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Text(
                text = preset.command,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = SessionManagementTerminalTextTokens.monospace),
                color = MaterialTheme.colorScheme.primary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
internal fun managementCommandPresets(): List<ManagementCommandPreset> =
    listOf(
        ManagementCommandPreset(
            title = ManagementTexts.Commands.DEVICE_OVERVIEW.get(),
            description = ManagementTexts.Commands.QUICK_CHECK_BRAND_MODEL_ANDROID_VERSION.get(),
            command =
                "echo Manufacturer: $(getprop ro.product.manufacturer) && " +
                    "echo Model: $(getprop ro.product.model) && " +
                    "echo Android: $(getprop ro.build.version.release)",
            icon = Icons.Default.Android,
        ),
        ManagementCommandPreset(
            title = ManagementTexts.Commands.DISPLAY_METRICS.get(),
            description = ManagementTexts.Commands.READ_CURRENT_RESOLUTION_DPI.get(),
            command = "wm size && wm density",
            icon = Icons.Default.CropFree,
        ),
        ManagementCommandPreset(
            title = ManagementTexts.Commands.FOREGROUND_WINDOW.get(),
            description = ManagementTexts.Commands.LOCATE_FOCUSED_WINDOW_FOREGROUND_ACTIVITY.get(),
            command = "dumpsys window windows | grep -E 'mCurrentFocus|mFocusedApp'",
            icon = Icons.Default.Search,
        ),
        ManagementCommandPreset(
            title = ManagementTexts.Commands.USER_APPS.get(),
            description =
                ManagementTexts.Commands.LIST_USER_APPS_DESCRIPTION.get(),
            command = "pm list packages -3 | head -n 80",
            icon = Icons.Default.Apps,
        ),
        ManagementCommandPreset(
            title = ManagementTexts.Commands.NETWORK_STATUS.get(),
            description = ManagementTexts.Commands.SHOW_WLAN_ADDRESS_WIRELESS_DEBUGGING_PORT.get(),
            command = "ip addr show wlan0 | grep -m 1 'inet ' && getprop service.adb.tcp.port",
            icon = Icons.Default.Wifi,
        ),
        ManagementCommandPreset(
            title = ManagementTexts.Commands.LOGCAT_SNAPSHOT.get(),
            description =
                ManagementTexts.Commands.LOGCAT_SNAPSHOT_DESCRIPTION.get(),
            command = "logcat -d -t 120",
            icon = Icons.Default.Code,
        ),
        ManagementCommandPreset(
            title = ManagementTexts.Commands.MEMORY_USAGE.get(),
            description = ManagementTexts.Commands.SHOW_TOTAL_USED_AVAILABLE_MEMORY.get(),
            command = "dumpsys meminfo | grep -E 'Total RAM|Free RAM|Used RAM'",
            icon = Icons.Default.Android,
        ),
        ManagementCommandPreset(
            title = ManagementTexts.Commands.BATTERY_INFO.get(),
            description = ManagementTexts.Commands.SHOW_BATTERY_LEVEL_TEMPERATURE_CHARGING_STATE.get(),
            command = "dumpsys battery | grep -E 'level|temperature|status'",
            icon = Icons.Default.Android,
        ),
        ManagementCommandPreset(
            title = ManagementTexts.Commands.CPU_INFO.get(),
            description = ManagementTexts.Commands.SHOW_CPU_ARCHITECTURE_CORE_COUNT.get(),
            command = "cat /proc/cpuinfo | grep -E 'processor|Hardware|model name' | head -n 10",
            icon = Icons.Default.Android,
        ),
        ManagementCommandPreset(
            title = ManagementTexts.Commands.STORAGE.get(),
            description = ManagementTexts.Commands.SHOW_INTERNAL_STORAGE_SD_CARD_USAGE.get(),
            command = "df -h | grep -E '/data|/storage'",
            icon = Icons.Default.Android,
        ),
        ManagementCommandPreset(
            title = ManagementTexts.Commands.RUNNING_PROCESSES.get(),
            description = ManagementTexts.Commands.LIST_RUNNING_APP_PROCESSES.get(),
            command = "ps -A | grep -v '\\[' | head -n 30",
            icon = Icons.Default.Apps,
        ),
        ManagementCommandPreset(
            title = ManagementTexts.Commands.KILL_BACKGROUND_APPS.get(),
            description = ManagementTexts.Commands.FORCE_STOP_BACKGROUND_APPS_FREE_MEMORY.get(),
            command = "am kill-all",
            icon = Icons.Default.DeleteOutline,
        ),
        ManagementCommandPreset(
            title = ManagementTexts.Commands.SYSTEM_PROPERTIES.get(),
            description = ManagementTexts.Commands.INSPECT_KEY_SYSTEM_PROPERTIES.get(),
            command = "getprop | grep -E 'ro.build|ro.product|ro.hardware'",
            icon = Icons.Default.Info,
        ),
    )

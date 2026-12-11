package com.screen.remote.android.feature.session.ui.component

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.screen.remote.android.core.common.AppColors
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.screen.remote.android.app.deeplink.NewSessionPrefill
import com.screen.remote.android.core.common.AppDimens
import com.screen.remote.android.core.common.AppTextSizes
import com.screen.remote.android.core.common.PlaceholderTexts
import com.screen.remote.android.core.common.constants.IosDesignTokens
import com.screen.remote.android.core.common.constants.NetworkConstants
import com.screen.remote.android.core.common.constants.ScrcpyConstants
import com.screen.remote.android.core.common.util.DeviceTransportSerial
import com.screen.remote.android.core.common.util.formatHostPort
import com.screen.remote.android.core.common.util.resolveLocalDisplaySpec
import com.screen.remote.android.core.data.repository.SessionData
import com.screen.remote.android.core.designsystem.component.AppDivider
import com.screen.remote.android.core.designsystem.component.DialogContainer
import com.screen.remote.android.core.designsystem.component.DialogHeader
import com.screen.remote.android.core.designsystem.component.DialogHeaderSpacer
import com.screen.remote.android.core.designsystem.component.DialogPage
import com.screen.remote.android.core.designsystem.component.GroupSelectorDialog
import com.screen.remote.android.core.designsystem.component.HelpIcon
import com.screen.remote.android.core.designsystem.component.IOSStyledDropdownMenu
import com.screen.remote.android.core.designsystem.component.IOSStyledDropdownMenuItem
import com.screen.remote.android.core.designsystem.component.SectionTitle
import com.screen.remote.android.core.domain.model.CodecMediaType
import com.screen.remote.android.core.domain.model.ConnectionCandidate
import com.screen.remote.android.core.domain.model.ConnectionTransport
import com.screen.remote.android.core.domain.model.DeviceGroup
import com.screen.remote.android.core.domain.model.ScrcpyTunnelMode
import com.screen.remote.android.core.domain.model.ScreenRotationPolicy
import com.screen.remote.android.core.domain.model.parseSessionAddressCandidate
import com.screen.remote.android.core.domain.model.parseTcpHostPort
import com.screen.remote.android.core.domain.model.toAddressEndpoint
import com.screen.remote.android.core.i18n.AdbTexts
import com.screen.remote.android.core.i18n.CodecTexts
import com.screen.remote.android.core.i18n.CommonTexts
import com.screen.remote.android.core.i18n.SessionTexts
import com.screen.remote.android.feature.codec.component.EncoderSelectionDialog
import com.screen.remote.android.feature.codec.component.EncoderType
import com.screen.remote.android.feature.codec.ui.AudioCodecSelectorScreen
import com.screen.remote.android.feature.codec.ui.VideoCodecSelectorScreen
import com.screen.remote.android.feature.codec.util.CodecUtils
import com.screen.remote.android.feature.device.ui.component.UsbDeviceSelectionDialog
import com.screen.remote.android.feature.session.ui.ConnectionLatencyTestPage
import com.screen.remote.android.feature.session.ui.SessionManagementCenteredDialog
import com.screen.remote.android.feature.session.ui.SessionManagementControlHeight
import com.screen.remote.android.feature.session.ui.SessionManagementSearchField
import com.screen.remote.android.feature.session.ui.ensureLocalDadbHelperJar
import com.screen.remote.android.feature.session.ui.sanitizeAppTitle
import com.screen.remote.android.infrastructure.adb.connection.AdbConnectionManager
import com.screen.remote.android.infrastructure.adb.mdns.MdnsDiscoveredConnectService
import com.screen.remote.android.infrastructure.adb.mdns.MdnsDiscoveredTcpService
import com.screen.remote.android.infrastructure.adb.mdns.MdnsSessionDiscoveryManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt


@Composable
internal fun AddSessionDialogOverlays(
    state: SessionDialogState,
    sessionId: String?,
    availableGroups: List<DeviceGroup>,
    mdnsConnectServices: List<MdnsDiscoveredConnectService>,
    mdnsTcpServices: List<MdnsDiscoveredTcpService>,
    mdnsConnectLoading: Boolean,
    mdnsTcpLoading: Boolean,
    remoteAppCache: RemoteLaunchableAppCache,
) {
    VideoEncoderSelectionOverlay(state = state, sessionId = sessionId)
    VideoDecoderSelectionOverlay(state = state)
    AudioEncoderSelectionOverlay(state = state, sessionId = sessionId)
    AudioDecoderSelectionOverlay(state = state)
    UsbDeviceSelectionOverlay(state)
    MdnsServiceSelectionOverlay(state = state, services = mdnsConnectServices, loading = mdnsConnectLoading)
    GroupSelectionOverlay(state = state, availableGroups = availableGroups)
    SessionAddressOverlay(
        state = state,
        mdnsConnectServices = mdnsConnectServices,
        mdnsTcpServices = mdnsTcpServices,
        mdnsConnectLoading = mdnsConnectLoading,
        mdnsTcpLoading = mdnsTcpLoading,
    )
    RemoteAppSelectionOverlay(state = state, sessionId = sessionId, cache = remoteAppCache)
}
internal data class RemoteLaunchableApp(
    val packageName: String,
    val appName: String = "",
)
internal class RemoteLaunchableAppCache {
    private val appsByDevice = mutableMapOf<String, List<RemoteLaunchableApp>>()
    fun get(deviceKey: String): List<RemoteLaunchableApp>? = appsByDevice[deviceKey]
    fun put(deviceKey: String, apps: List<RemoteLaunchableApp>) {
        appsByDevice[deviceKey] = apps
    }
}

@Composable
internal fun RemoteAppSelectionOverlay(
    state: SessionDialogState,
    sessionId: String?,
    cache: RemoteLaunchableAppCache,
) {
    if (!state.showRemoteAppSelector) return
    val context = LocalContext.current
    val connectionManager = remember(context) {
        AdbConnectionManager.getInstance(context)
    }
    val scope = rememberCoroutineScope()
    var loading by remember {
        mutableStateOf(false)
    }
    var error by remember {
        mutableStateOf<String?>(null)
    }
    var apps by remember {
        mutableStateOf<List<RemoteLaunchableApp>>(emptyList())
    }
    var query by remember {
        mutableStateOf("")
    }
    var hasSearched by remember {
        mutableStateOf(false)
    }

    fun resolveDeviceKey(): Pair<List<ConnectionCandidate>, String> {
        val candidates = state.codecDetectionCandidates(sessionId)
        val deviceKey = candidates.sortedBy(ConnectionCandidate::priority).joinToString("|") {
            it.deviceIdentifier()
        }
        return candidates to deviceKey
    }

    fun search() {
        if (loading) return
        val (candidates, deviceKey) = resolveDeviceKey()
        cache.get(deviceKey)?.let { cached ->
            state.rememberRemoteAppLabels(cached.associate { it.packageName to it.appName })
            apps = filterRemoteLaunchableApps(cached, query)
            error = null
            hasSearched = true
            return
        }
        loading = true
        error = null
        hasSearched = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val connection =
                        candidates.sortedBy(ConnectionCandidate::priority).firstNotNullOfOrNull { candidate ->
                            connectionManager.connectCandidate(
                                candidate,
                                shellPassword = state.config.shellPassword,
                            ).getOrNull()
                        } ?: error("No reachable remote device")
                    val launcherOutput = connection.executeShell(
                        "cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.LAUNCHER",
                        retryOnFailure = false,
                    ).getOrThrow()
                    val homeOutput = connection.executeShell(
                        "cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME",
                        retryOnFailure = false,
                    ).getOrNull().orEmpty()
                    val combinedOutput = "$launcherOutput\n$homeOutput"
                    val packageNames = parseRemoteLaunchablePackageNames(combinedOutput)
                    val labelsByPackage = if (packageNames.isEmpty()) {
                        emptyMap()
                    } else {
                        runCatching {
                            val helperJar = ensureLocalDadbHelperJar(context)
                            connection.loadAppsWithHelper(
                                includeUser = true,
                                includeSystem = true,
                                includeEnabled = true,
                                includeDisabled = false,
                                fields = setOf("label"),
                                packageNames = packageNames.toSet(),
                                localHelperJar = helperJar,
                            ).getOrElse { emptyList() }
                                .associate { remoteApp ->
                                    remoteApp.packageName to sanitizeAppTitle(remoteApp.label, remoteApp.packageName)
                                }
                        }.getOrElse { emptyMap() }
                    }
                    parseRemoteLaunchableApps(combinedOutput, labelsByPackage)
                }
            }
            result.onSuccess { loadedApps ->
                cache.put(deviceKey, loadedApps)
                state.rememberRemoteAppLabels(loadedApps.associate { it.packageName to it.appName })
                apps = filterRemoteLaunchableApps(loadedApps, query)
            }
            result.onFailure { failure -> error = failure.message ?: SessionTexts.ERROR_REMOTE_APP_LIST.get() }
            loading = false
        }
    }
    SessionManagementCenteredDialog(
        title = SessionTexts.DIALOG_SELECT_REMOTE_APP.get(),
        onDismiss = {
            state.showRemoteAppSelector = false
        },
        contentPadding = 12.dp,
    ) {
        SessionManagementSearchField(
            value = query,
            onValueChange = { newQuery ->
                query = newQuery
                if (hasSearched) {
                    val (_, deviceKey) = resolveDeviceKey()
                    cache.get(deviceKey)?.let { cached ->
                        apps = filterRemoteLaunchableApps(cached, newQuery)
                    }
                }
            },
            onSearch = {
                search()
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(SessionManagementControlHeight),
            placeholder = SessionTexts.PLACEHOLDER_SEARCH_REMOTE_APP.get(),
            contentDescription = SessionTexts.ACTION_QUERY_ALL_REMOTE_APPS.get(),
        )
        when {
            loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp), contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                        Text(
                            text = SessionTexts.STATUS_LOADING_REMOTE_APPS.get(),
                            modifier = Modifier.padding(top = 10.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            error != null -> {
                Text(
                    text = "${SessionTexts.ERROR_REMOTE_APP_LIST.get()}: $error",
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(vertical = 20.dp),
                )
            }

            !hasSearched -> {
                Text(
                    text = SessionTexts.STATUS_ENTER_REMOTE_APP_QUERY.get(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 20.dp),
                )
            }

            apps.isEmpty() -> {
                Text(
                    text = SessionTexts.STATUS_NO_REMOTE_APPS.get(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 20.dp),
                )
            }

            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                ) {
                    items(apps, key = RemoteLaunchableApp::packageName) { app ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    state.updateConfig {
                                        copy(startApp = app.packageName)
                                    }
                                    state.showRemoteAppSelector = false
                                },
                            color = Color.Transparent,
                        ) {
                            val hasAppName = app.appName.isNotBlank() && app.appName != app.packageName
                            if (hasAppName) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = app.appName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = app.packageName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            } else {
                                Text(
                                    text = app.packageName,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 14.dp),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        AppDivider()
                    }
                }
            }
        }
    }
}

internal fun parseRemoteLaunchablePackageNames(output: String): List<String> =
    output.lineSequence().map(String::trim).mapNotNull { line ->
        val component = line.substringAfterLast(' ').substringBefore('/')
        component.takeIf {
            it.matches(Regex("[A-Za-z0-9_]+(?:\\.[A-Za-z0-9_]+)+"))
        }
    }.distinct().toList()

internal fun parseRemoteLaunchableApps(
    output: String,
    labelsByPackage: Map<String, String> = emptyMap(),
): List<RemoteLaunchableApp> =
    parseRemoteLaunchablePackageNames(output)
        .map { packageName ->
            val label = labelsByPackage[packageName]?.trim().orEmpty()
                .takeIf { it.isNotEmpty() && it != packageName }
                .orEmpty()
            RemoteLaunchableApp(
                packageName = packageName,
                appName = label,
            )
        }
        .sortedWith(
            compareBy<RemoteLaunchableApp, String>(String.CASE_INSENSITIVE_ORDER) {
                it.appName.ifBlank { it.packageName }
            }.thenBy(String.CASE_INSENSITIVE_ORDER) {
                it.packageName
            },
        )

internal fun filterRemoteLaunchableApps(
    apps: List<RemoteLaunchableApp>,
    query: String,
): List<RemoteLaunchableApp> {
    val keyword = query.trim()
    if (keyword.isEmpty()) return apps
    return apps.filter { app ->
        app.appName.contains(keyword, ignoreCase = true) ||
            app.packageName.contains(keyword, ignoreCase = true)
    }
}

@Composable
internal fun VideoEncoderSelectionOverlay(state: SessionDialogState, sessionId: String?) {
    if (!state.showEncoderOptionsDialog) {
        return
    }
    EncoderSelectionDialog(
        encoderType = EncoderType.VIDEO,
        connectionCandidates = state.codecDetectionCandidates(sessionId),
        currentEncoder = state.config.userVideoEncoder,
        currentCodec = state.capabilityCache.selectedVideoCodec,
        cachedEncoders = state.capabilityCache.remoteVideoEncoders,
        onDismiss = {
            state.showEncoderOptionsDialog = false
        },
        onEncoderSelected = { encoder, _ ->
            state.updateConfig {
                copy(userVideoEncoder = encoder)
            }
            state.updateCapabilityCache {
                copy(selectedVideoCodec = "", selectedVideoEncoder = "", selectedVideoDecoder = "")
            }
            state.showEncoderOptionsDialog = false
        },
        onEncodersDetected = { encoders ->
            state.updateCapabilityCache {
                copy(remoteVideoEncoders = encoders)
            }
        },
    )
}

@Composable
internal fun VideoDecoderSelectionOverlay(state: SessionDialogState) {
    if (!state.showVideoDecoderSelector) {
        return
    }
    VideoCodecSelectorScreen(
        currentCodecName = state.config.userVideoDecoder.ifBlank {
            null
        },
        onCodecSelected = { decoder ->
            state.updateConfig {
                copy(userVideoDecoder = decoder)
            }
            state.updateCapabilityCache {
                copy(selectedVideoCodec = "", selectedVideoEncoder = "", selectedVideoDecoder = "")
            }
            state.showVideoDecoderSelector = false
        },
        onBack = {
            state.showVideoDecoderSelector = false
        },
    )
}

@Composable
internal fun AudioEncoderSelectionOverlay(state: SessionDialogState, sessionId: String?) {
    if (!state.showAudioEncoderDialog) {
        return
    }
    EncoderSelectionDialog(
        encoderType = EncoderType.AUDIO,
        connectionCandidates = state.codecDetectionCandidates(sessionId),
        currentEncoder = state.config.userAudioEncoder,
        currentCodec = state.capabilityCache.selectedAudioCodec,
        cachedEncoders = state.capabilityCache.remoteAudioEncoders,
        onDismiss = {
            state.showAudioEncoderDialog = false
        },
        onEncoderSelected = { encoder, _ ->
            state.updateConfig {
                copy(userAudioEncoder = encoder)
            }
            state.updateCapabilityCache {
                copy(selectedAudioCodec = "", selectedAudioEncoder = "", selectedAudioDecoder = "")
            }
            state.showAudioEncoderDialog = false
        },
        onEncodersDetected = { encoders ->
            state.updateCapabilityCache { copy(remoteAudioEncoders = encoders) }
        },
    )
}

@Composable
internal fun AudioDecoderSelectionOverlay(state: SessionDialogState) {
    if (!state.showAudioDecoderSelector) {
        return
    }
    AudioCodecSelectorScreen(
        currentCodecName = state.config.userAudioDecoder.ifBlank { null },
        onCodecSelected = { decoder ->
            state.updateConfig { copy(userAudioDecoder = decoder) }
            state.updateCapabilityCache {
                copy(selectedAudioCodec = "", selectedAudioEncoder = "", selectedAudioDecoder = "")
            }
            state.showAudioDecoderSelector = false
        },
        onBack = {
            state.showAudioDecoderSelector = false
        },
    )
}

@Composable
internal fun UsbDeviceSelectionOverlay(state: SessionDialogState) {
    if (!state.showUsbDeviceDialog) {
        return
    }
    UsbDeviceSelectionDialog(
        currentSerialNumber = state.usbSerialNumber,
        onDeviceSelected = { serialNumber, deviceName ->
            state.updateUsbSerialNumber(serialNumber)
            state.selectDeviceType(SessionDeviceType.USB)
            state.host = ""
            state.showUsbDeviceDialog = false
            if (state.sessionName.isBlank()) {
                state.sessionName = deviceName
            }
        },
        onDismiss = {
            state.showUsbDeviceDialog = false
            if (state.usbSerialNumber.isBlank()) {
                state.host = ""
                state.selectDeviceType(SessionDeviceType.TCP)
            }
        },
    )
}

@Composable
internal fun GroupSelectionOverlay(state: SessionDialogState, availableGroups: List<DeviceGroup>) {
    if (!state.showGroupSelector) {
        return
    }
    GroupSelectorDialog(
        selectedGroupIds = state.selectedGroupIds, availableGroups = availableGroups,
        onGroupsSelected = { selectedIds ->
            state.selectedGroupIds = selectedIds
            state.showGroupSelector = false
        },
        onDismiss = {
            state.showGroupSelector = false
        },
    )
}

internal fun formatGroupDisplay(selectedGroupIds: List<String>, availableGroups: List<DeviceGroup>): String {
    if (selectedGroupIds.isEmpty()) {
        return SessionTexts.GROUP_UNGROUPED.get()
    }
    val groupNames = availableGroups.filter {
        it.id in selectedGroupIds
    }.map { it.name }
    if (groupNames.isEmpty()) {
        return SessionTexts.GROUP_UNGROUPED.get()
    }
    return if (groupNames.size <= 3) {
        groupNames.joinToString(", ")
    } else {
        val firstThree = groupNames.take(3).joinToString(", ")
        val remaining = groupNames.size - 3
        "$firstThree +$remaining"
    }
}

internal fun normalizeUsbAddress(raw: String): String = DeviceTransportSerial.stripUsbPrefix(raw)
internal fun SessionDialogState.codecDetectionCandidates(sessionId: String?): List<ConnectionCandidate> =
    toSessionData(sessionId ?: "codec-detection").toConnectionCandidates()

internal fun normalizeMdnsAddress(raw: String): String = DeviceTransportSerial.mdnsDeviceSerial(raw)

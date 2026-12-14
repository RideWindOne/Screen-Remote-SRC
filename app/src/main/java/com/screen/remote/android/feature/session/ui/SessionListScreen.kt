package com.screen.remote.android.feature.session.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.screen.remote.android.core.common.manager.rememberText
import com.screen.remote.android.core.common.util.DeviceTransportSerial
import com.screen.remote.android.core.data.repository.SessionData
import com.screen.remote.android.core.domain.model.ConnectionTransport
import com.screen.remote.android.core.domain.model.ScrcpySession
import com.screen.remote.android.core.domain.model.SessionColor
import com.screen.remote.android.core.i18n.AdbTexts
import com.screen.remote.android.core.i18n.SessionTexts
import com.screen.remote.android.core.designsystem.miuix.MiuixDangerButton
import com.screen.remote.android.core.designsystem.miuix.MiuixSecondaryButton
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.screen.remote.android.feature.remote.presentation.ConnectStatus
import com.screen.remote.android.feature.session.viewmodel.MainViewModel
import com.screen.remote.android.feature.session.viewmodel.ManagementConnectStatus
import com.screen.remote.android.infrastructure.adb.local.LocalAdbManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.screen.remote.android.core.designsystem.component.IOSAlertDialog as AlertDialog
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll

@Composable
fun SessionsScreen(
    viewModel: MainViewModel,
    onManageSession: (SessionData) -> Unit = {},
    onResumeConnectedSession: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val filteredSessions by viewModel.filteredSessions.collectAsState()
    val connectStatus by viewModel.connectStatus.collectAsState()
    val managementConnectStatus by viewModel.managementConnectStatus.collectAsState()
    val connectedSessionId by viewModel.connectedSessionId.collectAsState()
    val mdnsSessionPresence by viewModel.mdnsSessionPresence.collectAsState()
    val usbDevices by viewModel.usbDevices.collectAsState()
    val connectedAdbDevices by viewModel.connectedAdbDevices.collectAsState()
    val connectedAdbDeviceIds =
        connectedAdbDevices.mapTo(linkedSetOf()) { it.deviceId }
    val discoveredDeviceIds =
        buildSet {
            mdnsSessionPresence.onlineMdnsSerials.forEach(::add)
            usbDevices.toDeviceIdentifiers().forEach(::add)
        }
    val confirmingDeviceIds = mdnsSessionPresence.confirmingMdnsSerials
    var sessionToDelete by remember { mutableStateOf<ScrcpySession?>(null) }
    var resettingConnectionSessionIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val connectionResetSuccess = rememberText(SessionTexts.SESSION_RESET_CONNECTION_SUCCESS)
    val connectionResetFailed = rememberText(SessionTexts.SESSION_RESET_CONNECTION_FAILED)
    val sessionUrlCopied = rememberText(SessionTexts.SESSION_URL_COPIED)
    val usbDeviceAttachedText = rememberText(AdbTexts.USB_DEVICE_ATTACHED)

    val notifiedUsbDeviceKeys = remember { mutableSetOf<String>() }
    LaunchedEffect(usbDevices) {
        val currentKeys = usbDevices.map { "usb_${it.device.deviceId}" }.toSet()
        notifiedUsbDeviceKeys.retainAll(currentKeys)

        usbDevices.forEach { usbInfo ->
            val key = "usb_${usbInfo.device.deviceId}"
            if (key !in notifiedUsbDeviceKeys) {
                notifiedUsbDeviceKeys.add(key)
                val name = usbInfo.getDisplayName()
                val message = if (name.isNotBlank()) "$usbDeviceAttachedText: $name" else usbDeviceAttachedText
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    val preferencesManager = remember { com.screen.remote.android.core.data.datastore.PreferencesManager(context) }
    val settingsViewModel: com.screen.remote.android.feature.settings.viewmodel.SettingsViewModel =
        androidx.lifecycle.viewmodel.compose.viewModel(
            factory = com.screen.remote.android.feature.settings.viewmodel.SettingsViewModel.provideFactory(preferencesManager),
        )
    val settings by settingsViewModel.settings.collectAsState()

    // 查询通知相关状态
    var showQueryNotificationDialog by remember { mutableStateOf(false) }
    var isQueryingNotifications by remember { mutableStateOf(false) }
    var queriedNotifications by remember {
        mutableStateOf<List<com.screen.remote.android.feature.remote.notification.DeviceNotification>>(emptyList())
    }
    var queryDeviceName by remember { mutableStateOf("") }

    SessionDeleteDialog(
        sessionToDelete = sessionToDelete,
        onConfirmDelete = { session ->
            viewModel.removeSession(session.id)
            sessionToDelete = null
        },
        onDismiss = { sessionToDelete = null },
    )


    if (showQueryNotificationDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = {
                showQueryNotificationDialog = false
                queriedNotifications = emptyList()
            },
            title = {
                androidx.compose.material3.Text(
                    text =
                        if (isQueryingNotifications) {
                            "正在查询 $queryDeviceName 的通知..."
                        } else {
                            "$queryDeviceName 的通知（${queriedNotifications.size}条）"
                        },
                )
            },
            text = {
                when {
                    isQueryingNotifications -> androidx.compose.material3.Text("请稍候，正在连接设备并查询通知...")
                    queriedNotifications.isEmpty() -> androidx.compose.material3.Text("暂无通知")
                    else ->
                        androidx.compose.foundation.layout.Column(
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState()),
                        ) {
                            queriedNotifications.forEach { notification ->
                                androidx.compose.foundation.layout.Column(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                ) {
                                    androidx.compose.material3.Text(
                                        text = notification.title.ifBlank { "(无标题)" },
                                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                    )
                                    if (notification.text.isNotBlank()) {
                                        androidx.compose.material3.Text(
                                            text = notification.text,
                                            color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    androidx.compose.material3.Text(
                                        text = notification.packageName,
                                        color = androidx.compose.material3.MaterialTheme.colorScheme.outline,
                                    )
                                }
                                androidx.compose.material3.HorizontalDivider()
                            }
                        }
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        showQueryNotificationDialog = false
                        queriedNotifications = emptyList()
                    },
                ) {
                    androidx.compose.material3.Text("关闭")
                }
            },
        )
    }

    val handleManageSession: (SessionData) -> Unit = { targetSession ->
        if (targetSession.isLocalDevice) {
            scope.launch(Dispatchers.IO) {
                val detected = LocalAdbManager.getInstance(context).detectActiveAdbPort()
                if (detected != null) {
                    viewModel.updateLocalDevicePort(detected)
                }
                withContext(Dispatchers.Main) {
                    val latestSession =
                        if (detected != null) {
                            targetSession.copy(
                                connectionCandidates =
                                    targetSession.connectionCandidates.map {
                                        it.copy(port = detected)
                                    },
                            )
                        } else {
                            targetSession
                        }
                    onManageSession(latestSession)
                }
            }
        } else {
            onManageSession(targetSession)
        }
    }

    val handleConnectSession: (SessionData) -> Unit = { targetSession ->
        if (targetSession.isLocalDevice) {
            scope.launch(Dispatchers.IO) {
                val detected = LocalAdbManager.getInstance(context).detectActiveAdbPort()
                if (detected != null) {
                    viewModel.updateLocalDevicePort(detected)
                }
                withContext(Dispatchers.Main) {
                    viewModel.connectSession(targetSession.id)
                }
            }
        } else {
            viewModel.connectSession(targetSession.id)
        }
    }

    val lazyListState = rememberLazyListState()
    val dragState =
        rememberSessionListDragState(
            lazyListState = lazyListState,
            sessions = filteredSessions,
            onReorderCommit = viewModel::reorderSessions,
        )
    val displayedSessions = dragState.displayedSessions(filteredSessions)

    Column(modifier = Modifier.fillMaxSize()) {

        if (displayedSessions.isEmpty()) {
            EmptySessionsView()
        } else {
            val canReorder = displayedSessions.size > 1
            LazyColumn(
                state = lazyListState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                itemsIndexed(
                    items = displayedSessions,
                    key = { _, sessionData -> sessionData.id },
                ) { index, sessionData ->
                    val isDragging = dragState.draggingSessionId == sessionData.id
                    val settledDragOffset = remember(sessionData.id) { Animatable(0f) }
                    LaunchedEffect(isDragging, dragState.draggingOffsetPx) {
                        if (isDragging) {
                            settledDragOffset.snapTo(dragState.draggingOffsetPx)
                        } else if (settledDragOffset.value != 0f) {
                            settledDragOffset.animateTo(
                                targetValue = 0f,
                                animationSpec =
                                    spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMedium,
                                    ),
                            )
                        }
                    }
                    val dragScale by
                        animateFloatAsState(
                            targetValue = if (isDragging) 1.02f else 1f,
                            animationSpec =
                                spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMedium,
                                ),
                            label = "sessionCardDragScale",
                        )
                    val dragShadowElevation by
                        animateDpAsState(
                            targetValue = if (isDragging) 10.dp else 0.dp,
                            animationSpec =
                                spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMedium,
                                ),
                            label = "sessionCardDragShadow",
                        )
                    val isRemoteConnected = connectedSessionId == sessionData.id
                    val isConnecting =
                        (connectStatus is ConnectStatus.Connecting &&
                            (connectStatus as? ConnectStatus.Connecting)?.sessionId == sessionData.id) ||
                            (managementConnectStatus is ManagementConnectStatus.Connecting &&
                                (managementConnectStatus as? ManagementConnectStatus.Connecting)?.sessionId == sessionData.id)
                    val badgeState =
                        resolveSessionBadgeState(
                            sessionData = sessionData,
                            connectedAdbDeviceIds = connectedAdbDeviceIds,
                            discoveredDeviceIds = discoveredDeviceIds,
                            confirmingDeviceIds = confirmingDeviceIds,
                        )

                    SessionCard(
                        session = sessionCardModel(sessionData, isRemoteConnected),
                        sessionData = sessionData,
                        index = index,
                        modifier =
                            Modifier
                                .animateItem(
                                    fadeInSpec = null,
                                    placementSpec =
                                        if (isDragging) {
                                            null
                                        } else {
                                            spring(
                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                stiffness = Spring.StiffnessMediumLow,
                                            )
                                        },
                                    fadeOutSpec = null,
                                )
                                .zIndex(if (isDragging) 1f else 0f)
                                .graphicsLayer {
                                    translationY =
                                        if (isDragging) {
                                            dragState.draggingOffsetPx
                                        } else {
                                            settledDragOffset.value
                                        }
                                    scaleX = dragScale
                                    scaleY = dragScale
                                    alpha = if (isDragging) 0.96f else 1f
                                    shadowElevation = dragShadowElevation.toPx()
                                    shape = RoundedCornerShape(12.dp)
                                },
                        isConnected = isRemoteConnected,
                        endpointStatus = badgeState.status,
                        displayTransport = badgeState.displayTransport,
                        isConnecting = isConnecting,
                        isDragging = isDragging,
                        isAnyDragging = dragState.isAnyDragging,
                        canReorder = canReorder,
                        onDragStart = { dragState.startDrag(sessionData.id) },
                        onDragDelta = dragState::dragBy,
                        onDragEnd = dragState::finishDrag,
                        onDragCancel = dragState::cancelDrag,
                        isResettingConnection = sessionData.id in resettingConnectionSessionIds,
                        onClick = {
                            if (isRemoteConnected) {
                                onResumeConnectedSession()
                            } else if (sessionData.isLocalDevice) {
                                handleManageSession(sessionData)
                            } else {
                                viewModel.connectSession(sessionData.id)
                            }
                        },
                        onConnect = {
                            if (isRemoteConnected) {
                                onResumeConnectedSession()
                            } else {
                                handleConnectSession(sessionData)
                            }
                        },
                        onManage = { handleManageSession(sessionData) },
                        onEdit = { viewModel.showEditSessionDialog(sessionData.id) },
                        onCopy = { data -> viewModel.copySession(data) },
                        onCopyUrl = { data ->
                            scope.launch {
                                val url = viewModel.createSessionUrl(data.id) ?: return@launch
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("Screen Remote session URL", url))
                                Toast.makeText(context, sessionUrlCopied, Toast.LENGTH_SHORT).show()
                            }
                        },
                        onResetConnection = {
                            if (sessionData.id !in resettingConnectionSessionIds) {
                                resettingConnectionSessionIds += sessionData.id
                                scope.launch {
                                    val result = viewModel.resetSessionConnectionAndDetection(sessionData.id)
                                    resettingConnectionSessionIds -= sessionData.id
                                    Toast.makeText(
                                        context,
                                        if (result.isSuccess) {
                                            connectionResetSuccess
                                        } else {
                                            result.exceptionOrNull()?.message
                                                ?.takeIf(String::isNotBlank)
                                                ?.let { "$connectionResetFailed: $it" }
                                                ?: connectionResetFailed
                                        },
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            }
                        },
                        onDelete = {
                            sessionToDelete = sessionCardModel(sessionData, isConnected = false)
                        },
                        isNotificationMonitoring =
                            com.screen.remote.android.feature.remote.notification.NotificationMonitorManager
                                .monitoringSessionId == sessionData.id,
                        onStartNotificationMonitor = {
                            com.screen.remote.android.feature.remote.notification.NotificationMonitorManager.start(
                                context,
                                sessionData,
                                settings.notifyAllNotificationsOnStart,
                                settings.blockSystemNotifications,
                            )
                        },
                        onStopNotificationMonitor = {
                            com.screen.remote.android.feature.remote.notification.NotificationMonitorManager.stop(context)
                        },
                        onQueryNotifications = {
                            queryDeviceName = sessionData.name
                            isQueryingNotifications = true
                            showQueryNotificationDialog = true
                            scope.launch {
                                val result =
                                    com.screen.remote.android.feature.remote.notification.NotificationMonitorManager
                                        .queryNotifications(context, sessionData, settings.blockSystemNotifications)
                                queriedNotifications = result
                                isQueryingNotifications = false
                            }
                        },
                    )
                }
            }
        }
    }
}

private fun List<com.screen.remote.android.infrastructure.adb.usb.UsbDeviceInfo>.toDeviceIdentifiers(): Set<String> =
    flatMap { device -> listOf(device.serialNumber, device.deviceName) }
        .mapNotNull { it.trim().takeIf(String::isNotEmpty) }
        .mapTo(linkedSetOf(), DeviceTransportSerial::usb)

@Composable
private fun SessionDeleteDialog(
    sessionToDelete: ScrcpySession?,
    onConfirmDelete: (ScrcpySession) -> Unit,
    onDismiss: () -> Unit,
) {
    if (sessionToDelete == null) {
        return
    }

    val txtConfirmDelete = rememberText(SessionTexts.SESSION_CONFIRM_DELETE)
    val txtDelete = rememberText(SessionTexts.SESSION_DELETE)
    val txtCancel = rememberText(SessionTexts.SESSION_CANCEL)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MiuixTheme.colorScheme.surface,
        title = { MiuixText(txtConfirmDelete) },
        text = {
            MiuixText(
                SessionTexts.SESSION_CONFIRM_DELETE_MESSAGE.format(sessionToDelete.name),
            )
        },
        confirmButton = {
            MiuixDangerButton(
                text = txtDelete,
                onClick = { onConfirmDelete(sessionToDelete) },
            )
        },
        dismissButton = {
            MiuixSecondaryButton(
                text = txtCancel,
                onClick = onDismiss,
            )
        },
    )
}

private fun sessionCardModel(
    sessionData: SessionData,
    isConnected: Boolean,
): ScrcpySession =
    ScrcpySession(
        id = sessionData.id,
        name = sessionData.name,
        color = SessionColor.valueOf(sessionData.color),
        isConnected = isConnected,
        hasWifi = sessionData.toConnectionCandidates().any { it.transport != ConnectionTransport.USB },
        hasWarning = false,
        isLocalDevice = sessionData.isLocalDevice,
    )


package com.screen.remote.android.feature.session.ui

import android.annotation.SuppressLint
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Wifi
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.CardDefaults as MiuixCardDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.screen.remote.android.core.common.AppColors
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.screen.remote.android.core.common.manager.rememberText
import com.screen.remote.android.core.data.repository.SessionData
import com.screen.remote.android.core.designsystem.component.IOSStyledDropdownMenu
import com.screen.remote.android.core.designsystem.component.IOSStyledDropdownMenuItem
import com.screen.remote.android.core.designsystem.component.IOSStyledDropdownMenuSwitchItem
import com.screen.remote.android.core.domain.model.ConnectionTransport
import com.screen.remote.android.core.domain.model.ScrcpySession
import com.screen.remote.android.core.i18n.SessionTexts

@SuppressLint("UseOfNonLambdaOffsetOverload")
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SessionCard(
    session: ScrcpySession,
    sessionData: SessionData?,
    index: Int,
    modifier: Modifier = Modifier,
    isConnected: Boolean = false,
    endpointStatus: SessionEndpointStatus = SessionEndpointStatus.UNAVAILABLE,
    displayTransport: ConnectionTransport = ConnectionTransport.TCP,
    isConnecting: Boolean = false,
    isDragging: Boolean = false,
    isAnyDragging: Boolean = false,
    canReorder: Boolean = false,
    onDragStart: () -> Unit = {},
    onDragDelta: (Float) -> Unit = {},
    onDragEnd: () -> Unit = {},
    onDragCancel: () -> Unit = {},
    onClick: () -> Unit = {},
    onConnect: () -> Unit = {},
    onManage: () -> Unit = {},
    onEdit: () -> Unit = {},
    onCopy: (SessionData) -> Unit = {},
    onCopyUrl: (SessionData) -> Unit = {},
    isResettingConnection: Boolean = false,
    onResetConnection: () -> Unit = {},
    onDelete: () -> Unit = {},
    onStartNotificationMonitor: () -> Unit = {},
    onStopNotificationMonitor: () -> Unit = {},
    onQueryNotifications: () -> Unit = {},
    isNotificationMonitoring: Boolean = false,
) {
    val targetCardColor = getCardColorByIndex(index)
    val cardColor by
        animateColorAsState(
            targetValue = targetCardColor,
            animationSpec = tween(durationMillis = 180),
            label = "sessionCardColor",
        )
    val cardContentColor by
        animateColorAsState(
            targetValue = cardForegroundColor(targetCardColor),
            animationSpec = tween(durationMillis = 180),
            label = "sessionCardForegroundColor",
        )
    val cardMutedContentColor = cardContentColor.copy(alpha = 0.9f)
    val connectionResetEnabled = !isConnecting && !isResettingConnection && !isAnyDragging
    var showMenu by remember { mutableStateOf(false) }
    var menuOffsetX by remember { mutableStateOf(0.dp) }
    val density = LocalDensity.current
    val currentIsConnecting by rememberUpdatedState(isConnecting)
    val currentIsAnyDragging by rememberUpdatedState(isAnyDragging)
    val currentOnClick by rememberUpdatedState(onClick)
    val txtClickToConnect = rememberText(SessionTexts.SESSION_CLICK_TO_CONNECT)
    val txtConnected = rememberText(SessionTexts.SESSION_CONNECTED)
    val txtEditSession = rememberText(SessionTexts.SESSION_EDIT)
    val txtDeleteSession = rememberText(SessionTexts.SESSION_DELETE_SESSION)
    val txtConnect = rememberText(SessionTexts.SESSION_CONNECT)
    val txtCopySession = rememberText(SessionTexts.SESSION_COPY)
    val txtCopyUrl = rememberText(SessionTexts.SESSION_COPY_URL)
    val txtManage = rememberText(SessionTexts.SESSION_MANAGE)
    val txtGameModeBadge = rememberText(SessionTexts.SESSION_GAME_MODE_BADGE)
    val txtDragToReorder = rememberText(SessionTexts.SESSION_DRAG_TO_REORDER)
    val txtResetConnection = rememberText(SessionTexts.SESSION_RESET_CONNECTION)
    val txtLocalDeviceHint = rememberText(SessionTexts.SESSION_LOCAL_DEVICE_HINT)

    LaunchedEffect(isAnyDragging) {
        if (isAnyDragging) {
            showMenu = false
        }
    }

    MiuixCard(
        modifier =
            modifier
                .fillMaxWidth()
                .height(120.dp)
                .pointerInput(session.id) {
                    detectTapGestures(
                        onTap = {
                            if (!currentIsConnecting && !currentIsAnyDragging) {
                                currentOnClick()
                            }
                        },
                        onLongPress = { offset ->
                            if (!currentIsConnecting && !currentIsAnyDragging) {
                                with(density) {
                                    menuOffsetX = offset.x.toDp() - (size.width / 2f).toDp() + 25.dp
                                }
                                showMenu = true
                            }
                        },
                    )
                },
        cornerRadius = 12.dp,
        colors =
            MiuixCardDefaults.defaultColors(
                color = cardColor,
            ),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(10.dp),
        ) {
            Row(
                modifier = Modifier.align(Alignment.TopStart),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Android,
                    contentDescription = null,
                    tint = cardContentColor,
                    modifier = Modifier.size(24.dp),
                )
                Text(
                    text = session.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = cardContentColor,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            SessionCardStatusBadge(
                modifier = Modifier.align(Alignment.TopEnd),
                displayTransport = displayTransport,
                endpointStatus = endpointStatus,
            )

            if (sessionData?.config?.gameMode == true) {
                SessionGameModeBadge(
                    modifier = Modifier.align(Alignment.CenterStart),
                    label = txtGameModeBadge,
                    contentColor = cardContentColor,
                )
            }

            Row(
                modifier =
                    Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = if (session.isLocalDevice) txtLocalDeviceHint else if (isConnected) txtConnected else txtClickToConnect,
                    style = MaterialTheme.typography.bodySmall,
                    color = cardMutedContentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )

                if (sessionData != null) {
                    IconButton(
                        onClick = onResetConnection,
                        enabled = connectionResetEnabled,
                        modifier = Modifier.size(32.dp),
                    ) {
                        if (isResettingConnection) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = cardMutedContentColor,
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = txtResetConnection,
                                tint = cardContentColor.copy(alpha = if (connectionResetEnabled) 0.9f else 0.4f),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    if (canReorder) {
                        SessionDragHandle(
                            sessionId = sessionData.id,
                            enabled = !isConnecting,
                            isDragging = isDragging,
                            tint = cardContentColor,
                            contentDescription = txtDragToReorder,
                            onDragStart = onDragStart,
                            onDragDelta = onDragDelta,
                            onDragEnd = onDragEnd,
                            onDragCancel = onDragCancel,
                        )
                    }
                }
            }

            if (showMenu && sessionData != null) {
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.TopCenter)
                            .offset(menuOffsetX, 50.dp),
                ) {
                    IOSStyledDropdownMenu(
                        offset = DpOffset.Zero,
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                    ) {
                        IOSStyledDropdownMenuItem(
                            text = txtConnect,
                            onClick = {
                                showMenu = false
                                onConnect()
                            },
                        )
                        IOSStyledDropdownMenuItem(
                            text = "打开通知",
                            textColor = if (isNotificationMonitoring) Color.Gray else MaterialTheme.colorScheme.onSurface,
                            onClick = {
                                if (!isNotificationMonitoring) {
                                    showMenu = false
                                    onStartNotificationMonitor()
                                }
                            },
                        )
                        IOSStyledDropdownMenuItem(
                            text = "关闭通知",
                            textColor = if (isNotificationMonitoring) MaterialTheme.colorScheme.onSurface else Color.Gray,
                            onClick = {
                                if (isNotificationMonitoring) {
                                    showMenu = false
                                    onStopNotificationMonitor()
                                }
                            },
                        )
                        IOSStyledDropdownMenuItem(
                            text = "查询通知",
                            onClick = {
                                showMenu = false
                                onQueryNotifications()
                            },
                        )
                        IOSStyledDropdownMenuItem(
                            text = txtManage,
                            onClick = {
                                showMenu = false
                                onManage()
                            },
                        )
                        IOSStyledDropdownMenuItem(
                            text = txtEditSession,
                            onClick = {
                                showMenu = false
                                onEdit()
                            },
                        )
                        if (!session.isLocalDevice) {
                            IOSStyledDropdownMenuItem(
                                text = txtCopySession,
                                onClick = {
                                    showMenu = false
                                    onCopy(sessionData)
                                },
                            )
                        }
                        if (!session.isLocalDevice) {
                            IOSStyledDropdownMenuItem(
                                text = txtCopyUrl,
                                onClick = {
                                    showMenu = false
                                    onCopyUrl(sessionData)
                                },
                            )
                        }
                        IOSStyledDropdownMenuItem(
                            text = txtDeleteSession,
                            onClick = {
                                showMenu = false
                                onDelete()
                            },
                            textColor = AppColors.error,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionGameModeBadge(
    label: String,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = contentColor.copy(alpha = 0.22f),
        contentColor = contentColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = Icons.Default.SportsEsports,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                color = contentColor,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun SessionCardStatusBadge(
    modifier: Modifier = Modifier,
    displayTransport: ConnectionTransport,
    endpointStatus: SessionEndpointStatus,
) {
    val transportIcon =
        when (displayTransport) {
            ConnectionTransport.TCP -> Icons.Default.Wifi
            ConnectionTransport.USB -> Icons.Default.Usb
            ConnectionTransport.MDNS -> Icons.Default.Sensors
        }
    val transportLabel = displayTransport.name
    val statusColor =
        when (endpointStatus) {
            SessionEndpointStatus.ADB_CONNECTED -> Color(0xFF00C853)
            SessionEndpointStatus.DISCOVERED -> Color(0xFFFFD700)
            SessionEndpointStatus.CONFIRMING -> MaterialTheme.colorScheme.onSurfaceVariant
            SessionEndpointStatus.UNAVAILABLE -> Color(0xFFFFD700)
        }
    val statusDescription =
        when (endpointStatus) {
            SessionEndpointStatus.ADB_CONNECTED -> SessionTexts.ENDPOINT_STATUS_ADB_CONNECTED.get()
            SessionEndpointStatus.DISCOVERED -> SessionTexts.ENDPOINT_STATUS_NEARBY.get()
            SessionEndpointStatus.CONFIRMING -> SessionTexts.ENDPOINT_STATUS_CONFIRMING.get()
            SessionEndpointStatus.UNAVAILABLE -> SessionTexts.ENDPOINT_STATUS_UNAVAILABLE.get()
        }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = transportIcon,
                    contentDescription = transportLabel,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(16.dp),
                )
                Icon(
                    imageVector =
                        when (endpointStatus) {
                            SessionEndpointStatus.ADB_CONNECTED -> Icons.Default.FlashOn
                            SessionEndpointStatus.DISCOVERED -> Icons.Default.FlashOn
                            SessionEndpointStatus.CONFIRMING -> Icons.Default.Refresh
                            SessionEndpointStatus.UNAVAILABLE -> Icons.Default.Warning
                        },
                    contentDescription = statusDescription,
                    tint = statusColor,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
    }
}

fun getCardColorByIndex(index: Int): Color {
    val colors =
        listOf(
            Color(0xFF4A90E2),
            Color(0xFFFF6B6B),
            Color(0xFF4ECDC4),
            Color(0xFFFFBE0B),
            Color(0xFF9B59B6),
            Color(0xFF2ECC71),
            Color(0xFFFF8C42),
            Color(0xFF3498DB),
        )
    return colors[index % colors.size]
}

fun cardForegroundColor(background: Color): Color =
    if (background.luminance() > 0.5f) Color(0xFF1C1C1E) else Color.White

@Composable
fun EmptySessionsView() {
    val txtNoSessions = rememberText(SessionTexts.SESSION_NO_SESSIONS)
    val txtEmptyHint = rememberText(SessionTexts.SESSION_EMPTY_HINT)

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Default.Wifi,
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = txtNoSessions,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = txtEmptyHint,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
            modifier = Modifier.padding(horizontal = 32.dp),
        )
    }
}

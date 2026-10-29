package com.screen.remote.android.feature.device.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.screen.remote.android.core.common.util.formatHostPort
import com.screen.remote.android.core.designsystem.component.DialogPage
import com.screen.remote.android.core.designsystem.component.SectionTitle
import com.screen.remote.android.core.i18n.AdbTexts
import com.screen.remote.android.feature.device.data.PairingStatus
import com.screen.remote.android.feature.device.viewmodel.DevicePairingViewModel
import com.screen.remote.android.infrastructure.adb.mdns.MdnsSessionDiscoveryManager
import com.screen.remote.android.infrastructure.adb.pairing.AdbQrPairingCredentials
import com.screen.remote.android.infrastructure.adb.pairing.AdbQrPairingCredentialsGenerator
import com.screen.remote.android.infrastructure.adb.pairing.findQrPairingService
import kotlin.time.Duration.Companion.milliseconds

/**
 * ADB 无线调试配对对话框入口。
 *
 * 入口层只负责状态装配、提交流程和委托子视图。
 */
@Composable
fun AdbPairingDialog(
    onDismiss: () -> Unit,
    initialHostPort: String = "",
    viewModel: DevicePairingViewModel = viewModel(),
) {
    val context = LocalContext.current
    val pairingStatus by viewModel.pairingStatus.collectAsState()
    val pairingResult by viewModel.pairingResult.collectAsState()
    val pairingHistory by viewModel.pairingHistory.collectAsState()
    val mdnsManager = remember { MdnsSessionDiscoveryManager.get() }
    val mdnsState by mdnsManager.state.collectAsState()

    var showClearHistoryDialog by remember { mutableStateOf(false) }
    var pairingMethod by remember(initialHostPort) {
        mutableStateOf(if (initialHostPort.isBlank()) PairingMethod.QR_CODE else PairingMethod.PAIRING_CODE)
    }
    var hostPort by remember(initialHostPort) { mutableStateOf(initialHostPort) }
    var pairingCode by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf("") }
    var selectedMdnsDeviceSerial by remember { mutableStateOf<String?>(null) }
    var qrCredentials by remember { mutableStateOf<AdbQrPairingCredentials?>(null) }
    var consumedQrServiceName by remember { mutableStateOf<String?>(null) }
    var qrPairingCompleted by remember { mutableStateOf(false) }
    var qrPairingFailed by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.loadPairingHistory(context)
    }

    DisposableEffect(mdnsManager) {
        val lease = mdnsManager.acquireInteractiveDiscovery()
        onDispose {
            lease.close()
        }
    }

    LaunchedEffect(pairingMethod) {
        if (pairingMethod == PairingMethod.QR_CODE && qrCredentials == null) {
            qrCredentials = AdbQrPairingCredentialsGenerator.create()
        }
    }

    LaunchedEffect(pairingResult, pairingMethod) {
        pairingResult?.let { result ->
            if (pairingMethod == PairingMethod.QR_CODE) {
                qrPairingCompleted = result.success
                qrPairingFailed = !result.success
            }
            if (result.success) {
                kotlinx.coroutines.delay(2000.milliseconds)
                viewModel.resetPairingStatus()
            }
        }
    }

    LaunchedEffect(
        pairingMethod,
        pairingStatus,
        qrCredentials,
        mdnsState.connectServices,
        qrPairingCompleted,
    ) {
        if (
            pairingMethod != PairingMethod.QR_CODE ||
            pairingStatus != PairingStatus.IDLE ||
            qrPairingCompleted
        ) {
            return@LaunchedEffect
        }
        val credentials = qrCredentials ?: return@LaunchedEffect
        if (consumedQrServiceName == credentials.serviceName) return@LaunchedEffect
        val pairingService = mdnsState.connectServices.findQrPairingService(credentials) ?: return@LaunchedEffect

        consumedQrServiceName = credentials.serviceName
        qrPairingFailed = false
        viewModel.pairWithQrCode(
            context = context,
            ipAddress = pairingService.host,
            port = pairingService.port.toString(),
            pairingPassword = credentials.password,
        )
    }

    DialogPage(
        title = AdbTexts.PAIRING_TITLE.get(),
        onDismiss = {
            viewModel.resetPairingStatus()
            onDismiss()
        },
        showBackButton = true,
        enableScroll = true,
        rightButtonText = AdbTexts.BUTTON_PAIR.get().takeIf { pairingMethod == PairingMethod.PAIRING_CODE },
        rightButtonEnabled = hostPort.isNotEmpty() && pairingCode.isNotEmpty(),
        onRightButtonClick =
            if (pairingMethod == PairingMethod.PAIRING_CODE) {
                {
                    performPairing(
                        hostPort = hostPort,
                        pairingCode = pairingCode,
                        onError = { errorMessage = it },
                        onPair = { host, port, code ->
                            viewModel.pairWithCode(
                                context = context,
                                ipAddress = host,
                                port = port,
                                pairingCode = code,
                                mdnsDeviceSerial = selectedMdnsDeviceSerial,
                            )
                        },
                    )
                }
            } else {
                null
            },
    ) {
        SectionTitle(AdbTexts.PAIRING_METHOD_TITLE.get())
        PairingMethodCard(
            selectedMethod = pairingMethod,
            onMethodSelected = { selectedMethod ->
                pairingMethod = selectedMethod
                errorMessage = ""
                viewModel.resetPairingStatus()
            },
        )

        SectionTitle(AdbTexts.PAIRING_INSTRUCTION_TITLE.get())
        PairingInstructionCard(
            content =
                if (pairingMethod == PairingMethod.QR_CODE) {
                    AdbTexts.QR_CODE_DESCRIPTION.get()
                } else {
                    AdbTexts.PAIRING_INSTRUCTION_CONTENT.get()
                },
        )

        if (pairingMethod == PairingMethod.QR_CODE) {
            SectionTitle(AdbTexts.QR_CODE_TITLE.get())
            QrPairingCard(
                credentials = qrCredentials,
                state =
                    when {
                        qrPairingCompleted -> QrPairingCardState.SUCCESS
                        pairingStatus == PairingStatus.CONNECTING || pairingStatus == PairingStatus.PAIRING -> {
                            QrPairingCardState.PAIRING
                        }

                        qrPairingFailed -> QrPairingCardState.FAILED
                        else -> QrPairingCardState.WAITING
                    },
                onRegenerate = {
                    qrCredentials = AdbQrPairingCredentialsGenerator.create()
                    consumedQrServiceName = null
                    qrPairingCompleted = false
                    qrPairingFailed = false
                    viewModel.resetPairingStatus()
                },
            )
        } else {
            if (pairingHistory.isNotEmpty()) {
                SectionTitle(AdbTexts.PAIRING_HISTORY_TITLE.get())
                PairingHistoryCard(
                    history = pairingHistory,
                    onClearHistory = { showClearHistoryDialog = true },
                    onDeleteHistory = { selectedHostPort ->
                        viewModel.deletePairingHistoryItem(context, selectedHostPort)
                    },
                    onSelectHistory = { selectedHostPort ->
                        hostPort = mergeSelectedHostWithCurrentPort(selectedHostPort, hostPort)
                        selectedMdnsDeviceSerial = null
                        errorMessage = ""
                    },
                )
            }

            SectionTitle(AdbTexts.PAIRING_DISCOVERY_TITLE.get())
            PairingDiscoveryCard(
                loading = mdnsState.loading,
                services = mdnsState.connectServices,
                onSelectService = { service ->
                    hostPort = formatHostPort(service.host, service.port.toString())
                    selectedMdnsDeviceSerial = service.deviceSerial
                    errorMessage = ""
                },
            )

            SectionTitle(AdbTexts.PAIRING_INFO_TITLE.get())
            PairingInputCard(
                hostPort = hostPort,
                onHostPortChange = {
                    hostPort = it
                    selectedMdnsDeviceSerial = null
                    errorMessage = ""
                },
                pairingCode = pairingCode,
                onPairingCodeChange = {
                    pairingCode = it
                    errorMessage = ""
                },
                errorMessage = errorMessage,
            )
        }
    }

    PairingDialogOverlays(
        pairingStatus = pairingStatus,
        pairingResult = pairingResult,
        showClearHistoryDialog = showClearHistoryDialog,
        onDismissStatus = viewModel::resetPairingStatus,
        onConfirmClearHistory = {
            viewModel.clearPairingHistory(context)
            showClearHistoryDialog = false
        },
        onDismissClearHistory = { showClearHistoryDialog = false },
    )
}

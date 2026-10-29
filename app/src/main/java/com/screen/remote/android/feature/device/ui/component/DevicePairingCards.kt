package com.screen.remote.android.feature.device.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.screen.remote.android.core.common.AdbPairingConstants
import com.screen.remote.android.core.common.AppDimens
import com.screen.remote.android.core.common.util.formatHostPort
import com.screen.remote.android.core.common.util.parseHostPort
import com.screen.remote.android.core.designsystem.component.AppDivider
import com.screen.remote.android.core.i18n.AdbTexts
import com.screen.remote.android.feature.device.data.PairingHistoryItem
import com.screen.remote.android.feature.session.ui.component.CompactSegmentedChoiceRow
import com.screen.remote.android.feature.session.ui.component.LabeledTextField
import com.screen.remote.android.infrastructure.adb.mdns.MdnsDiscoveredConnectService
import top.yukonga.miuix.kmp.basic.Card as MiuixCard

internal enum class PairingMethod {
    QR_CODE,
    PAIRING_CODE,
}

@Composable
internal fun PairingMethodCard(
    selectedMethod: PairingMethod,
    onMethodSelected: (PairingMethod) -> Unit,
) {
    MiuixCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = AppDimens.cardCornerRadius,
    ) {
        CompactSegmentedChoiceRow(
            text = AdbTexts.PAIRING_METHOD_LABEL.get(),
            choices =
                listOf(
                    PairingMethod.QR_CODE to AdbTexts.PAIRING_TAB_QR_CODE.get(),
                    PairingMethod.PAIRING_CODE to AdbTexts.PAIRING_TAB_PAIRING_CODE.get(),
                ),
            selectedChoice = selectedMethod,
            onChoiceChange = onMethodSelected,
        )
    }
}

@Composable
internal fun PairingDiscoveryCard(
    loading: Boolean,
    services: List<MdnsDiscoveredConnectService>,
    onSelectService: (MdnsDiscoveredConnectService) -> Unit,
) {
    MiuixCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = AppDimens.cardCornerRadius,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            when {
                services.isNotEmpty() -> {
                    services.forEachIndexed { index, service ->
                        if (index > 0) {
                            AppDivider()
                        }
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .height(AppDimens.listItemHeight)
                                    .then(
                                        if (service.requiresPairing && !service.confirming) {
                                            Modifier.clickable { onSelectService(service) }
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .padding(horizontal = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = service.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text =
                                    if (service.confirming) {
                                        AdbTexts.PAIRING_DISCOVERY_CONFIRMING.get()
                                    } else if (service.requiresPairing) {
                                        AdbTexts.PAIRING_DISCOVERY_PAIRABLE.get()
                                    } else if (service.previouslyPaired) {
                                        AdbTexts.PAIRING_DISCOVERY_RECORDED.get()
                                    } else {
                                        AdbTexts.PAIRING_DISCOVERY_DISCOVERED.get()
                                    },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp),
                            )
                            if (service.requiresPairing && !service.confirming) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }

                loading -> {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(AppDimens.listItemHeight)
                                .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(
                            text = AdbTexts.PAIRING_DISCOVERY_SCANNING.get(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 10.dp),
                        )
                    }
                }

                else -> {
                    Text(
                        text = AdbTexts.PAIRING_DISCOVERY_EMPTY.get(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }
            }
        }
    }
}

internal fun mergeSelectedHostWithCurrentPort(
    selectedHostPort: String,
    currentHostPort: String,
): String {
    if (parseHostPort(selectedHostPort, allowUnbracketedIpv6 = true) != null) {
        return selectedHostPort
    }

    val currentPort = parseHostPort(currentHostPort, allowUnbracketedIpv6 = true)?.port?.toString().orEmpty()
    return if (currentPort.isNotBlank()) {
        formatHostPort(selectedHostPort, currentPort)
    } else {
        selectedHostPort
    }
}

internal fun performPairing(
    hostPort: String,
    pairingCode: String,
    onError: (String) -> Unit,
    onPair: (host: String, port: String, code: String) -> Unit,
) {
    when {
        hostPort.isEmpty() || pairingCode.isEmpty() -> {
            onError(AdbTexts.ERROR_EMPTY_FIELD.get())
        }

        parseHostPort(hostPort, allowUnbracketedIpv6 = true) == null -> {
            onError(AdbTexts.ERROR_INVALID_IP.get())
        }

        pairingCode.length != AdbPairingConstants.PAIRING_CODE_LENGTH -> {
            onError(AdbTexts.ERROR_INVALID_CODE.get())
        }

        else -> {
            val endpoint = parseHostPort(hostPort, allowUnbracketedIpv6 = true)
            if (endpoint == null) {
                onError(AdbTexts.ERROR_INVALID_IP.get())
                return
            }

            if (endpoint.port < AdbPairingConstants.MIN_PORT || endpoint.port > AdbPairingConstants.MAX_PORT) {
                onError(AdbTexts.ERROR_INVALID_PORT.get())
                return
            }

            onPair(endpoint.host, endpoint.port.toString(), pairingCode)
        }
    }
}

@Composable
internal fun PairingInstructionCard(content: String = AdbTexts.PAIRING_INSTRUCTION_CONTENT.get()) {
    MiuixCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = AppDimens.cardCornerRadius,
    ) {
        Text(
            text = content,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Composable
internal fun PairingHistoryCard(
    history: List<PairingHistoryItem>,
    onClearHistory: () -> Unit,
    onDeleteHistory: (hostPort: String) -> Unit,
    onSelectHistory: (hostPort: String) -> Unit,
) {
    MiuixCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = AppDimens.cardCornerRadius,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            history.forEachIndexed { index, item ->
                if (index > 0) {
                    AppDivider()
                }

                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(AppDimens.listItemHeight)
                            .clickable { onSelectHistory(item.hostPort) }
                            .padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = item.hostPort,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = item.getFormattedTime(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                    IconButton(
                        onClick = { onDeleteHistory(item.hostPort) },
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            AppDivider()

            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(AppDimens.listItemHeight)
                        .clickable(onClick = onClearHistory)
                        .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = AdbTexts.PAIRING_HISTORY_CLEAR.get(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
internal fun PairingInputCard(
    hostPort: String,
    onHostPortChange: (String) -> Unit,
    pairingCode: String,
    onPairingCodeChange: (String) -> Unit,
    errorMessage: String,
) {
    MiuixCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = AppDimens.cardCornerRadius,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            LabeledTextField(
                label = AdbTexts.PAIRING_HOST_PORT_LABEL.get(),
                value = hostPort,
                onValueChange = onHostPortChange,
                placeholder = "192.168.1.100:12345",
                keyboardType = KeyboardType.Text,
            )

            AppDivider()

            LabeledTextField(
                label = AdbTexts.PAIRING_CODE_LABEL.get(),
                value = pairingCode,
                onValueChange = {
                    if (it.length <= AdbPairingConstants.PAIRING_CODE_LENGTH && it.all(Char::isDigit)) {
                        onPairingCodeChange(it)
                    }
                },
                placeholder = "123456",
                keyboardType = KeyboardType.Number,
            )

            if (errorMessage.isNotEmpty()) {
                AppDivider()
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
        }
    }
}

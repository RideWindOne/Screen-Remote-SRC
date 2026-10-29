package com.screen.remote.android.feature.device.ui.component

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.screen.remote.android.core.common.AppDimens
import com.screen.remote.android.core.designsystem.component.AppDivider
import com.screen.remote.android.core.i18n.AdbTexts
import com.screen.remote.android.infrastructure.adb.pairing.AdbQrPairingCredentials
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton

internal enum class QrPairingCardState {
    WAITING,
    PAIRING,
    SUCCESS,
    FAILED,
}

@Composable
internal fun QrPairingCard(
    credentials: AdbQrPairingCredentials?,
    state: QrPairingCardState,
    onRegenerate: () -> Unit,
) {
    val qrBitmap =
        remember(credentials?.qrPayload) {
            credentials?.let { value ->
                runCatching { generateQrBitmap(value.qrPayload) }.getOrNull()
            }
        }

    MiuixCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = AppDimens.cardCornerRadius,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (qrBitmap != null) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = AdbTexts.QR_CODE_CONTENT_DESCRIPTION.get(),
                        contentScale = ContentScale.FillBounds,
                        modifier =
                            Modifier
                                .fillMaxWidth(0.68f)
                                .aspectRatio(1f)
                                .background(Color.White)
                                .padding(4.dp),
                    )
                }
            } else {
                Text(
                    text = AdbTexts.ERROR_QR_CODE_GENERATE_FAILED.get(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(16.dp),
                )
            }

            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (state == QrPairingCardState.WAITING || state == QrPairingCardState.PAIRING) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                }
                Text(
                    text =
                        when (state) {
                            QrPairingCardState.WAITING -> AdbTexts.QR_CODE_WAITING_SCAN.get()
                            QrPairingCardState.PAIRING -> AdbTexts.QR_CODE_PAIRING.get()
                            QrPairingCardState.SUCCESS -> AdbTexts.QR_CODE_PAIRING_SUCCESS.get()
                            QrPairingCardState.FAILED -> AdbTexts.QR_CODE_PAIRING_RETRY.get()
                        },
                    style = MaterialTheme.typography.bodySmall,
                    color =
                        when (state) {
                            QrPairingCardState.SUCCESS -> MaterialTheme.colorScheme.primary
                            QrPairingCardState.FAILED -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    textAlign = TextAlign.Center,
                )
            }

            AppDivider()

            MiuixTextButton(
                text = AdbTexts.QR_CODE_REGENERATE.get(),
                onClick = onRegenerate,
                enabled = state != QrPairingCardState.PAIRING,
                colors =
                    MiuixButtonDefaults.textButtonColors(
                        color = Color.Transparent,
                        disabledColor = Color.Transparent,
                        textColor = MaterialTheme.colorScheme.primary,
                    ),
            )
        }
    }
}

private fun generateQrBitmap(
    payload: String,
    size: Int = 512,
): Bitmap {
    val matrix =
        QRCodeWriter().encode(
            payload,
            BarcodeFormat.QR_CODE,
            size,
            size,
            mapOf(
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
                EncodeHintType.MARGIN to 2,
            ),
        )
    val pixels =
        IntArray(size * size) { index ->
            val x = index % size
            val y = index / size
            if (matrix[x, y]) AndroidColor.BLACK else AndroidColor.WHITE
        }
    return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
}

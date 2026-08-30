package com.screen.remote.android.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Description
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.screen.remote.android.core.common.manager.LogManager
import com.screen.remote.android.core.i18n.LogTexts
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun LogFileItem(
    file: File,
    isCurrent: Boolean = false,
    onView: () -> Unit,
    onDelete: () -> Unit,
) {
    val dateFormat = remember { SimpleDateFormat("yyyy年MM月dd日 HH:mm", Locale.getDefault()) }

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = file.name,
                    style = MiuixTheme.textStyles.headline1,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = dateFormat.format(Date(file.lastModified())),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Row(
                    modifier =
                        Modifier
                            .clickable(onClick = onView)
                            .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Default.Description,
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = LogTexts.LOG_VIEW_BUTTON.get(),
                        color = MiuixTheme.colorScheme.primary,
                        style = MiuixTheme.textStyles.body1,
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    modifier = Modifier.width(60.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = formatFileSize(file.length()),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        textAlign = TextAlign.Center,
                    )
                }
                if (isCurrent) {
                    Button(
                        onClick = onView,
                        modifier =
                            Modifier
                                .width(60.dp)
                                .height(24.dp),
                        minWidth = 60.dp,
                        minHeight = 24.dp,
                        insideMargin = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                        colors = ButtonDefaults.buttonColorsPrimary(),
                    ) {
                        Text(LogTexts.LOG_CURRENT_BUTTON.get(), style = MiuixTheme.textStyles.body2)
                    }
                } else {
                    Box(modifier = Modifier.height(24.dp))
                }
                TextButton(
                    text = LogTexts.LOG_DELETE_BUTTON.get(),
                    onClick = onDelete,
                    modifier =
                        Modifier
                            .width(60.dp)
                            .height(24.dp),
                    minWidth = 60.dp,
                    minHeight = 24.dp,
                    insideMargin = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                    colors =
                        ButtonDefaults.textButtonColors(
                            color = Color.Transparent,
                            disabledColor = Color.Transparent,
                            textColor = MiuixTheme.colorScheme.error,
                            disabledTextColor = MiuixTheme.colorScheme.error.copy(alpha = 0.38f),
                        ),
                )
            }
        }

        if (file != LogManager.getLogFiles().firstOrNull()) {
            HorizontalDivider(thickness = 0.5.dp)
        }
    }
}

fun formatFileSize(size: Long): String =
    when {
        size < 1024 -> "$size B"
        size < 1024 * 1024 -> "${size / 1024} KB"
        size < 1024 * 1024 * 1024 -> "${size / (1024 * 1024)} MB"
        else -> "${size / (1024 * 1024 * 1024)} GB"
    }

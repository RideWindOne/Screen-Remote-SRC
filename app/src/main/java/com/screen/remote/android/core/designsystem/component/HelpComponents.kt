package com.screen.remote.android.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.screen.remote.android.core.i18n.CommonTexts
import com.screen.remote.android.core.designsystem.component.IOSAlertDialog as AlertDialog

/**
 * 帮助图标组件
 * 点击后显示帮助说明对话框
 *
 * @param helpText 帮助说明文本
 * @param modifier 修饰符
 */
@Composable
fun HelpIcon(
    helpText: String,
    modifier: Modifier = Modifier,
) {
    var showDialog by remember { mutableStateOf(false) }

    Box(
        modifier =
            modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                .clickable { showDialog = true },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = CommonTexts.HELP_ICON_DESCRIPTION.get(),
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
        )
    }

    if (showDialog) {
        HelpDialog(
            helpText = helpText,
            onDismiss = { showDialog = false },
        )
    }
}

/**
 * 帮助说明对话框
 *
 * @param helpText 帮助说明文本
 * @param onDismiss 关闭回调
 */
@Composable
private fun HelpDialog(
    helpText: String,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.padding(horizontal = 24.dp),
        widthRatio = 0.75f,
        title = {
            Text(
                text = CommonTexts.HELP_DIALOG_TITLE.get(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            LinkifiedHelpText(helpText)
        },
        confirmButton = {
            MiuixTextButton(
                text = CommonTexts.BUTTON_CLOSE.get(),
                onClick = onDismiss,
                colors = MiuixButtonDefaults.textButtonColors(
                    color = Color.Transparent,
                    disabledColor = Color.Transparent,
                    textColor = MaterialTheme.colorScheme.primary,
                ),
            )
        },
    )
}

@Suppress("DEPRECATION")
@Composable
private fun LinkifiedHelpText(helpText: String) {
    val uriHandler = LocalUriHandler.current
    val linkColor = MaterialTheme.colorScheme.primary
    val linkPattern = remember { Regex("https?://\\S+") }
    val annotatedText =
        remember(helpText, linkColor) {
            buildAnnotatedString {
                var cursor = 0
                linkPattern.findAll(helpText).forEach { match ->
                    append(helpText.substring(cursor, match.range.first))
                    pushStringAnnotation(tag = "URL", annotation = match.value)
                    pushStyle(SpanStyle(color = linkColor))
                    append(match.value)
                    pop()
                    pop()
                    cursor = match.range.last + 1
                }
                append(helpText.substring(cursor))
            }
        }
    ClickableText(
        text = annotatedText,
        style =
            MaterialTheme.typography.bodyMedium.copy(
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
        onClick = { offset ->
            annotatedText
                .getStringAnnotations(tag = "URL", start = offset, end = offset)
                .firstOrNull()
                ?.let { annotation -> uriHandler.openUri(annotation.item) }
        },
    )
}

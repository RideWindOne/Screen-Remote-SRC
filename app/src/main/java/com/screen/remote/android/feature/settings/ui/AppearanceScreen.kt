package com.screen.remote.android.feature.settings.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.screen.remote.android.core.common.AppDimens
import com.screen.remote.android.core.common.IosDesignTokens
import com.screen.remote.android.core.common.LogTags
import com.screen.remote.android.core.common.constants.AppTextSizes
import com.screen.remote.android.core.common.manager.LogManager
import com.screen.remote.android.core.common.manager.rememberText
import com.screen.remote.android.core.designsystem.component.DialogPage
import com.screen.remote.android.core.designsystem.component.SectionTitle
import com.screen.remote.android.core.designsystem.theme.ScreenRemoteMiuixTheme
import com.screen.remote.android.core.domain.model.ThemeMode
import com.screen.remote.android.core.i18n.SettingsTexts
import com.screen.remote.android.feature.session.viewmodel.MainViewModel
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider as MiuixHorizontalDivider
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun AppearanceScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
) {
    val settings by viewModel.settings.collectAsState()

    val txtTitle = rememberText(SettingsTexts.APPEARANCE_TITLE)
    val txtSectionTitle = rememberText(SettingsTexts.THEME_SECTION_TITLE)
    val txtSystem = rememberText(SettingsTexts.THEME_SYSTEM)
    val txtDark = rememberText(SettingsTexts.THEME_DARK)
    val txtLight = rememberText(SettingsTexts.THEME_LIGHT)

    ScreenRemoteMiuixTheme(themeMode = settings.themeMode) {
        DialogPage(
            title = txtTitle,
            onDismiss = onBack,
        ) {
            SectionTitle(txtSectionTitle)
            Card(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = AppDimens.cardCornerRadius,
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    ThemeOption(
                        title = txtSystem,
                        isSelected = settings.themeMode == ThemeMode.SYSTEM,
                        onClick = {
                            LogManager.d(
                                LogTags.APP,
                                "Click to follow the system, current topic: ${settings.themeMode}",
                            )
                            viewModel.updateSettings(settings.copy(themeMode = ThemeMode.SYSTEM))
                        },
                    )

                    MiuixHorizontalDivider(
                        modifier = Modifier.padding(horizontal = IosDesignTokens.standardHorizontalPadding),
                        thickness = 0.5.dp,
                        color = MiuixTheme.colorScheme.dividerLine,
                    )

                    ThemeOption(
                        title = txtLight,
                        isSelected = settings.themeMode == ThemeMode.LIGHT,
                        onClick = {
                            LogManager.d(
                                LogTags.APP,
                                "Click on light mode, current theme: ${settings.themeMode}",
                            )
                            viewModel.updateSettings(settings.copy(themeMode = ThemeMode.LIGHT))
                        },
                    )

                    MiuixHorizontalDivider(
                        modifier = Modifier.padding(horizontal = IosDesignTokens.standardHorizontalPadding),
                        thickness = 0.5.dp,
                        color = MiuixTheme.colorScheme.dividerLine,
                    )

                    ThemeOption(
                        title = txtDark,
                        isSelected = settings.themeMode == ThemeMode.DARK,
                        onClick = {
                            LogManager.d(
                                LogTags.APP,
                                "Click on dark mode, current theme: ${settings.themeMode}",
                            )
                            viewModel.updateSettings(settings.copy(themeMode = ThemeMode.DARK))
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemeOption(
    title: String,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(AppDimens.themeOptionHeight)
                .clickable(onClick = onClick)
                .padding(horizontal = IosDesignTokens.standardHorizontalPadding),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MiuixText(
            text = title,
            fontSize = AppTextSizes.body,
            fontWeight = FontWeight.Normal,
            color = MiuixTheme.colorScheme.onSurface,
        )

        if (isSelected) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = "已选择",
                tint = MiuixTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

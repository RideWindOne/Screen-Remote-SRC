package com.screen.remote.android.feature.settings.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.screen.remote.android.core.common.AppDimens
import com.screen.remote.android.core.common.IosDesignTokens
import com.screen.remote.android.core.common.manager.LanguageManager
import com.screen.remote.android.core.common.manager.rememberText
import com.screen.remote.android.core.designsystem.component.DialogPage
import com.screen.remote.android.core.designsystem.component.SectionTitle
import com.screen.remote.android.core.designsystem.theme.ScreenRemoteMiuixTheme
import com.screen.remote.android.core.domain.model.AppLanguage
import com.screen.remote.android.core.i18n.SettingsTexts
import com.screen.remote.android.feature.session.viewmodel.MainViewModel
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.preference.RadioButtonLocation
import top.yukonga.miuix.kmp.preference.RadioButtonPreference

@Composable
fun LanguageScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
) {
    val settings by viewModel.settings.collectAsState()

    val txtTitle = rememberText(SettingsTexts.LANGUAGE_TITLE)
    val txtSectionTitle = rememberText(SettingsTexts.LANGUAGE_SECTION_TITLE)
    val txtAuto = rememberText(SettingsTexts.LANGUAGE_AUTO)
    val txtChinese = rememberText(SettingsTexts.LANGUAGE_CHINESE)
    val txtEnglish = rememberText(SettingsTexts.LANGUAGE_ENGLISH)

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
                    LanguageOption(
                        title = txtAuto,
                        isSelected = settings.language == AppLanguage.AUTO,
                        onClick = {
                            viewModel.updateSettings(settings.copy(language = AppLanguage.AUTO))
                            LanguageManager.setLanguage(AppLanguage.AUTO)
                        },
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = IosDesignTokens.standardHorizontalPadding),
                        thickness = 0.5.dp,
                    )

                    LanguageOption(
                        title = txtChinese,
                        isSelected = settings.language == AppLanguage.CHINESE,
                        onClick = {
                            viewModel.updateSettings(settings.copy(language = AppLanguage.CHINESE))
                            LanguageManager.setLanguage(AppLanguage.CHINESE)
                        },
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = IosDesignTokens.standardHorizontalPadding),
                        thickness = 0.5.dp,
                    )

                    LanguageOption(
                        title = txtEnglish,
                        isSelected = settings.language == AppLanguage.ENGLISH,
                        onClick = {
                            viewModel.updateSettings(settings.copy(language = AppLanguage.ENGLISH))
                            LanguageManager.setLanguage(AppLanguage.ENGLISH)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun LanguageOption(
    title: String,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    RadioButtonPreference(
        title = title,
        selected = isSelected,
        onClick = onClick,
        radioButtonLocation = RadioButtonLocation.End,
        modifier =
            Modifier
                .fillMaxWidth()
                .height(AppDimens.themeOptionHeight),
        insideMargin = PaddingValues(horizontal = IosDesignTokens.standardHorizontalPadding),
    )
}

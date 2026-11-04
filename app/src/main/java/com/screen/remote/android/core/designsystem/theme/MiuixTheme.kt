package com.screen.remote.android.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.screen.remote.android.core.domain.model.ThemeMode
import com.screen.remote.android.core.common.AppColors
import com.screen.remote.android.core.common.IosDesignTokens
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme

/**
 * Miuix compatibility theme used while Screen Remote migrates page by page.
 *
 * MaterialTheme remains the application-level theme until the migration is complete,
 * so unmigrated pages keep their existing design and behavior.
 */
@Composable
fun ScreenRemoteMiuixTheme(
    themeMode: ThemeMode,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val useDarkTheme =
        when (themeMode) {
            ThemeMode.SYSTEM -> systemDark
            ThemeMode.DARK -> true
            ThemeMode.LIGHT -> false
        }

    val baseTextStyles = MiuixTheme.textStyles
    val regularTextStyles = baseTextStyles.copy(
        title1 = baseTextStyles.title1.copy(fontWeight = FontWeight.Normal),
        title2 = baseTextStyles.title2.copy(fontWeight = FontWeight.Normal),
        title3 = baseTextStyles.title3.copy(fontWeight = FontWeight.Normal),
        title4 = baseTextStyles.title4.copy(fontWeight = FontWeight.Normal, fontSize = 15.sp),
        body1 = baseTextStyles.body1.copy(fontWeight = FontWeight.Normal, fontSize = 14.sp),
        body2 = baseTextStyles.body2.copy(fontWeight = FontWeight.Normal, fontSize = 13.sp),
        headline1 = baseTextStyles.headline1.copy(fontWeight = FontWeight.Normal, fontSize = 15.sp),
        headline2 = baseTextStyles.headline2.copy(fontWeight = FontWeight.Normal),
    )

    val colors =
        if (useDarkTheme) {
            darkColorScheme(
                primary = AppColors.darkButtonPrimary,
                background = AppColors.darkBackground,
                surface = AppColors.darkBackground,
                surfaceVariant = AppColors.darkIOSSelectedBackground,
                surfaceContainer = AppColors.darkCard,
                surfaceContainerHigh = AppColors.darkDialogBackground,
                surfaceContainerHighest = AppColors.darkDialogHeader,
                onBackground = AppColors.darkTextPrimary,
                onSurface = AppColors.darkTextPrimary,
                dividerLine = AppColors.darkDivider.copy(alpha = 0.4f),
            )
        } else {
            lightColorScheme(
                primary = AppColors.iOSBlue,
                background = AppColors.lightBackground,
                surface = AppColors.lightSurface,
                surfaceVariant = AppColors.lightSurfaceMuted,
                surfaceContainer = AppColors.lightSurface,
                surfaceContainerHigh = AppColors.lightSurfaceMuted,
                onBackground = AppColors.lightTextPrimary,
                onSurface = AppColors.lightTextPrimary,
                dividerLine = AppColors.lightDivider.copy(alpha = IosDesignTokens.dividerAlpha),
            )
        }

    MiuixTheme(
        colors = colors,
        textStyles = regularTextStyles,
        content = content,
    )
}

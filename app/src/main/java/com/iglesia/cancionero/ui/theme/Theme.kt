package com.iglesia.cancionero.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.iglesia.cancionero.domain.ThemeMode

private val LightColors = lightColorScheme(
    primary = WinePrimary,
    onPrimary = OnWinePrimary,
    primaryContainer = WineContainer,
    onPrimaryContainer = OnWineContainer,
    secondary = GoldSecondary,
    onSecondary = OnGoldSecondary,
    secondaryContainer = GoldContainer,
    onSecondaryContainer = OnGoldContainer,
    tertiary = SlateTertiary,
    onTertiary = OnSlateTertiary,
    tertiaryContainer = SlateContainer,
    onTertiaryContainer = OnSlateTertiaryContainer,
    background = ParchmentBackground,
    onBackground = OnParchment,
    surface = ParchmentSurface,
    onSurface = OnParchment,
    surfaceVariant = ParchmentSurfaceVariant,
    onSurfaceVariant = OnParchmentVariant,
    outline = ParchmentOutline,
    outlineVariant = ParchmentOutlineVariant
)

private val DarkColors = darkColorScheme(
    primary = RosePrimaryDark,
    onPrimary = OnRosePrimaryDark,
    primaryContainer = RoseContainerDark,
    onPrimaryContainer = OnRoseContainerDark,
    secondary = GoldSecondaryDark,
    onSecondary = OnGoldSecondaryDark,
    secondaryContainer = GoldContainerDark,
    onSecondaryContainer = OnGoldContainerDark,
    tertiary = SlateTertiaryDark,
    onTertiary = OnSlateTertiaryDark,
    tertiaryContainer = SlateContainerDark,
    onTertiaryContainer = OnSlateContainerDark,
    background = NightBackground,
    onBackground = OnNight,
    surface = NightSurface,
    onSurface = OnNight,
    surfaceVariant = NightSurfaceVariant,
    onSurfaceVariant = OnNightVariant,
    outline = NightOutline,
    outlineVariant = NightOutlineVariant
)

data class SanctuaryExtraColors(
    val chord: Color,
    val section: Color,
    val audioBadge: Color,
    val audioBadgeBg: Color,
    val pdfBadge: Color,
    val pdfBadgeBg: Color
)

val LocalSanctuaryColors = staticCompositionLocalOf {
    SanctuaryExtraColors(
        chord = ChordLightColor,
        section = SectionLightColor,
        audioBadge = AudioBadgeLight,
        audioBadgeBg = AudioBadgeBgLight,
        pdfBadge = PdfBadgeLight,
        pdfBadgeBg = PdfBadgeBgLight
    )
}

@Composable
fun CancioneroTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (darkTheme) DarkColors else LightColors
    val extraColors = if (darkTheme) {
        SanctuaryExtraColors(
            chord = ChordDarkColor,
            section = SectionDarkColor,
            audioBadge = AudioBadgeDark,
            audioBadgeBg = AudioBadgeBgDark,
            pdfBadge = PdfBadgeDark,
            pdfBadgeBg = PdfBadgeBgDark
        )
    } else {
        SanctuaryExtraColors(
            chord = ChordLightColor,
            section = SectionLightColor,
            audioBadge = AudioBadgeLight,
            audioBadgeBg = AudioBadgeBgLight,
            pdfBadge = PdfBadgeLight,
            pdfBadgeBg = PdfBadgeBgLight
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            window.statusBarColor = colorScheme.background.toArgb()
            window.navigationBarColor = colorScheme.surface.toArgb()
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalSanctuaryColors provides extraColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SanctuaryTypography,
            content = content
        )
    }
}

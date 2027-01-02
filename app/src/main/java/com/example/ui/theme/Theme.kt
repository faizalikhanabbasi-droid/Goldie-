package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.AppThemeStyle

@Immutable
data class GoldyGlassTokens(
    val themeStyle: AppThemeStyle = AppThemeStyle.OBSIDIAN_DARK,
    val headerGlowTop: Color = ObsidianBg,
    val pillSurface: Color = Color(0xE6141418),
    val pillBorder: Color = Color(0x38FFFFFF),
    val accentColor: Color = PureWhite
)

val LocalGoldyGlass = staticCompositionLocalOf { GoldyGlassTokens() }

private val GoldyDarkColorScheme = darkColorScheme(
    primary = PureWhite,
    onPrimary = PureBlack,
    primaryContainer = ObsidianSurfaceHigh,
    onPrimaryContainer = PureWhite,
    secondary = GoldAccent,
    onSecondary = PureBlack,
    secondaryContainer = GoldAccentSoft,
    onSecondaryContainer = GoldOnContainer,
    tertiary = SkyInfo,
    onTertiary = PureBlack,
    background = ObsidianBg,
    onBackground = SoftWhite,
    surface = ObsidianSurface,
    onSurface = SoftWhite,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = MutedSilver,
    surfaceContainerLowest = PureBlack,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceElevated,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    surfaceContainerHighest = ObsidianBorder,
    outline = ObsidianBorderStrong,
    outlineVariant = ObsidianBorder,
    error = CoralError,
    onError = PureBlack,
    errorContainer = CoralErrorSoft,
    onErrorContainer = CoralError
)

private val GoldyMochaCreamColorScheme = lightColorScheme(
    primary = CreamPrimary,
    onPrimary = CreamSurface,
    primaryContainer = CreamSurfaceHigh,
    onPrimaryContainer = CreamInk,
    secondary = CreamSecondary,
    onSecondary = PureWhite,
    secondaryContainer = Color(0x33B37444),
    onSecondaryContainer = CreamInk,
    tertiary = CreamPrimary,
    onTertiary = PureWhite,
    background = CreamBg,
    onBackground = CreamInk,
    surface = CreamSurface,
    onSurface = CreamInk,
    surfaceVariant = CreamSurfaceElevated,
    onSurfaceVariant = CreamMuted,
    surfaceContainerLowest = PureWhite,
    surfaceContainerLow = CreamSurface,
    surfaceContainer = CreamSurfaceElevated,
    surfaceContainerHigh = CreamSurfaceHigh,
    surfaceContainerHighest = CreamBorder,
    outline = CreamBorder,
    outlineVariant = CreamBorder,
    error = Color(0xFFB91C1C),
    onError = PureWhite
)

private val GoldySkyFrostColorScheme = lightColorScheme(
    primary = SkyNavyPrimary,
    onPrimary = PureWhite,
    primaryContainer = SkySurfaceHigh,
    onPrimaryContainer = SkyInk,
    secondary = SkyAccentBlue,
    onSecondary = PureWhite,
    secondaryContainer = Color(0x280284C7),
    onSecondaryContainer = SkyInk,
    tertiary = Color(0xFF38BDF8),
    onTertiary = SkyNavyPrimary,
    background = SkyBg,
    onBackground = SkyInk,
    surface = SkySurface,
    onSurface = SkyInk,
    surfaceVariant = SkySurfaceElevated,
    onSurfaceVariant = SkyMuted,
    surfaceContainerLowest = PureWhite,
    surfaceContainerLow = SkySurface,
    surfaceContainer = SkySurfaceElevated,
    surfaceContainerHigh = SkySurfaceHigh,
    surfaceContainerHighest = SkyBorder,
    outline = SkyBorder,
    outlineVariant = SkyBorder,
    error = Color(0xFFDC2626),
    onError = PureWhite
)

private val GoldyLightColorScheme = lightColorScheme(
    primary = PureBlack,
    onPrimary = PureWhite,
    primaryContainer = LightSurfaceElevated,
    onPrimaryContainer = LightInk,
    secondary = GoldAccentDeep,
    onSecondary = PureWhite,
    secondaryContainer = GoldAccentSoft,
    onSecondaryContainer = LightInk,
    background = LightBg,
    onBackground = LightInk,
    surface = LightSurface,
    onSurface = LightInk,
    surfaceVariant = LightSurfaceElevated,
    onSurfaceVariant = LightMuted,
    outline = LightBorder,
    outlineVariant = LightBorder,
    error = CoralError,
    onError = PureWhite
)

val GoldyShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun GoldyTheme(
    darkTheme: Boolean = true,
    themeStyle: AppThemeStyle = if (darkTheme) AppThemeStyle.OBSIDIAN_DARK else AppThemeStyle.CLEAN_LIGHT,
    content: @Composable () -> Unit
) {
    val isDark = themeStyle == AppThemeStyle.OBSIDIAN_DARK
    val colorScheme = when (themeStyle) {
        AppThemeStyle.OBSIDIAN_DARK -> GoldyDarkColorScheme
        AppThemeStyle.MOCHA_CREAM -> GoldyMochaCreamColorScheme
        AppThemeStyle.SKY_FROST -> GoldySkyFrostColorScheme
        AppThemeStyle.CLEAN_LIGHT -> GoldyLightColorScheme
    }
    val glassTokens = when (themeStyle) {
        AppThemeStyle.OBSIDIAN_DARK -> GoldyGlassTokens(
            themeStyle = themeStyle,
            headerGlowTop = Color(0xFF0E1016),
            pillSurface = Color(0xEB121318),
            pillBorder = Color(0x38FFFFFF),
            accentColor = PureWhite
        )
        AppThemeStyle.MOCHA_CREAM -> GoldyGlassTokens(
            themeStyle = themeStyle,
            headerGlowTop = CreamHeaderGlow,
            pillSurface = Color(0xECFCF7F0),
            pillBorder = Color(0x99C7A789),
            accentColor = CreamPrimary
        )
        AppThemeStyle.SKY_FROST -> GoldyGlassTokens(
            themeStyle = themeStyle,
            headerGlowTop = SkyHeaderGlow,
            pillSurface = Color(0xEEFFFFFF),
            pillBorder = Color(0x997CC4FA),
            accentColor = SkyNavyPrimary
        )
        AppThemeStyle.CLEAN_LIGHT -> GoldyGlassTokens(
            themeStyle = themeStyle,
            headerGlowTop = Color(0xFFECEEF2),
            pillSurface = Color(0xEEFFFFFF),
            pillBorder = Color(0x66000000),
            accentColor = PureBlack
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !isDark
                    isAppearanceLightNavigationBars = !isDark
                }
            }
        }
    }

    CompositionLocalProvider(LocalGoldyGlass provides glassTokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = GoldyTypography,
            shapes = GoldyShapes,
            content = content
        )
    }
}


package com.mmk.ecotrackplus.design.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import com.mmk.ecotrackplus.core.settings.ThemeMode

// ─── Light color scheme ───────────────────────────────────────────────────────
private val EcoLightColors = lightColorScheme(
    primary            = EcoGreen500,
    onPrimary          = Color.White,
    primaryContainer   = EcoGreen100,
    onPrimaryContainer = EcoGreen950,
    secondary          = EcoBlue500,
    onSecondary        = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF0C4A6E),
    tertiary           = EcoTeal500,
    onTertiary         = Color.White,
    background         = EcoNeutral50,
    onBackground       = EcoNeutral900,
    surface            = Color.White,
    onSurface          = EcoNeutral900,
    surfaceVariant     = EcoNeutral100,
    onSurfaceVariant   = EcoNeutral700,
    outline            = EcoNeutral200,
    error              = EcoDanger,
    onError            = Color.White,
)

// ─── Dark color scheme ────────────────────────────────────────────────────────
private val EcoDarkColors = darkColorScheme(
    primary            = EcoGreen400,
    onPrimary          = EcoGreen950,
    primaryContainer   = EcoGreen900,
    onPrimaryContainer = EcoGreen100,
    secondary          = EcoBlue400,
    onSecondary        = Color(0xFF0C4A6E),
    secondaryContainer = Color(0xFF075985),
    onSecondaryContainer = Color(0xFFE0F2FE),
    tertiary           = EcoTeal400,
    onTertiary         = Color(0xFF134E4A),
    background         = Color(0xFF0A0A0A),
    onBackground       = EcoNeutral50,
    surface            = Color(0xFF171717),
    onSurface          = EcoNeutral100,
    surfaceVariant     = Color(0xFF262626),
    onSurfaceVariant   = EcoNeutral400,
    outline            = Color(0xFF404040),
    error              = Color(0xFFFCA5A5),
    onError            = Color(0xFF7F1D1D),
)

// ─── Extended eco colours exposed via CompositionLocal ───────────────────────
data class EcoExtendedColors(
    val success: Color,
    val warning: Color,
    val danger: Color,
    val ai: Color,
    val streak: Color,
    val chartColors: List<Color>,
)

val LocalEcoColors = staticCompositionLocalOf {
    EcoExtendedColors(
        success     = EcoSuccess,
        warning     = EcoWarning,
        danger      = EcoDanger,
        ai          = EcoAI,
        streak      = EcoStreak,
        chartColors = EcoChartColors,
    )
}

// ─── Theme entry point ────────────────────────────────────────────────────────
@Composable
fun EcoTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val isSystemDark = isSystemInDarkTheme()

    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemDark    // Follow system
        ThemeMode.LIGHT -> false             // Always light
        ThemeMode.DARK -> true               // Always dark
    }

    val colorScheme = if (darkTheme) EcoDarkColors else EcoLightColors

    CompositionLocalProvider(LocalEcoColors provides LocalEcoColors.current) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography  = EcoTypography,
            content     = content,
        )
    }
}

// Convenience extension
val MaterialTheme.ecoColors: EcoExtendedColors
    @Composable get() = LocalEcoColors.current

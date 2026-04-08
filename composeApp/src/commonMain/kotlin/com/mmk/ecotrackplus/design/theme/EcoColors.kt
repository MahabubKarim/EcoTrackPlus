package com.mmk.ecotrackplus.design.theme

import androidx.compose.ui.graphics.Color

/**
 * Forest Green color palette used as the primary branding for EcoTrackPlus.
 * Based on the Tailwind CSS color system.
 */
val EcoGreen50    = Color(0xFFF0FDF4)
val EcoGreen100   = Color(0xFFDCFCE7)
val EcoGreen400   = Color(0xFF4ADE80)
val EcoGreen500   = Color(0xFF22C55E)   // Primary Action color
val EcoGreen600   = Color(0xFF16A34A)
val EcoGreen700   = Color(0xFF15803D)
val EcoGreen900   = Color(0xFF14532D)
val EcoGreen950   = Color(0xFF052E16)

/**
 * Ocean Blue and Teal color palette for secondary actions and UI accents.
 */
val EcoBlue400    = Color(0xFF38BDF8)
val EcoBlue500    = Color(0xFF0EA5E9)
val EcoTeal400    = Color(0xFF2DD4BF)
val EcoTeal500    = Color(0xFF14B8A6)

/**
 * Neutral and Surface color palette for backgrounds, cards, and text labels.
 */
val EcoNeutral50  = Color(0xFFFAFAFA)
val EcoNeutral100 = Color(0xFFF5F5F5)
val EcoNeutral200 = Color(0xFFE5E5E5)
val EcoNeutral400 = Color(0xFFA3A3A3)
val EcoNeutral700 = Color(0xFF404040)
val EcoNeutral900 = Color(0xFF171717)

/**
 * Semantic colors representing specific application states or features.
 */
val EcoSuccess    = Color(0xFF22C55E)   // Success feedback
val EcoWarning    = Color(0xFFF59E0B)   // Warnings or high emissions
val EcoDanger     = Color(0xFFF87171)   // Errors or critical alerts
val EcoAI         = Color(0xFFC084FC)   // Gemini AI features branding
val EcoStreak     = Color(0xFFFBBF24)   // Gamification (streaks and badges)

/**
 * Predefined set of colors for analytical charts and data visualizations.
 */
val EcoChartColors = listOf(
    EcoGreen500, EcoBlue500, EcoTeal400, EcoWarning,
    EcoAI,       EcoDanger,  EcoGreen400, EcoBlue400,
)

/**
 * Determines the semantic color based on the amount of CO2 emissions.
 * Implements a "traffic-light" logic for immediate user feedback on impact.
 * 
 * @param co2Kg The amount of carbon dioxide in kilograms.
 */
fun footprintColor(co2Kg: Double): Color = when {
    co2Kg < 5.0  -> EcoGreen500  // Low/Good impact
    co2Kg < 10.0 -> EcoWarning   // Medium impact
    else          -> EcoDanger    // High impact
}

/**
 * Color mappings for different EcoScore performance tiers.
 */
val EcoScoreAPlus = EcoGreen500
val EcoScoreA     = EcoGreen400
val EcoScoreB     = EcoWarning
val EcoScoreC     = EcoDanger

/**
 * Reusable color constants used throughout the UI.
 */
object EcoColors {
    val GreenLight = EcoGreen500
    val Amber      = EcoStreak
}

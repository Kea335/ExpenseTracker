package com.example.expensetracker.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val BrandPink = Color(0xFFFF2B6D)

val DarkBackground = Color(0xFF121212)
val DarkSurface = Color(0xFF1E1E1E)
val DarkSurfaceHigh = Color(0xFF2A2A2A)
val DarkOnSurface = Color(0xFFF2F2F2)
val DarkOnSurfaceVariant = Color(0xFFA3A3A3)

val LightBackground = Color(0xFFF5F5F7)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceHigh = Color(0xFFECECEF)
val LightOnSurface = Color(0xFF191919)
val LightOnSurfaceVariant = Color(0xFF5F5F5F)

/**
 * Chart tokens. The categorical palette is a fixed 8-slot order that was run through
 * the colour-blindness validator against these exact surfaces (#FFFFFF light, #1E1E1E dark);
 * the dark column is its own set of steps, not an automatic flip.
 */
@Immutable
data class ChartColors(
    val categorical: List<Color>,
    val income: Color,
    val expense: Color,
    val savings: Color,
    /** Neutral colour for the folded "Qalanları" slice. */
    val rest: Color,
    val grid: Color,
    val axis: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val surface: Color,
    /** Sequential (one hue) ramp for the spending calendar, near-zero first. */
    val heat: List<Color>,
    val heatEmpty: Color,
    val good: Color,
    val warning: Color,
    val critical: Color,
    val deltaGoodText: Color,
    val deltaBadText: Color
) {
    fun category(slot: Int): Color = if (slot < 0) rest else categorical[slot % categorical.size]
}

val LightChartColors = ChartColors(
    categorical = listOf(
        Color(0xFF257DE0), Color(0xFFF47230), Color(0xFF00B894), Color(0xFFF2A600),
        Color(0xFFEE7FAC), Color(0xFF008A17), Color(0xFF6A4CE2), Color(0xFFEC4647)
    ),
    income = Color(0xFF008A17),
    expense = Color(0xFFEE7FAC),
    savings = Color(0xFF257DE0),
    rest = Color(0xFFA8A8A8),
    grid = Color(0xFFE7E7E7),
    axis = Color(0xFFC2C2C2),
    textPrimary = Color(0xFF191919),
    textSecondary = Color(0xFF666666),
    surface = LightSurface,
    heat = listOf(Color(0xFFCCE3FD), Color(0xFF84B9F3), Color(0xFF338CED), Color(0xFF2370CD), Color(0xFF0F4A96)),
    heatEmpty = Color(0xFFF0F0F2),
    good = Color(0xFF0AAC23),
    warning = Color(0xFFFBB315),
    critical = Color(0xFFDC3C3D),
    deltaGoodText = Color(0xFF006C10),
    deltaBadText = Color(0xFFB3261E)
)

val DarkChartColors = ChartColors(
    categorical = listOf(
        Color(0xFF338CED), Color(0xFFE76624), Color(0xFF00A888), Color(0xFFD28E05),
        Color(0xFFE24D8B), Color(0xFF0AAC23), Color(0xFF9887EF), Color(0xFFEB6263)
    ),
    income = Color(0xFF0AAC23),
    expense = Color(0xFFE24D8B),
    savings = Color(0xFF338CED),
    rest = Color(0xFF6E6E6E),
    grid = Color(0xFF333333),
    axis = Color(0xFF4A4A4A),
    textPrimary = Color(0xFFEFEFEF),
    textSecondary = Color(0xFF9C9C9C),
    surface = DarkSurface,
    heat = listOf(Color(0xFF0E3D7E), Color(0xFF1B64BE), Color(0xFF338CED), Color(0xFF6AABF1), Color(0xFFB6D5F8)),
    heatEmpty = Color(0xFF2A2A2A),
    good = Color(0xFF0AAC23),
    warning = Color(0xFFFBB315),
    critical = Color(0xFFDC3C3D),
    deltaGoodText = Color(0xFF53C556),
    deltaBadText = Color(0xFFFF8A80)
)

val LocalChartColors = staticCompositionLocalOf { DarkChartColors }

package co.znxdnd.echotalk.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.math.max
import kotlin.math.min

/**
 * AccessibilityThemeHelper: Applies WCAG AAA (>= 7:1) high contrast overrides
 * and larger accessible typography scaling while preserving special theme artwork layers.
 */
object AccessibilityThemeHelper {

    const val MIN_HIGH_CONTRAST_RATIO = 7.0f
    const val LARGE_ACCESSIBLE_TEXT_SCALE = 1.25f

    fun contrastRatio(foreground: Color, background: Color): Float {
        val l1 = foreground.luminance()
        val l2 = background.luminance()
        return (max(l1, l2) + 0.05f) / (min(l1, l2) + 0.05f)
    }

    fun enforceMinimumContrast(foreground: Color, background: Color, minRatio: Float = MIN_HIGH_CONTRAST_RATIO): Color {
        if (contrastRatio(foreground, background) >= minRatio) return foreground
        val lightRatio = contrastRatio(Color.White, background)
        val darkRatio = contrastRatio(Color(0xFF06080D), background)
        return if (lightRatio >= darkRatio) Color.White else Color(0xFF06080D)
    }

    fun applyHighContrastScheme(base: ColorScheme, isDark: Boolean): ColorScheme {
        val bg = if (isDark) Color(0xFF05070B) else Color(0xFFFFFFFF)
        val surface = if (isDark) Color(0xFF0C1018) else Color(0xFFFDFEFE)
        val surfaceVariant = if (isDark) Color(0xFF161D2B) else Color(0xFFF1F5F9)
        val onBg = if (isDark) Color.White else Color(0xFF05070B)
        val primary = if (isDark) Color(0xFF7DD3FC) else Color(0xFF003B73)
        val onPrimary = enforceMinimumContrast(if (isDark) Color(0xFF05070B) else Color.White, primary)
        val outline = if (isDark) Color(0xFF94A3B8) else Color(0xFF1E293B)

        return base.copy(
            primary = primary,
            onPrimary = onPrimary,
            background = bg,
            onBackground = onBg,
            surface = surface,
            onSurface = onBg,
            surfaceVariant = surfaceVariant,
            onSurfaceVariant = onBg,
            outline = outline,
            outlineVariant = outline
        )
    }

    fun effectiveTextScale(configuredScale: Float, largeTextEnabled: Boolean): Float {
        return if (largeTextEnabled) {
            max(configuredScale, LARGE_ACCESSIBLE_TEXT_SCALE).coerceIn(0.85f, 1.50f)
        } else {
            configuredScale.coerceIn(0.85f, 1.50f)
        }
    }
}

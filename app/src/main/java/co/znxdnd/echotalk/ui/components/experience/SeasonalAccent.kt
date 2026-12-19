package co.znxdnd.echotalk.ui.components.experience

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import co.znxdnd.echotalk.data.experience.ExperienceFeatureRules
import co.znxdnd.echotalk.data.experience.SeasonKind
import java.util.Calendar

/**
 * Computes a gentle seasonal accent shift within the theme's own palette.
 * Never changes backgrounds, text colours, or artwork themes (Aiko and Ichiro).
 */
object SeasonalAccent {
    fun currentSeasonFromCalendar(): SeasonKind {
        val monthOneBased = Calendar.getInstance().get(Calendar.MONTH) + 1
        return ExperienceFeatureRules.currentSeason(monthOneBased)
    }

    fun applyAccentShift(
        baseAccent: Color,
        secondaryAccent: Color,
        enabled: Boolean,
        isArtworkTheme: Boolean,
        season: SeasonKind = currentSeasonFromCalendar()
    ): Color {
        if (!enabled || isArtworkTheme) return baseAccent
        // Softly blend toward the theme's own secondary accent depending on the season.
        val weight = when (season) {
            SeasonKind.SPRING -> 0.14f
            SeasonKind.SUMMER -> 0.08f
            SeasonKind.AUTUMN -> 0.20f
            SeasonKind.WINTER -> 0.12f
        }
        return lerp(baseAccent, secondaryAccent, weight)
    }
}

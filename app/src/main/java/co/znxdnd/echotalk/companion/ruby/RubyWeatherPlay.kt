package co.znxdnd.echotalk.companion.ruby

import co.znxdnd.echotalk.weather.RainVariant
import co.znxdnd.echotalk.weather.WeatherKind

/**
 * Single choreographed step in Ruby's playful weather interaction sequence.
 * Offsets are bounded fractions/dp relative to Ruby's 160dp stage so she never clips off screen.
 */
data class RubyWeatherStep(
    val bodyAction: String,
    val earAction: String,
    val smileOpen: Boolean,
    val event: RubyCompanionEvent,
    val holdMs: Long,
    val offsetXFraction: Float = 0f,
    val offsetYDp: Float = 0f,
    val emitCatchSparkle: Boolean = false,
    val sparkleNormalizedY: Float = 0.20f,
    val emitPuddleSplash: Boolean = false,
    val puddleSplashX: Float = 0.5f
)

/**
 * Deterministic, joyful chase-and-catch & puddle-splash planner for Ruby across every weather emoji.
 * Never imports or coordinates with Aiden (strictly honors Rule 13.4).
 */
object RubyWeatherPlay {
    const val MAX_OFFSET_X_FRACTION: Float = 0.26f
    const val MAX_HOP_UP_DP: Float = 14f

    fun plan(
        kind: WeatherKind,
        reduceMotion: Boolean = false,
        batterySaver: Boolean = false,
        rainVariant: RainVariant = RainVariant.CAR_WINDSHIELD
    ): List<RubyWeatherStep> {
        if (reduceMotion) {
            return listOf(
                RubyWeatherStep(
                    bodyAction = "Curious",
                    earAction = "EarPerk",
                    smileOpen = true,
                    event = RubyCompanionEvent.CURIOUS_LOOK,
                    holdMs = 1_800L,
                    offsetXFraction = 0f,
                    offsetYDp = 0f,
                    emitCatchSparkle = false
                )
            )
        }
        val raw = when (kind) {
            WeatherKind.SNOW -> snowPlan()
            WeatherKind.AUTUMN -> autumnPlan()
            WeatherKind.SPRING -> springPlan()
            WeatherKind.RAIN -> rainPlan(rainVariant)
            WeatherKind.SUMMER -> summerPlan()
        }
        val clamped = raw.map { step ->
            step.copy(
                offsetXFraction = step.offsetXFraction.coerceIn(-MAX_OFFSET_X_FRACTION, MAX_OFFSET_X_FRACTION),
                offsetYDp = step.offsetYDp.coerceIn(-MAX_HOP_UP_DP, 0f)
            )
        }
        return if (batterySaver) {
            clamped.map { it.copy(holdMs = (it.holdMs / 2L).coerceAtLeast(180L)) }
        } else {
            clamped
        }
    }

    fun rainPuddleAftermathPlan(
        reduceMotion: Boolean = false,
        batterySaver: Boolean = false
    ): List<RubyWeatherStep> {
        if (reduceMotion) return emptyList()
        val raw = listOf(
            RubyWeatherStep("LookAround", "EarPerk", true, RubyCompanionEvent.CURIOUS_LOOK, 340L, 0f, 0f),
            RubyWeatherStep("Run", "EarFlutter", true, RubyCompanionEvent.PLAYFUL_INTERACTION, 420L, -0.18f, 0f),
            RubyWeatherStep("Hop", "EarFlutter", true, RubyCompanionEvent.HAPPY_REACTION, 440L, -0.18f, -13f, emitPuddleSplash = true, puddleSplashX = 0.34f),
            RubyWeatherStep("Dance", "EarFlutter", true, RubyCompanionEvent.POSITIVE_COMPANION_REACTION, 420L, 0.04f, -4f),
            RubyWeatherStep("Run", "EarFlutter", true, RubyCompanionEvent.PLAYFUL_INTERACTION, 420L, 0.20f, 0f),
            RubyWeatherStep("Hop", "EarFlutter", true, RubyCompanionEvent.HAPPY_REACTION, 460L, 0.20f, -14f, emitPuddleSplash = true, puddleSplashX = 0.68f),
            RubyWeatherStep("Wave", "EarPerk", true, RubyCompanionEvent.HAPPY_REACTION, 460L, 0f, 0f),
            RubyWeatherStep("Idle", "EarPerk", true, RubyCompanionEvent.IDLE, 300L, 0f, 0f)
        )
        return if (batterySaver) raw.map { it.copy(holdMs = (it.holdMs / 2L).coerceAtLeast(180L)) } else raw
    }

    private fun snowPlan(): List<RubyWeatherStep> = listOf(
        RubyWeatherStep("LookAround", "EarPerk", true, RubyCompanionEvent.CURIOUS_LOOK, 520L, 0f, 0f),
        RubyWeatherStep("Run", "EarFlutter", true, RubyCompanionEvent.PLAYFUL_INTERACTION, 540L, -0.22f, 0f),
        RubyWeatherStep("Hop", "EarPerk", true, RubyCompanionEvent.SURPRISED_MOMENT, 460L, -0.18f, -12f),
        RubyWeatherStep("Wave", "EarTwitch", false, RubyCompanionEvent.CURIOUS_LOOK, 360L, -0.14f, 0f),
        RubyWeatherStep("Run", "EarFlutter", true, RubyCompanionEvent.PLAYFUL_INTERACTION, 560L, 0.22f, 0f),
        RubyWeatherStep("Hop", "EarFlutter", true, RubyCompanionEvent.HAPPY_REACTION, 500L, 0.16f, -14f, emitCatchSparkle = true, sparkleNormalizedY = 0.19f),
        RubyWeatherStep("Dance", "EarFlutter", true, RubyCompanionEvent.POSITIVE_COMPANION_REACTION, 640L, 0.08f, -5f, emitCatchSparkle = true, sparkleNormalizedY = 0.21f),
        RubyWeatherStep("Wave", "EarPerk", true, RubyCompanionEvent.HAPPY_REACTION, 520L, 0f, 0f),
        RubyWeatherStep("Idle", "EarPerk", true, RubyCompanionEvent.IDLE, 300L, 0f, 0f)
    )

    private fun autumnPlan(): List<RubyWeatherStep> = listOf(
        RubyWeatherStep("LookAround", "EarTwitch", true, RubyCompanionEvent.CURIOUS_LOOK, 480L, 0f, 0f),
        RubyWeatherStep("Run", "EarFlutter", true, RubyCompanionEvent.PLAYFUL_INTERACTION, 520L, 0.20f, 0f),
        RubyWeatherStep("Wave", "EarPerk", true, RubyCompanionEvent.SURPRISED_MOMENT, 420L, 0.16f, -8f),
        RubyWeatherStep("Run", "EarFlutter", true, RubyCompanionEvent.PLAYFUL_INTERACTION, 520L, -0.20f, 0f),
        RubyWeatherStep("Hop", "EarFlutter", true, RubyCompanionEvent.HAPPY_REACTION, 480L, -0.12f, -12f, emitCatchSparkle = true, sparkleNormalizedY = 0.21f),
        RubyWeatherStep("Dance", "EarPerk", true, RubyCompanionEvent.POSITIVE_COMPANION_REACTION, 540L, 0f, 0f),
        RubyWeatherStep("Idle", "EarPerk", true, RubyCompanionEvent.IDLE, 300L, 0f, 0f)
    )

    private fun springPlan(): List<RubyWeatherStep> = listOf(
        RubyWeatherStep("LookAround", "EarPerk", true, RubyCompanionEvent.CURIOUS_LOOK, 480L, 0f, 0f),
        RubyWeatherStep("Walk", "EarTwitch", true, RubyCompanionEvent.PLAYFUL_INTERACTION, 520L, -0.16f, 0f),
        RubyWeatherStep("Hop", "EarFlutter", true, RubyCompanionEvent.HAPPY_REACTION, 480L, 0.12f, -10f, emitCatchSparkle = true, sparkleNormalizedY = 0.20f),
        RubyWeatherStep("Dance", "EarFlutter", true, RubyCompanionEvent.POSITIVE_COMPANION_REACTION, 580L, 0.04f, -3f),
        RubyWeatherStep("Idle", "EarPerk", true, RubyCompanionEvent.IDLE, 300L, 0f, 0f)
    )

    private fun rainPlan(variant: RainVariant): List<RubyWeatherStep> = when (variant) {
        RainVariant.SUNSHOWER_MIST -> listOf(
            RubyWeatherStep("LookAround", "EarPerk", true, RubyCompanionEvent.CURIOUS_LOOK, 460L, 0f, 0f),
            RubyWeatherStep("Walk", "EarTwitch", true, RubyCompanionEvent.PLAYFUL_INTERACTION, 480L, 0.14f, 0f),
            RubyWeatherStep("Wave", "EarFlutter", true, RubyCompanionEvent.CURIOUS_LOOK, 440L, 0.10f, -4f),
            RubyWeatherStep("Hop", "EarFlutter", true, RubyCompanionEvent.HAPPY_REACTION, 460L, 0.06f, -12f, emitPuddleSplash = true, puddleSplashX = 0.56f),
            RubyWeatherStep("Dance", "EarPerk", true, RubyCompanionEvent.POSITIVE_COMPANION_REACTION, 500L, 0f, 0f),
            RubyWeatherStep("Idle", "EarPerk", true, RubyCompanionEvent.IDLE, 300L, 0f, 0f)
        )
        RainVariant.TWILIGHT_CLOUDBURST -> listOf(
            RubyWeatherStep("LookAround", "EarTwitch", false, RubyCompanionEvent.SURPRISED_MOMENT, 420L, 0f, 0f),
            RubyWeatherStep("Run", "EarDroop", true, RubyCompanionEvent.PLAYFUL_INTERACTION, 460L, -0.20f, 0f),
            RubyWeatherStep("Hop", "EarPerk", true, RubyCompanionEvent.SURPRISED_MOMENT, 440L, -0.14f, -12f, emitPuddleSplash = true, puddleSplashX = 0.38f),
            RubyWeatherStep("Run", "EarFlutter", true, RubyCompanionEvent.PLAYFUL_INTERACTION, 480L, 0.18f, 0f),
            RubyWeatherStep("Hop", "EarFlutter", true, RubyCompanionEvent.HAPPY_REACTION, 460L, 0.12f, -14f, emitPuddleSplash = true, puddleSplashX = 0.62f),
            RubyWeatherStep("Idle", "EarPerk", true, RubyCompanionEvent.IDLE, 300L, 0f, 0f)
        )
        RainVariant.CAR_WINDSHIELD -> listOf(
            RubyWeatherStep("LookAround", "EarTwitch", false, RubyCompanionEvent.SURPRISED_MOMENT, 440L, 0f, 0f),
            RubyWeatherStep("Hop", "EarDroop", true, RubyCompanionEvent.PLAYFUL_INTERACTION, 440L, -0.16f, -10f),
            RubyWeatherStep("Wave", "EarPerk", true, RubyCompanionEvent.CURIOUS_LOOK, 460L, -0.06f, 0f),
            RubyWeatherStep("Hop", "EarFlutter", true, RubyCompanionEvent.HAPPY_REACTION, 480L, 0.10f, -12f, emitPuddleSplash = true, puddleSplashX = 0.58f),
            RubyWeatherStep("Dance", "EarFlutter", true, RubyCompanionEvent.POSITIVE_COMPANION_REACTION, 480L, 0.04f, -3f),
            RubyWeatherStep("Idle", "EarPerk", true, RubyCompanionEvent.IDLE, 300L, 0f, 0f)
        )
    }

    private fun summerPlan(): List<RubyWeatherStep> = listOf(
        RubyWeatherStep("Stretch", "EarPerk", true, RubyCompanionEvent.POSITIVE_COMPANION_REACTION, 520L, 0f, 0f),
        RubyWeatherStep("Hop", "EarFlutter", true, RubyCompanionEvent.HAPPY_REACTION, 480L, 0f, -12f, emitCatchSparkle = true, sparkleNormalizedY = 0.20f),
        RubyWeatherStep("Dance", "EarFlutter", true, RubyCompanionEvent.PLAYFUL_INTERACTION, 540L, 0.08f, -4f),
        RubyWeatherStep("Idle", "EarPerk", true, RubyCompanionEvent.IDLE, 300L, 0f, 0f)
    )
}

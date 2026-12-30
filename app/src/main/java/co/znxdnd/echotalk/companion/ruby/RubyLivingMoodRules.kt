package co.znxdnd.echotalk.companion.ruby

import kotlin.math.abs

/**
 * Pure, testable rules for Ruby's living ambient reactions, crown head-pat zone,
 * and dynamic grounded contact shadow. Reuses [RubyLogic.effectiveMood] as the
 * single source of truth for sleepy/calm/curious/happy hours.
 */
object RubyLivingMoodRules {
    private val EXPLICIT_ACTIONS = setOf("Wave", "Hop", "Dance", "Stretch", "Read", "Talk")

    /** Returns true when local coordinates land on Ruby's crown & top curls (head-pat zone). */
    fun isCrownPatZone(normX: Float, normY: Float): Boolean =
        normX in 0.16f..0.72f && normY in 0.02f..0.24f

    /**
     * Resolves Ruby's active body action from explicit triggers, live talking state,
     * active music playback, and RubyLogic's local time-of-day mood schedule.
     */
    fun resolveAmbientBodyAction(
        requestedAction: String,
        isMusicPlaying: Boolean,
        isTalking: Boolean,
        hourOfDay: Int,
        energy: Int = RubyLogic.MAX_ENERGY
    ): String {
        if (isTalking) return "Talk"
        if (requestedAction in EXPLICIT_ACTIONS && requestedAction != "Idle") {
            return requestedAction
        }
        if (isMusicPlaying) return "Dance"
        return if (RubyLogic.effectiveMood(hourOfDay, energy) == RubyMood.SLEEPY) "Sleep" else "Idle"
    }

    /** Maps live ambient signals into a subtle companion mood event. */
    fun resolveAmbientEvent(
        isMusicPlaying: Boolean,
        isTalking: Boolean,
        hourOfDay: Int,
        energy: Int = RubyLogic.MAX_ENERGY
    ): RubyCompanionEvent = when {
        isTalking -> RubyCompanionEvent.TALKING_PULSE
        isMusicPlaying -> RubyCompanionEvent.HAPPY_REACTION
        RubyLogic.effectiveMood(hourOfDay, energy) == RubyMood.SLEEPY -> RubyCompanionEvent.SLEEPY_REST
        else -> RubyCompanionEvent.IDLE
    }

    /**
     * Computes horizontal scale [0.62..1.0] for the soft shadow beneath Ruby's boots.
     * Negative [hopOffsetPx] or positive [rootOffsetY] lifts Ruby off the floor and shrinks the shadow.
     */
    fun computeContactShadowScale(hopOffsetPx: Float, rootOffsetY: Float): Float {
        val lift = (if (hopOffsetPx < 0f) abs(hopOffsetPx) / 28f else 0f) +
            (rootOffsetY.coerceAtLeast(0f) * 1.4f)
        return (1f - lift * 0.34f).coerceIn(0.62f, 1.0f)
    }

    /** Computes alpha [0.08..0.22] for the soft grounded contact shadow beneath Ruby's boots. */
    fun computeContactShadowAlpha(hopOffsetPx: Float, rootOffsetY: Float): Float {
        val lift = (if (hopOffsetPx < 0f) abs(hopOffsetPx) / 28f else 0f) +
            (rootOffsetY.coerceAtLeast(0f) * 1.4f)
        return (0.22f - lift * 0.13f).coerceIn(0.08f, 0.22f)
    }
}

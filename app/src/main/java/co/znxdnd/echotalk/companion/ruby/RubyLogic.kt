package co.znxdnd.echotalk.companion.ruby

enum class RubyMood(val label: String, val defaultEarAction: String) {
    HAPPY("Happy", "EarPerk"),
    CURIOUS("Curious", "EarTwitch"),
    SLEEPY("Sleepy", "EarDroop"),
    EXCITED("Excited", "EarFlutter"),
    SHY("Shy", "EarDroop"),
    CALM("Calm", "EarPerk")
}

enum class RubyTriggerEvent(val cooldownMs: Long) {
    APP_OPEN(30L * 60_000L),
    WEATHER_EMOJI(60_000L),
    SONG_PLAYED(2L * 60_000L),
    CHAT_REPLY(10_000L),
    IDLE_6_HOURS(2L * 60 * 60_000L),
    FRIEND_ACCEPTED(60 * 60_000L),
    SCENE_COMPLETE(0L)
}

data class RubyReaction(
    val trigger: RubyTriggerEvent,
    val mood: RubyMood,
    val bodyAction: String,
    val earAction: String,
    val smileOpen: Boolean,
    val line: String,
    val energyCost: Int = 5
)

/**
 * Pure local logic for Ruby's moods, energy, daily clock schedule, reaction table,
 * cooldowns, and unprompted action limit (max 3/day).
 * Never uses guilt or streak-loss phrasing.
 */
object RubyLogic {
    const val MAX_ENERGY = 100
    const val ENERGY_PER_ACTION = 5
    const val ENERGY_RECOVER_PER_30_MIN = 10
    const val SLEEPY_ENERGY_THRESHOLD = 20
    const val MAX_UNPROMPTED_ACTIONS_PER_DAY = 3
    const val MAX_NOTIFICATIONS_PER_DAY = 1

    fun scheduledMoodForHour(hourOfDay: Int): RubyMood = when (hourOfDay) {
        in 6..11 -> RubyMood.HAPPY
        in 12..17 -> RubyMood.CURIOUS
        in 18..22 -> RubyMood.CALM
        else -> RubyMood.SLEEPY
    }

    fun effectiveMood(hourOfDay: Int, energy: Int): RubyMood =
        if (energy < SLEEPY_ENERGY_THRESHOLD) RubyMood.SLEEPY else scheduledMoodForHour(hourOfDay)

    fun recoverEnergyWhileClosed(currentEnergy: Int, closedDurationMs: Long): Int {
        if (closedDurationMs <= 0L) return currentEnergy.coerceIn(0, MAX_ENERGY)
        val halfHours = (closedDurationMs / (30L * 60_000L)).toInt()
        return (currentEnergy + halfHours * ENERGY_RECOVER_PER_30_MIN).coerceIn(0, MAX_ENERGY)
    }

    fun consumeActionEnergy(currentEnergy: Int, amount: Int = ENERGY_PER_ACTION): Int =
        (currentEnergy - amount).coerceAtLeast(0)

    fun isCooldownElapsed(
        trigger: RubyTriggerEvent,
        lastFiredMs: Long?,
        nowMs: Long
    ): Boolean {
        if (trigger.cooldownMs == 0L || lastFiredMs == null) return true
        return (nowMs - lastFiredMs) >= trigger.cooldownMs
    }

    fun canRunUnpromptedAction(unpromptedToday: Int): Boolean =
        unpromptedToday < MAX_UNPROMPTED_ACTIONS_PER_DAY

    fun reactionFor(trigger: RubyTriggerEvent): RubyReaction = when (trigger) {
        RubyTriggerEvent.APP_OPEN -> RubyReaction(
            trigger = trigger,
            mood = RubyMood.HAPPY,
            bodyAction = "Wave",
            earAction = "EarPerk",
            smileOpen = true,
            line = "Hey! Nice to see you on Echo Hill today."
        )
        RubyTriggerEvent.WEATHER_EMOJI -> RubyReaction(
            trigger = trigger,
            mood = RubyMood.CURIOUS,
            bodyAction = "Read",
            earAction = "EarTwitch",
            smileOpen = false,
            line = "Noted that weather in my notebook."
        )
        RubyTriggerEvent.SONG_PLAYED -> RubyReaction(
            trigger = trigger,
            mood = RubyMood.EXCITED,
            bodyAction = "Dance",
            earAction = "EarFlutter",
            smileOpen = true,
            line = "Ooh, good tune! Doing a tiny porch step."
        )
        RubyTriggerEvent.CHAT_REPLY -> RubyReaction(
            trigger = trigger,
            mood = RubyMood.CALM,
            bodyAction = "Idle",
            earAction = "EarPerk",
            smileOpen = true,
            line = "Thanks for chatting with me."
        )
        RubyTriggerEvent.IDLE_6_HOURS -> RubyReaction(
            trigger = trigger,
            mood = RubyMood.SLEEPY,
            bodyAction = "Stretch",
            earAction = "EarDroop",
            smileOpen = false,
            line = "Just stretching my arms under the lantern. No rush."
        )
        RubyTriggerEvent.FRIEND_ACCEPTED -> RubyReaction(
            trigger = trigger,
            mood = RubyMood.EXCITED,
            bodyAction = "Hop",
            earAction = "EarFlutter",
            smileOpen = true,
            line = "Glad you connected with someone new!"
        )
        RubyTriggerEvent.SCENE_COMPLETE -> RubyReaction(
            trigger = trigger,
            mood = RubyMood.HAPPY,
            bodyAction = "Read",
            earAction = "EarPerk",
            smileOpen = true,
            line = "Saved that scene to your notebook."
        )
    }

    /** Returns safe non-guilt greeting for returning users after any gap. */
    fun welcomeBackLine(daysAway: Int): String = when {
        daysAway <= 0 -> "Good to see you again."
        else -> "Welcome back whenever you have a minute. Everything in the notebook is right where you left it."
    }
}

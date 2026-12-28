package co.znxdnd.echotalk.companion.story

/**
 * The two story forms of Aiden. No intermediate stage exists.
 */
enum class AidenStage {
    KID,
    ADULT
}

/**
 * Pure Kotlin story clock governing Aiden's single transition from KID to ADULT.
 * Has zero Android dependencies and accepts no chat, friend, gift, or user-action inputs.
 */
object AidenStory {
    const val GROWTH_AFTER_DAYS: Long = 60L
    const val MILLIS_PER_DAY: Long = 86_400_000L
    const val GROWTH_AFTER_MILLIS: Long = GROWTH_AFTER_DAYS * MILLIS_PER_DAY

    fun stageFor(
        startedAtMillis: Long,
        nowMillis: Long,
        grownAlready: Boolean,
        keepKid: Boolean
    ): AidenStage {
        if (grownAlready) return AidenStage.ADULT
        if (keepKid) return AidenStage.KID
        if (startedAtMillis <= 0L) return AidenStage.KID
        val elapsedMillis = (nowMillis - startedAtMillis).coerceAtLeast(0L)
        return if (elapsedMillis >= GROWTH_AFTER_MILLIS) AidenStage.ADULT else AidenStage.KID
    }

    fun shouldPlayGrowthScene(
        previous: AidenStage,
        current: AidenStage,
        grownAlready: Boolean
    ): Boolean {
        return !grownAlready && previous == AidenStage.KID && current == AidenStage.ADULT
    }
}

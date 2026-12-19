package co.znxdnd.echotalk.data.stories

object SavedStoryRules {
    fun canSave(currentCount: Int): Boolean = currentCount < StoryRules.MAX_SAVED

    /** "0:07", "1:30", or an empty string when the length is unknown. */
    fun durationLabel(durationMs: Int?): String {
        if (durationMs == null || durationMs <= 0) return ""
        val seconds = (durationMs + 500) / 1000
        return "%d:%02d".format(seconds / 60, seconds % 60)
    }
}

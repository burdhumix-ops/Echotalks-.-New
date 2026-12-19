package co.znxdnd.echotalk.data.stories

enum class StoryVisibility(val stored: String, val label: String) {
    FRIENDS("friends", "Friends"),
    PUBLIC("public", "Public"),
    ONLY_ME("only_me", "Only me")
}

enum class StoryQuality(val stored: String, val label: String) {
    ORIGINAL("original", "Original"),
    HD("hd", "HD"),
    SD("sd", "SD")
}

object StoryRules {
    const val MAX_VIDEO_MS = 90_000L
    const val MAX_ORIGINAL_VIDEO_BYTES = 400L * 1024 * 1024
    const val MAX_PHOTO_BYTES = 50L * 1024 * 1024
    const val MAX_SAVED = 30
    const val UNAVAILABLE_TEXT = "This story is no longer available."

    fun visibilityFrom(stored: String?): StoryVisibility =
        StoryVisibility.entries.firstOrNull { it.stored == stored } ?: StoryVisibility.FRIENDS

    fun qualityFrom(stored: String?): StoryQuality =
        StoryQuality.entries.firstOrNull { it.stored == stored } ?: StoryQuality.ORIGINAL

    /** Friends and public stories open through a link. Only-me stories never get one. */
    fun needsLink(v: StoryVisibility): Boolean = v != StoryVisibility.ONLY_ME

    fun isVideoLengthOk(ms: Long): Boolean = ms in 1..MAX_VIDEO_MS

    /** Shorter side of the picture in pixels. Null means keep the original size. */
    fun videoMaxShortSide(q: StoryQuality): Int? = when (q) {
        StoryQuality.ORIGINAL -> null
        StoryQuality.HD -> 1080
        StoryQuality.SD -> 720
    }

    /** Bits per second. Null means keep the original bitrate. */
    fun videoMaxBitrate(q: StoryQuality): Int? = when (q) {
        StoryQuality.ORIGINAL -> null
        StoryQuality.HD -> 8_000_000
        StoryQuality.SD -> 3_000_000
    }

    /** Longest side of a photo in pixels. Null means keep the original size. */
    fun photoMaxLongSide(q: StoryQuality): Int? = when (q) {
        StoryQuality.ORIGINAL -> null
        StoryQuality.HD -> 2560
        StoryQuality.SD -> 1280
    }

    /** JPEG quality for photos that are re-encoded. Null for original photos. */
    fun photoJpegQuality(q: StoryQuality): Int? = when (q) {
        StoryQuality.ORIGINAL -> null
        StoryQuality.HD -> 92
        StoryQuality.SD -> 82
    }
}

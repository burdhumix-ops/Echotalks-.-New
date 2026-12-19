package co.znxdnd.echotalk.data.experience

/**
 * Pure rules, keys, defaults, copy, and validation for Experience Features ("Little things").
 * Note: Named [ExperienceFeatureRules] because [ExperienceRules] already exists in ExperienceStore.kt.
 * Contains zero Android imports so pure JVM tests can run directly.
 */
enum class ExperienceToggleGroup(val title: String) {
    CONNECTIONS("Connections"),
    CONVERSATIONS("Conversations"),
    APPRECIATION("Appreciation"),
    DISCOVER("Discover"),
    LOOK("Look")
}

data class ExperienceToggleMeta(
    val key: String,
    val defaultValue: Boolean,
    val group: ExperienceToggleGroup,
    val label: String,
    val explanation: String
)

enum class SeasonKind(val label: String) {
    SPRING("Spring"),
    SUMMER("Summer"),
    AUTUMN("Autumn"),
    WINTER("Winter")
}

object ExperienceToggleKeys {
    const val FRIENDSHIP_WEATHER = "friendship_weather"
    const val MOOD_BOARDS = "mood_boards"
    const val TIME_CAPSULES = "time_capsules"
    const val QUIET_ROOM_INVITES = "quiet_room_invites"
    const val ROOM_PLAYLISTS = "room_playlists"
    const val SEASONAL_LOOK = "seasonal_look"
    const val DISCOVER_REASONS = "discover_reasons"
    const val THANKS_RECEIVED = "thanks_received"
    const val QUICK_REPLY_NOTIFICATIONS = "quick_reply_notifications"
    const val CONVERSATION_STARTERS = "conversation_starters"
}

object ExperienceFeatureRules {
    const val MOOD_BOARD_MAX_TEXT = 280
    const val MOOD_BOARD_PHOTO_MAX_SIDE_PX = 1600
    const val MOOD_BOARD_BUCKET = "mood-board-media"
    const val TIME_CAPSULE_MAX_SUBJECT = 120
    const val TIME_CAPSULE_MAX_BODY = 4000
    const val TIME_CAPSULE_MAX_WAITING = 20
    const val TIME_CAPSULE_MIN_DAYS_AHEAD = 1L
    const val TIME_CAPSULE_MAX_YEARS_AHEAD = 10L
    const val QUIET_ROOM_MIN_MINUTES = 10
    const val QUIET_ROOM_MAX_MINUTES = 120
    val QUIET_ROOM_PRESET_MINUTES = listOf(10, 25, 45, 60)
    const val PLAYLIST_MAX_TRACKS = 100
    const val UNDO_WINDOW_SECONDS = 5
    const val UNDO_WINDOW_MS = 5000L

    private const val MS_PER_DAY = 86_400_000L
    private const val MAX_DAYS_10_YEARS = 3652L

    val allToggles: List<ExperienceToggleMeta> = listOf(
        // Connections
        ExperienceToggleMeta(
            key = ExperienceToggleKeys.FRIENDSHIP_WEATHER,
            defaultValue = true,
            group = ExperienceToggleGroup.CONNECTIONS,
            label = "Friendship weather",
            explanation = "See a gentle word for how recently you and a friend talked."
        ),
        ExperienceToggleMeta(
            key = ExperienceToggleKeys.MOOD_BOARDS,
            defaultValue = true,
            group = ExperienceToggleGroup.CONNECTIONS,
            label = "Mood boards",
            explanation = "Share a private board of photos, songs, and notes with a friend."
        ),
        ExperienceToggleMeta(
            key = ExperienceToggleKeys.TIME_CAPSULES,
            defaultValue = true,
            group = ExperienceToggleGroup.CONNECTIONS,
            label = "Time capsules",
            explanation = "Write a letter now to be delivered to a friend on a future date."
        ),
        ExperienceToggleMeta(
            key = ExperienceToggleKeys.QUIET_ROOM_INVITES,
            defaultValue = true,
            group = ExperienceToggleGroup.CONNECTIONS,
            label = "Quiet room invites",
            explanation = "Let friends invite you to sit together with a calm timer."
        ),
        ExperienceToggleMeta(
            key = ExperienceToggleKeys.ROOM_PLAYLISTS,
            defaultValue = true,
            group = ExperienceToggleGroup.CONNECTIONS,
            label = "Shared playlist",
            explanation = "Collect licensed tracks together with a friend for quiet sessions."
        ),
        // Conversations
        ExperienceToggleMeta(
            key = ExperienceToggleKeys.CONVERSATION_STARTERS,
            defaultValue = true,
            group = ExperienceToggleGroup.CONVERSATIONS,
            label = "Conversation starters",
            explanation = "Offer gentle prompts from shared interests in quiet chats."
        ),
        ExperienceToggleMeta(
            key = ExperienceToggleKeys.QUICK_REPLY_NOTIFICATIONS,
            defaultValue = true,
            group = ExperienceToggleGroup.CONVERSATIONS,
            label = "Quick reply from notifications",
            explanation = "Reply to direct messages right from the notification shade."
        ),
        // Appreciation
        ExperienceToggleMeta(
            key = ExperienceToggleKeys.THANKS_RECEIVED,
            defaultValue = true,
            group = ExperienceToggleGroup.APPRECIATION,
            label = "Thank-you notes received",
            explanation = "Allow friends to send a quiet thank-you on your replies, letters, and moments."
        ),
        // Discover
        ExperienceToggleMeta(
            key = ExperienceToggleKeys.DISCOVER_REASONS,
            defaultValue = true,
            group = ExperienceToggleGroup.DISCOVER,
            label = "Show reasons",
            explanation = "Show short reasons on Discover cards explaining what you share."
        ),
        // Look
        ExperienceToggleMeta(
            key = ExperienceToggleKeys.SEASONAL_LOOK,
            defaultValue = false,
            group = ExperienceToggleGroup.LOOK,
            label = "Seasonal look",
            explanation = "Softly shift your theme's accent colour with the current season."
        )
    )

    val allowedKeys: List<String> = allToggles.map { it.key }

    val defaults: Map<String, Boolean> = allToggles.associate { it.key to it.defaultValue }

    fun isEnabled(saved: Map<String, Boolean>, key: String): Boolean {
        return saved[key] ?: defaults[key] ?: false
    }

    fun sanitize(raw: Map<String, Boolean>): Map<String, Boolean> {
        return allowedKeys.associateWith { key -> raw[key] ?: defaults[key] ?: false }
    }

    fun changedKeys(previous: Map<String, Boolean>, next: Map<String, Boolean>): Map<String, Boolean> {
        val result = linkedMapOf<String, Boolean>()
        for (key in allowedKeys) {
            val prevVal = isEnabled(previous, key)
            val nextVal = next[key] ?: continue
            if (prevVal != nextVal) result[key] = nextVal
        }
        return result
    }

    fun labelFor(key: String): String =
        allToggles.firstOrNull { it.key == key }?.label ?: key

    fun explanationFor(key: String): String =
        allToggles.firstOrNull { it.key == key }?.explanation ?: ""

    fun togglesByGroup(group: ExperienceToggleGroup): List<ExperienceToggleMeta> =
        allToggles.filter { it.group == group }

    // --- Friendship weather labels (no digits anywhere!) ---

    fun friendshipWeatherLabel(state: String?): String? = when (state?.trim()?.lowercase()) {
        "warm" -> "Warm lately"
        "steady" -> "Steady"
        "quiet" -> "Quiet for a while"
        else -> null
    }

    fun friendshipLastTalkedLabel(daysSinceContact: Int?): String? {
        if (daysSinceContact == null || daysSinceContact < 0) return null
        return when {
            daysSinceContact == 0 -> "You last talked today"
            daysSinceContact == 1 -> "Yesterday"
            daysSinceContact in 2..6 -> "A few days ago"
            else -> "A while ago"
        }
    }

    // --- Time capsule rules ---

    fun validateTimeCapsule(
        subject: String,
        body: String,
        openAtEpochMs: Long,
        nowEpochMs: Long,
        waitingCount: Int
    ): String? {
        if (waitingCount >= TIME_CAPSULE_MAX_WAITING) {
            return "You can have up to twenty waiting time capsules."
        }
        if (subject.trim().length > TIME_CAPSULE_MAX_SUBJECT) {
            return "Subject must be at most $TIME_CAPSULE_MAX_SUBJECT characters."
        }
        val cleanBody = body.trim()
        if (cleanBody.isEmpty()) {
            return "Write a message before sealing the capsule."
        }
        if (cleanBody.length > TIME_CAPSULE_MAX_BODY) {
            return "Message must be at most $TIME_CAPSULE_MAX_BODY characters."
        }
        val minMs = nowEpochMs + TIME_CAPSULE_MIN_DAYS_AHEAD * MS_PER_DAY
        val maxMs = nowEpochMs + MAX_DAYS_10_YEARS * MS_PER_DAY
        if (openAtEpochMs < minMs) {
            return "Choose a date at least one day from now."
        }
        if (openAtEpochMs > maxMs) {
            return "Choose a date within ten years."
        }
        return null
    }

    // --- Quiet room rules ---

    fun isQuietRoomDurationAllowed(minutes: Int): Boolean =
        minutes in QUIET_ROOM_MIN_MINUTES..QUIET_ROOM_MAX_MINUTES

    // --- Playlist rules ---

    fun validatePlaylistTrack(trackRef: String, currentCount: Int): String? {
        if (trackRef.isBlank()) {
            return "Choose a valid track from the catalogue."
        }
        if (currentCount >= PLAYLIST_MAX_TRACKS) {
            return "A shared playlist can hold up to $PLAYLIST_MAX_TRACKS tracks."
        }
        return null
    }

    // --- Thank-you rules ---

    fun canSendThank(isAuthor: Boolean, alreadyThanked: Boolean): Boolean =
        !isAuthor && !alreadyThanked

    // --- Season lookup ---

    fun currentSeason(monthOneBased: Int): SeasonKind = when (monthOneBased) {
        3, 4, 5 -> SeasonKind.SPRING
        6, 7, 8 -> SeasonKind.SUMMER
        9, 10, 11 -> SeasonKind.AUTUMN
        else -> SeasonKind.WINTER
    }
}

package co.znxdnd.echotalk.data.moments

import java.time.Instant

object MomentRules {
    const val MAX_BODY_LENGTH = 280
    const val MAX_REPLY_LENGTH = 500
    const val MAX_PHOTO_BYTES = 3_000_000L
    const val MAX_IMAGE_LONGEST_SIDE = 1600
    const val EXPIRY_HOURS = 24L

    val ALLOWED_REACTIONS: Set<String> = setOf("like", "laugh", "wow", "heart")
    val ALLOWED_MIME_TYPES: Set<String> = setOf("image/jpeg", "image/png", "image/webp")
    val VISIBILITY_OPTIONS: List<Pair<String, String>> = listOf(
        "everyone" to "Everyone",
        "friends" to "Friends"
    )

    fun isValidBody(body: String, hasPhoto: Boolean): Boolean {
        val trimmed = body.trim()
        if (trimmed.length > MAX_BODY_LENGTH) return false
        return hasPhoto || trimmed.isNotEmpty()
    }

    fun isValidReply(reply: String): Boolean {
        val trimmed = reply.trim()
        return trimmed.isNotEmpty() && trimmed.length <= MAX_REPLY_LENGTH
    }

    fun isValidPhotoSize(bytes: Long): Boolean = bytes in 1L..MAX_PHOTO_BYTES

    fun isValidReaction(kind: String): Boolean = kind in ALLOWED_REACTIONS

    fun reactionEmoji(kind: String): String = when (kind) {
        "like" -> "\uD83D\uDC4D"
        "laugh" -> "\uD83D\uDE04"
        "wow" -> "\uD83D\uDE2E"
        "heart" -> "\u2764\uFE0F"
        else -> "\uD83D\uDC4D"
    }

    fun reactionLabel(kind: String): String = when (kind) {
        "like" -> "Like"
        "laugh" -> "Laugh"
        "wow" -> "Wow"
        "heart" -> "Heart"
        else -> "Like"
    }

    fun formatTimeLeft(expiresAtIso: String?, nowMillis: Long = System.currentTimeMillis()): String {
        if (expiresAtIso.isNullOrBlank()) return "Ends in 24 h"
        val exp = runCatching { Instant.parse(expiresAtIso).toEpochMilli() }.getOrNull()
            ?: return "Ends in 24 h"
        val remainingMs = (exp - nowMillis).coerceAtLeast(0L)
        if (remainingMs <= 60_000L) return "Ending soon"
        val totalMinutes = remainingMs / 60_000L
        val hours = totalMinutes / 60L
        return if (hours >= 1L) {
            "Ends in $hours h"
        } else {
            "Ends in $totalMinutes min"
        }
    }
}

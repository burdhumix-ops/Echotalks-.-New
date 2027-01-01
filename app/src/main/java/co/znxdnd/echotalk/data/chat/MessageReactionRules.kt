package co.znxdnd.echotalk.data.chat

import co.znxdnd.echotalk.data.model.ChatMessage

/**
 * Pure, deterministic Telegram-style reaction rules shared by DM and room repositories and UI.
 *
 * Key PDF spec rules:
 * - Every user can add up to 3 different emoji per message (NOT gated to a paid plan).
 * - Adding a 4th emoji replaces that user's oldest emoji on that message.
 * - Tapping an emoji the user already reacted with removes it.
 * - Groups can turn reactions off or restrict to an admin-chosen allowlist.
 * - Reaction bar lists the user's most-used emoji first, padded with defaults.
 */
object MessageReactionRules {

    const val MAX_REACTIONS_PER_USER_PER_MESSAGE = 3

    data class ToggleOutcome(
        val updatedMessage: ChatMessage,
        val added: Boolean,
        val evictedEmoji: String? = null,
        val rejectedReason: String? = null
    )

    fun isAllowedInRoom(
        emoji: String,
        reactionsEnabled: Boolean,
        allowedEmojis: List<String>?
    ): Boolean {
        if (!reactionsEnabled) return false
        if (allowedEmojis.isNullOrEmpty()) return true
        return allowedEmojis.contains(emoji)
    }

    /**
     * Toggles [emoji] for [userId] on [message] with max-3-oldest-replacement semantics.
     */
    fun toggleReaction(
        message: ChatMessage,
        userId: String,
        emoji: String,
        nowMillis: Long = System.currentTimeMillis(),
        maxPerUser: Int = MAX_REACTIONS_PER_USER_PER_MESSAGE,
        reactionsEnabled: Boolean = true,
        allowedEmojis: List<String>? = null
    ): ToggleOutcome {
        val cleanEmoji = emoji.trim()
        if (cleanEmoji.isEmpty() || userId.isBlank()) {
            return ToggleOutcome(message, added = false, rejectedReason = "Invalid reaction")
        }
        val currentUsersForEmoji = message.userReactions[cleanEmoji].orEmpty()
        val alreadyReacted = currentUsersForEmoji.contains(userId)

        // Always allow removing your own existing reaction even if admin later restricted emojis
        if (!alreadyReacted && !isAllowedInRoom(cleanEmoji, reactionsEnabled, allowedEmojis)) {
            val reason = if (!reactionsEnabled) {
                "Reactions are turned off in this group"
            } else {
                "This emoji isn't allowed in this group"
            }
            return ToggleOutcome(message, added = false, rejectedReason = reason)
        }

        val nextUserReactions = message.userReactions.mapValues { it.value.toMutableList() }.toMutableMap()
        val nextTimestamps = message.reactionTimestamps.mapValues { it.value.toMutableMap() }.toMutableMap()
        var evictedEmoji: String? = null

        if (alreadyReacted) {
            val list = nextUserReactions[cleanEmoji]
            if (list != null) {
                list.remove(userId)
                if (list.isEmpty()) nextUserReactions.remove(cleanEmoji)
            }
            val tsMap = nextTimestamps[cleanEmoji]
            if (tsMap != null) {
                tsMap.remove(userId)
                if (tsMap.isEmpty()) nextTimestamps.remove(cleanEmoji)
            }
        } else {
            // Collect all emojis this user currently has on this message, ordered oldest -> newest
            val myExisting = nextUserReactions.entries
                .filter { it.value.contains(userId) }
                .map { entry ->
                    val ts = nextTimestamps[entry.key]?.get(userId) ?: 0L
                    entry.key to ts
                }
                .sortedWith(compareBy<Pair<String, Long>> { it.second }.thenBy { it.first })

            val safeLimit = maxPerUser.coerceAtLeast(1)
            if (myExisting.size >= safeLimit) {
                val oldestCountToDrop = (myExisting.size - safeLimit) + 1
                myExisting.take(oldestCountToDrop).forEach { (oldEmoji, _) ->
                    evictedEmoji = oldEmoji
                    val oldList = nextUserReactions[oldEmoji]
                    if (oldList != null) {
                        oldList.remove(userId)
                        if (oldList.isEmpty()) nextUserReactions.remove(oldEmoji)
                    }
                    val oldTs = nextTimestamps[oldEmoji]
                    if (oldTs != null) {
                        oldTs.remove(userId)
                        if (oldTs.isEmpty()) nextTimestamps.remove(oldEmoji)
                    }
                }
            }

            val targetList = nextUserReactions.getOrPut(cleanEmoji) { mutableListOf() }
            if (!targetList.contains(userId)) targetList.add(userId)
            val targetTs = nextTimestamps.getOrPut(cleanEmoji) { mutableMapOf() }
            targetTs[userId] = nowMillis
        }

        val cleanedUserReactions = nextUserReactions
            .filterValues { it.isNotEmpty() }
            .mapValues { it.value.distinct() }
        val cleanedReactions = cleanedUserReactions.mapValues { it.value.size }
        val cleanedTimestamps = nextTimestamps
            .filterKeys { cleanedUserReactions.containsKey(it) }
            .mapValues { it.value.toMap() }

        return ToggleOutcome(
            updatedMessage = message.copy(
                reactions = cleanedReactions,
                userReactions = cleanedUserReactions,
                reactionTimestamps = cleanedTimestamps
            ),
            added = !alreadyReacted,
            evictedEmoji = evictedEmoji
        )
    }

    /**
     * Orders the reaction quick-bar emojis with the user's most-used first,
     * filtered to [allowedEmojis] when set by a group admin.
     */
    fun orderedQuickBarEmojis(
        usageCounts: Map<String, Int>,
        maxCount: Int = 6,
        allowedEmojis: List<String>? = null,
        quickReactionEmoji: String = "❤️"
    ): List<String> {
        val pool = if (!allowedEmojis.isNullOrEmpty()) {
            allowedEmojis.distinct()
        } else {
            (listOf(quickReactionEmoji) + EmojiCatalog.defaultQuickReactions).distinct()
        }
        val ranked = pool.sortedWith(
            compareByDescending<String> { usageCounts[it] ?: 0 }
                .thenBy {
                    val idx = EmojiCatalog.defaultQuickReactions.indexOf(it)
                    if (idx >= 0) idx else Int.MAX_VALUE
                }
        )
        return ranked.take(maxCount.coerceAtLeast(1))
    }

    /**
     * Returns all reactors across a specific emoji pill, preserving chronological order.
     */
    fun reactorsForEmoji(message: ChatMessage, emoji: String): List<String> =
        message.userReactions[emoji].orEmpty()

    /**
     * Determines whether a reactor id matches the current user (either by userId or display name).
     */
    fun isMine(reactors: List<String>, currentUserId: String, currentUserName: String): Boolean =
        reactors.any { r ->
            (currentUserId.isNotBlank() && r == currentUserId) ||
                (currentUserName.isNotBlank() && r == currentUserName)
        }
}

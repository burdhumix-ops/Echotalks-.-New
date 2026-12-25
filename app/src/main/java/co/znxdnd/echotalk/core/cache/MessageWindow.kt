package co.znxdnd.echotalk.core.cache

import co.znxdnd.echotalk.data.model.ChatMessage

data class MessageWindowSlice(
    val visibleMessages: List<ChatMessage>,
    val oldestTimestampMillis: Long?,
    val hasOlderMessages: Boolean,
    val totalKnownCount: Int
)

/**
 * Pure sliding-window policy keeping in-memory thread buffers bounded at <= 300 messages
 * while preserving cursors for on-demand older page loading from Room or cloud storage.
 */
object MessageWindow {
    const val MAX_WINDOW_SIZE = 300

    fun capLatest(
        messages: List<ChatMessage>,
        maxCount: Int = MAX_WINDOW_SIZE
    ): MessageWindowSlice {
        val cap = maxCount.coerceAtLeast(1)
        if (messages.size <= cap) {
            return MessageWindowSlice(
                visibleMessages = messages,
                oldestTimestampMillis = messages.firstOrNull()?.timestampMillis?.takeIf { it > 0L },
                hasOlderMessages = false,
                totalKnownCount = messages.size
            )
        }
        val dropCount = messages.size - cap
        val sliced = messages.drop(dropCount)
        return MessageWindowSlice(
            visibleMessages = sliced,
            oldestTimestampMillis = sliced.firstOrNull()?.timestampMillis?.takeIf { it > 0L },
            hasOlderMessages = true,
            totalKnownCount = messages.size
        )
    }

    fun appendMessage(
        current: List<ChatMessage>,
        incoming: ChatMessage,
        maxCount: Int = MAX_WINDOW_SIZE
    ): MessageWindowSlice {
        val existingIdx = current.indexOfFirst { it.id == incoming.id }
        val updated = if (existingIdx >= 0) {
            current.toMutableList().apply { set(existingIdx, incoming) }
        } else {
            current + incoming
        }
        return capLatest(updated, maxCount)
    }

    fun prependOlderPage(
        current: List<ChatMessage>,
        olderPage: List<ChatMessage>,
        maxCount: Int = MAX_WINDOW_SIZE
    ): List<ChatMessage> {
        val cap = maxCount.coerceAtLeast(1)
        val seenIds = HashSet<String>(current.size + olderPage.size)
        val merged = ArrayList<ChatMessage>(current.size + olderPage.size)
        for (msg in olderPage) {
            if (seenIds.add(msg.id)) merged.add(msg)
        }
        for (msg in current) {
            if (seenIds.add(msg.id)) merged.add(msg)
        }
        // Keep the oldest loaded entries up to cap so scrolling backward reveals requested history
        // while trimming overflow from the bottom edge to keep memory <= cap.
        return if (merged.size > cap) merged.take(cap) else merged
    }
}

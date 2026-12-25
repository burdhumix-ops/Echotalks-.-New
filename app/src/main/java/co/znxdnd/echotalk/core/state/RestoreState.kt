package co.znxdnd.echotalk.core.state

import android.os.Bundle
import androidx.lifecycle.SavedStateHandle

/**
 * Light UI state restored across process death / configuration change via SavedStateHandle.
 * Deliberately excludes heavy message lists so TransactionTooLargeException cannot happen.
 */
data class ChatRestoreSnapshot(
    val openChatId: String? = null,
    val scrollIndex: Int = 0,
    val scrollOffset: Int = 0,
    val draftText: String = ""
)

object RestoreStateStore {
    private const val KEY_OPEN_CHAT_ID = "restore_open_chat_id"
    private const val KEY_SCROLL_INDEX = "restore_scroll_index"
    private const val KEY_SCROLL_OFFSET = "restore_scroll_offset"
    private const val KEY_DRAFT_TEXT = "restore_draft_text"
    const val MAX_RESTORE_DRAFT_CHARS = 2_000

    fun save(handle: SavedStateHandle, snapshot: ChatRestoreSnapshot) {
        handle[KEY_OPEN_CHAT_ID] = snapshot.openChatId
        handle[KEY_SCROLL_INDEX] = snapshot.scrollIndex.coerceAtLeast(0)
        handle[KEY_SCROLL_OFFSET] = snapshot.scrollOffset.coerceAtLeast(0)
        handle[KEY_DRAFT_TEXT] = snapshot.draftText.take(MAX_RESTORE_DRAFT_CHARS)
    }

    fun restore(handle: SavedStateHandle): ChatRestoreSnapshot {
        return ChatRestoreSnapshot(
            openChatId = handle.get<String>(KEY_OPEN_CHAT_ID),
            scrollIndex = (handle.get<Int>(KEY_SCROLL_INDEX) ?: 0).coerceAtLeast(0),
            scrollOffset = (handle.get<Int>(KEY_SCROLL_OFFSET) ?: 0).coerceAtLeast(0),
            draftText = (handle.get<String>(KEY_DRAFT_TEXT) ?: "").take(MAX_RESTORE_DRAFT_CHARS)
        )
    }

    fun saveToBundle(bundle: Bundle, snapshot: ChatRestoreSnapshot) {
        bundle.putString(KEY_OPEN_CHAT_ID, snapshot.openChatId)
        bundle.putInt(KEY_SCROLL_INDEX, snapshot.scrollIndex.coerceAtLeast(0))
        bundle.putInt(KEY_SCROLL_OFFSET, snapshot.scrollOffset.coerceAtLeast(0))
        bundle.putString(KEY_DRAFT_TEXT, snapshot.draftText.take(MAX_RESTORE_DRAFT_CHARS))
    }

    fun restoreFromBundle(bundle: Bundle?): ChatRestoreSnapshot {
        if (bundle == null) return ChatRestoreSnapshot()
        return ChatRestoreSnapshot(
            openChatId = bundle.getString(KEY_OPEN_CHAT_ID),
            scrollIndex = bundle.getInt(KEY_SCROLL_INDEX, 0).coerceAtLeast(0),
            scrollOffset = bundle.getInt(KEY_SCROLL_OFFSET, 0).coerceAtLeast(0),
            draftText = (bundle.getString(KEY_DRAFT_TEXT) ?: "").take(MAX_RESTORE_DRAFT_CHARS)
        )
    }
}

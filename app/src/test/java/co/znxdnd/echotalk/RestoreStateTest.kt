package co.znxdnd.echotalk

import android.os.Bundle
import androidx.lifecycle.SavedStateHandle
import co.znxdnd.echotalk.core.state.ChatRestoreSnapshot
import co.znxdnd.echotalk.core.state.RestoreStateStore
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = EchoTalkApplication::class)
class RestoreStateTest {

    @Test
    fun savedStateHandlePreservesOpenChatScrollAndDraftWithoutHeavyPayload() {
        val handle = SavedStateHandle()
        val snapshot = ChatRestoreSnapshot(
            openChatId = "partner_42",
            scrollIndex = 18,
            scrollOffset = 124,
            draftText = "Finishing this thought later"
        )
        RestoreStateStore.save(handle, snapshot)
        val restored = RestoreStateStore.restore(handle)

        assertEquals("partner_42", restored.openChatId)
        assertEquals(18, restored.scrollIndex)
        assertEquals(124, restored.scrollOffset)
        assertEquals("Finishing this thought later", restored.draftText)
    }

    @Test
    fun bundleRoundTripCapsOverlongDraftsAndClampsNegativeScrolls() {
        val bundle = Bundle()
        val oversizedDraft = "x".repeat(RestoreStateStore.MAX_RESTORE_DRAFT_CHARS + 500)
        RestoreStateStore.saveToBundle(
            bundle,
            ChatRestoreSnapshot(
                openChatId = "partner_77",
                scrollIndex = -5,
                scrollOffset = -12,
                draftText = oversizedDraft
            )
        )
        val restored = RestoreStateStore.restoreFromBundle(bundle)
        assertEquals("partner_77", restored.openChatId)
        assertEquals(0, restored.scrollIndex)
        assertEquals(0, restored.scrollOffset)
        assertEquals(RestoreStateStore.MAX_RESTORE_DRAFT_CHARS, restored.draftText.length)
    }
}

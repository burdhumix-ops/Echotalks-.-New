package co.znxdnd.echotalk

import co.znxdnd.echotalk.audio.AudioTranscriptionEngine
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DirectMessagePolishTest {

    private lateinit var repository: EchoTalkRepository

    @Before
    fun setUp() {
        repository = EchoTalkRepository.getInstance()
        AudioTranscriptionEngine.clearAll()
    }

    @Test
    fun repository_togglesMessagePinningCorrectly() {
        val convId = "u-lucas"
        val msgId = "msg-pin-101"

        // Initially not pinned
        assertFalse(repository.isMessagePinned(convId, msgId))

        // Toggle pin -> true
        val pinned = repository.togglePinMessage(convId, msgId)
        assertTrue("Message should now be pinned", pinned)
        assertTrue(repository.isMessagePinned(convId, msgId))
        assertTrue(repository.pinnedMessageIds.value[convId]?.contains(msgId) == true)

        // Toggle pin again -> false (unpin)
        val unpinned = repository.togglePinMessage(convId, msgId)
        assertFalse("Message should now be unpinned", unpinned)
        assertFalse(repository.isMessagePinned(convId, msgId))
    }

    @Test
    fun repository_togglesMessageBookmarksCorrectly() {
        val convId = "u-lucas"
        val msgId = "msg-bookmark-202"

        // Initially not bookmarked
        assertFalse(repository.isMessageBookmarked(convId, msgId))

        // Toggle bookmark -> true
        val bookmarked = repository.toggleBookmarkMessage(convId, msgId)
        assertTrue("Message should now be bookmarked", bookmarked)
        assertTrue(repository.isMessageBookmarked(convId, msgId))
        assertTrue(repository.bookmarkedMessageIds.value[convId]?.contains(msgId) == true)

        // Toggle bookmark again -> false
        val removed = repository.toggleBookmarkMessage(convId, msgId)
        assertFalse("Message bookmark should be removed", removed)
        assertFalse(repository.isMessageBookmarked(convId, msgId))
    }

    @Test
    fun audioTranscriptionEngine_providesTranscriptAndExpandsState() {
        val voiceMsg = ChatMessage(
            id = "voice-test-303",
            sender = "Lucas",
            isAudio = true,
            audioDuration = "0:08",
            audioTranscript = "Hey, let's catch up later!"
        )

        // Verify direct transcript
        val transcript = AudioTranscriptionEngine.getTranscript(voiceMsg)
        assertEquals("Hey, let's catch up later!", transcript)

        // Verify fallback transcript derivation for voice notes without pre-set text
        val fallbackMsg = ChatMessage(
            id = "voice-fallback-404",
            sender = "Zavier",
            isAudio = true,
            audioDuration = "0:05"
        )
        val fallbackTranscript = AudioTranscriptionEngine.getTranscript(fallbackMsg)
        assertTrue("Fallback transcript should not be blank", fallbackTranscript.isNotBlank())

        // Verify expansion toggle
        assertFalse(AudioTranscriptionEngine.isExpanded(voiceMsg.id))
        AudioTranscriptionEngine.toggleExpanded(voiceMsg.id)
        assertTrue(AudioTranscriptionEngine.isExpanded(voiceMsg.id))
        AudioTranscriptionEngine.toggleExpanded(voiceMsg.id)
        assertFalse(AudioTranscriptionEngine.isExpanded(voiceMsg.id))
    }
}

package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.model.MUSIC_SHARE_NOTIFICATION_TEXT
import co.znxdnd.echotalk.data.model.resolveMessageNotificationPreview
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class MusicShareNotificationTest {

    @Test
    fun musicNotificationNeverIncludesTrackTitle() {
        val secretTitle = "Private Birthday Recording"
        val preview = resolveMessageNotificationPreview(
            isMusic = true,
            isViewOnce = false,
            text = secretTitle
        )
        assertEquals(MUSIC_SHARE_NOTIFICATION_TEXT, preview)
        assertEquals("Shared a song with you", preview)
        assertFalse(preview.contains(secretTitle))
    }

    @Test
    fun nonMusicMessageKeepsPreview() {
        val preview = resolveMessageNotificationPreview(
            isMusic = false,
            isViewOnce = false,
            text = "See you at six"
        )
        assertEquals("See you at six", preview)
    }

    @Test
    fun viewOnceMessageUsesGenericPreview() {
        val preview = resolveMessageNotificationPreview(
            isMusic = false,
            isViewOnce = true,
            text = "Caption"
        )
        assertEquals("Sent a view-once photo", preview)
    }
}

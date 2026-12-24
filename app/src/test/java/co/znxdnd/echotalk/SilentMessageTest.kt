package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.chat.SilentMessageHelper
import co.znxdnd.echotalk.data.model.ChatMessage
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SilentMessageTest {
    @Test
    fun silentMessagesSuppressNotificationSound() {
        val msg = ChatMessage(id = "m1", sender = "Alex", text = "Quiet ping", isSilent = true)
        assertTrue(msg.isSilent)
        assertFalse(SilentMessageHelper.shouldPlaySound(isSilent = msg.isSilent, userSoundEnabled = true))
        assertTrue(SilentMessageHelper.shouldPlaySound(isSilent = false, userSoundEnabled = true))
        assertFalse(SilentMessageHelper.shouldPlaySound(isSilent = false, userSoundEnabled = false))
    }
}

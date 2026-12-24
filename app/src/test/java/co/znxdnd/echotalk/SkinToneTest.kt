package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.chat.EmojiSkinTone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SkinToneTest {
    @Test
    fun exposesSixEmojiSkinToneOptionsIncludingDefault() {
        assertEquals(6, EmojiSkinTone.entries.size)
        assertEquals("", EmojiSkinTone.DEFAULT.modifier)
        assertTrue(EmojiSkinTone.LIGHT.modifier.isNotEmpty())
    }
}

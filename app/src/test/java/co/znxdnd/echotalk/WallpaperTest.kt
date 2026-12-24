package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.chat.ChatWallpaperExtraJson
import org.junit.Assert.assertEquals
import org.junit.Test

class WallpaperTest {
    @Test
    fun storesPerChatAndGlobalWallpaperUnderExtraJsonKey() {
        val global = ChatWallpaperExtraJson.write(null, ChatWallpaperExtraJson.GLOBAL_KEY, "aurora")
        assertEquals("aurora", ChatWallpaperExtraJson.read(global, "chat-99"))
        val specific = ChatWallpaperExtraJson.write(global, "chat-99", "rose_gold")
        assertEquals("rose_gold", ChatWallpaperExtraJson.read(specific, "chat-99"))
        assertEquals("aurora", ChatWallpaperExtraJson.read(specific, "chat-other"))
    }
}

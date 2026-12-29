package co.znxdnd.echotalk

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SharedItemMenuTest {
    @Test
    fun sharedMediaItemMenuIncludesAllRequiredActions() {
        val src = listOf(
            File("src/main/java/co/znxdnd/echotalk/ui/screens/profile/ProfileSharedMediaTools.kt"),
            File("app/src/main/java/co/znxdnd/echotalk/ui/screens/profile/ProfileSharedMediaTools.kt")
        ).first { it.exists() }.readText()
        assertTrue(src.contains("Save to Saved messages"))
        assertTrue(src.contains("Forward"))
        assertTrue(src.contains("Open in chat"))
        assertTrue(src.contains("Set as main photo"))
        assertTrue(src.contains("Delete"))
    }
}

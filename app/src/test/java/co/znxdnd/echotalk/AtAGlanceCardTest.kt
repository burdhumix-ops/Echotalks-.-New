package co.znxdnd.echotalk

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AtAGlanceCardTest {
    @Test
    fun atAGlanceCardDisplaysOwnerCounts() {
        val src = listOf(
            File("src/main/java/co/znxdnd/echotalk/ui/screens/profile/ProfileOwnerExtras.kt"),
            File("app/src/main/java/co/znxdnd/echotalk/ui/screens/profile/ProfileOwnerExtras.kt")
        ).first { it.exists() }.readText()
        assertTrue(src.contains("Your profile at a glance"))
        assertTrue(src.contains("GlanceStat(\"Friends\", friendsCount)"))
        assertTrue(src.contains("GlanceStat(\"Songs\", songsCount)"))
        assertTrue(src.contains("GlanceStat(\"Moments\", momentsCount)"))
        assertTrue(src.contains("GlanceStat(\"Photos\", photosCount)"))
    }
}

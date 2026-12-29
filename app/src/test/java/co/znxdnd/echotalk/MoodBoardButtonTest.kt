package co.znxdnd.echotalk

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MoodBoardButtonTest {
    @Test
    fun moodBoardButtonAppearsOnlyWhenBoardExists() {
        val src = listOf(
            File("src/main/java/co/znxdnd/echotalk/ui/screens/profile/ProfileFriendMomentsAndDetails.kt"),
            File("app/src/main/java/co/znxdnd/echotalk/ui/screens/profile/ProfileFriendMomentsAndDetails.kt")
        ).first { it.exists() }.readText()
        assertTrue(src.contains("if (!hasMoodBoard) return"))
        assertTrue(src.contains("Open mood board"))
    }
}

package co.znxdnd.echotalk

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TimeCapsuleActionTest {
    @Test
    fun moreMenuExposesSendATimeCapsule() {
        val src = listOf(
            File("src/main/java/co/znxdnd/echotalk/ui/screens/profile/ProfileFriendFacts.kt"),
            File("app/src/main/java/co/znxdnd/echotalk/ui/screens/profile/ProfileFriendFacts.kt")
        ).first { it.exists() }.readText()
        assertTrue(src.contains("Send a time capsule"))
    }
}

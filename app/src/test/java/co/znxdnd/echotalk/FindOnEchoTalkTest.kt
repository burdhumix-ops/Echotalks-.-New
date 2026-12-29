package co.znxdnd.echotalk

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class FindOnEchoTalkTest {
    @Test
    fun findOnEchoTalkButtonExistsOnOwnProfile() {
        val src = listOf(
            File("src/main/java/co/znxdnd/echotalk/ui/screens/profile/ProfileOwnerExtras.kt"),
            File("app/src/main/java/co/znxdnd/echotalk/ui/screens/profile/ProfileOwnerExtras.kt")
        ).first { it.exists() }.readText()
        assertTrue(src.contains("Find on EchoTalk"))
        assertTrue(src.contains("find_on_echotalk_btn"))
    }
}

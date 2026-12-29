package co.znxdnd.echotalk

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class FeedbackTest {
    private fun readSource(relativePath: String): String = listOf(
        File("src/main/java/$relativePath"),
        File("app/src/main/java/$relativePath")
    ).first { it.exists() }.readText()

    @Test
    fun hapticsRingAndCheckmarkSpringAreWired() {
        val header = readSource("co/znxdnd/echotalk/ui/screens/profile/ProfileV2Header.kt")
        val extras = readSource("co/znxdnd/echotalk/ui/screens/profile/ProfileOwnerExtras.kt")
        val profile = readSource("co/znxdnd/echotalk/ui/screens/ProfileScreen.kt")

        assertTrue(header.contains("EchoHaptics.tick"))
        assertTrue(profile.contains("EchoHaptics.tick"))
        assertTrue(extras.contains("durationMillis = 400"))
        assertTrue(extras.contains("checkPopSpring()"))
    }
}

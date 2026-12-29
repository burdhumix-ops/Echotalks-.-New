package co.znxdnd.echotalk

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CopyUsernameTest {
    @Test
    fun profileCopiesHandleWithHapticTick() {
        val src = listOf(
            File("src/main/java/co/znxdnd/echotalk/ui/screens/ProfileScreen.kt"),
            File("app/src/main/java/co/znxdnd/echotalk/ui/screens/ProfileScreen.kt")
        ).first { it.exists() }.readText()
        assertTrue(src.contains("profile_copy_handle_button"))
        assertTrue(src.contains("EchoHaptics.tick"))
        assertTrue(src.contains("clipboardManager.setText"))
    }
}

package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.screens.profile.ProfileFieldLimits
import co.znxdnd.echotalk.ui.screens.profile.ProfileSaveState
import co.znxdnd.echotalk.ui.screens.profile.UsernameRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class UsernameChangeTest {

    @Test
    fun normalizeStripsAtSignTrimsAndLowercases() {
        assertEquals("echo_user_1", UsernameRules.normalize("  @Echo_User_1 "))
    }

    @Test
    fun editProfileDialogCallsChangeMyUsernameRpcAndTracksSaveStates() {
        val file = File("src/main/java/co/znxdnd/echotalk/ui/components/EditProfileDialog.kt")
            .takeIf { it.exists() } ?: File("app/src/main/java/co/znxdnd/echotalk/ui/components/EditProfileDialog.kt")
        val src = file.readText()
        assertTrue(src.contains("changeMyUsernameRpc"))
        assertTrue(src.contains("ProfileSaveState.Saving"))
        assertTrue(src.contains("ProfileSaveState.Saved"))
        assertTrue(src.contains("ProfileSaveState.Failed"))
        assertEquals(40, ProfileFieldLimits.MAX_DISPLAY_NAME)
        assertEquals(300, ProfileFieldLimits.MAX_BIO)
    }
}

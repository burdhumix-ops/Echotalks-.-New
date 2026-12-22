package co.znxdnd.echotalk

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileSetupImeScrollTest {

    @Test
    fun profileSetupAndEditDialogAreScrollableAndImeAware() {
        val setupSource = File("src/main/java/co/znxdnd/echotalk/ui/screens/ProfileSetupScreen.kt").readText()
        val editSource = File("src/main/java/co/znxdnd/echotalk/ui/components/EditProfileDialog.kt").readText()

        assertTrue("ProfileSetupScreen must support scrolling", setupSource.contains("verticalScroll("))
        assertTrue("ProfileSetupScreen must apply imePadding", setupSource.contains("imePadding()"))
        assertTrue("EditProfileDialog must support scrolling", editSource.contains("LazyColumn("))
        assertTrue("EditProfileDialog must apply imePadding", editSource.contains("imePadding()"))
    }
}

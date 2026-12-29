package co.znxdnd.echotalk

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ProfileTabsWiringTest {
    @Test
    fun profileTabsIntegratesToolbarFilterDensityAndLongPressMenu() {
        val src = listOf(
            File("src/main/java/co/znxdnd/echotalk/ui/screens/profile/ProfileTabs.kt"),
            File("app/src/main/java/co/znxdnd/echotalk/ui/screens/profile/ProfileTabs.kt")
        ).first { it.exists() }.readText()
        assertTrue(src.contains("SharedMediaToolbar"))
        assertTrue(src.contains("SharedMediaToolRules.filterByQuery"))
        assertTrue(src.contains("ProfileOptionalPreferences.getGridDensity"))
        assertTrue(src.contains("ProfileOptionalPreferences.setGridDensity"))
        assertTrue(src.contains(".combinedClickable("))
        assertTrue(src.contains("SharedMediaItemMenu"))
        assertTrue(src.contains("onJumpToDate"))
    }
}

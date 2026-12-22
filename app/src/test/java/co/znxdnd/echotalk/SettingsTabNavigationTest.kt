package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.components.NavTab
import co.znxdnd.echotalk.ui.components.ORDERED_NAV_TABS
import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsTabNavigationTest {

    @Test
    fun settingsTabIsPresentInBottomBarAndNavigationRail() {
        assertTrue(NavTab.allTabs.contains(NavTab.SETTINGS))
        assertTrue(NavTab.mainTabs.contains(NavTab.SETTINGS))
        assertFalse(NavTab.scrollableTabs.contains(NavTab.SETTINGS))
        assertTrue(ORDERED_NAV_TABS.contains(NavTab.SETTINGS))

        val mainSource = File("src/main/java/co/znxdnd/echotalk/MainActivity.kt").readText()
        assertTrue(mainSource.contains("NavTab.SETTINGS ->"))
        assertFalse(mainSource.contains("Coming soon", ignoreCase = true))
    }

    @Test
    fun noMainSourcesContainComingSoonPlaceholder() {
        val srcRoot = File("src/main")
        var checked = 0
        srcRoot.walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { file ->
            checked++
            assertFalse(
                "Found 'Coming soon' placeholder in ${file.path}",
                file.readText().contains("Coming soon", ignoreCase = true)
            )
        }
        assertTrue(checked > 0)
    }
}

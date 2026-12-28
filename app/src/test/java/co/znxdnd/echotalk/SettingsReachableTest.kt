package co.znxdnd.echotalk

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.navigation.custom.NavItemPref
import co.znxdnd.echotalk.navigation.custom.NavLayoutPref
import co.znxdnd.echotalk.navigation.custom.NavRules
import co.znxdnd.echotalk.ui.components.NavTab
import co.znxdnd.echotalk.ui.components.SwipeTabBar
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w390dp-h844dp")
class SettingsReachableTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun setUp() {
        RobolectricTestCleanup.repairComposeSnapshotPipeline()
    }

    @After
    fun tearDown() {
        RobolectricTestCleanup.repairComposeSnapshotPipeline()
    }

    @Test
    fun settingsTabIsPresentInAllTabsAndCannotBeHidden() {
        assertTrue(NavTab.allTabs.contains(NavTab.SETTINGS))
        val layout = NavLayoutPref(
            items = NavTab.allTabs.map { NavItemPref(it.id, visible = true) }
        )
        val attemptedHide = NavRules.setVisible(layout, NavRules.SETTINGS_ID, false)
        assertTrue(attemptedHide.items.first { it.id == NavRules.SETTINGS_ID }.visible)
    }

    @Test
    fun selectingSettingsBringsSettingsSlotIntoVisibleWindow() {
        composeRule.setContent {
            EchoTalkTheme {
                var selected by remember { mutableStateOf(NavTab.SETTINGS) }
                Box(modifier = Modifier.width(360.dp)) {
                    SwipeTabBar(
                        tabs = NavTab.allTabs,
                        selected = selected,
                        onSelect = { selected = it }
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_tab_${NavTab.SETTINGS.id}").assertIsDisplayed()
    }
}

package co.znxdnd.echotalk

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import co.znxdnd.echotalk.navigation.custom.NavIconCatalog
import co.znxdnd.echotalk.navigation.custom.NavItemPref
import co.znxdnd.echotalk.navigation.custom.NavMoreSheet
import co.znxdnd.echotalk.ui.components.NavTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NavMoreSheetTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun displaysEveryHiddenDestinationAndCallsSelectAndDismiss() {
        var selected: String? = null
        var dismissed = false
        val specs = NavIconCatalog.specs(NavTab.allTabs)
        val hidden = listOf(
            NavItemPref("rooms", visible = false),
            NavItemPref("arcade", visible = false),
            NavItemPref("ai", visible = false)
        )

        rule.setContent {
            MaterialTheme {
                NavMoreSheet(
                    hiddenItems = hidden,
                    specs = specs,
                    onSelect = { selected = it },
                    onDismiss = { dismissed = true }
                )
            }
        }

        rule.onNodeWithTag("nav_more_item_rooms").assertIsDisplayed()
        rule.onNodeWithTag("nav_more_item_arcade").assertIsDisplayed()
        rule.onNodeWithTag("nav_more_item_ai").assertIsDisplayed()

        rule.onNodeWithTag("nav_more_item_arcade").performClick()
        assertEquals("arcade", selected)
        assertTrue(dismissed)
    }
}

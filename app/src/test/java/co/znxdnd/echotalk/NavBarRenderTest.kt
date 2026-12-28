package co.znxdnd.echotalk

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import co.znxdnd.echotalk.navigation.custom.EchoNavBar
import co.znxdnd.echotalk.navigation.custom.NavIconCatalog
import co.znxdnd.echotalk.navigation.custom.NavItemPref
import co.znxdnd.echotalk.navigation.custom.NavLayoutPref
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
class NavBarRenderTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun rendersVisibleItemsAndShowsMoreButtonWhenHiddenExist() {
        var selectedId: String? = null
        var moreClicked = false
        val specs = NavIconCatalog.specs(NavTab.allTabs)
        val layout = NavLayoutPref(
            size = "MEDIUM",
            items = listOf(
                NavItemPref("profile", visible = true),
                NavItemPref("dms", visible = true),
                NavItemPref("settings", visible = true),
                NavItemPref("arcade", visible = false)
            )
        )

        rule.setContent {
            MaterialTheme {
                EchoNavBar(
                    layout = layout,
                    specs = specs,
                    selectedId = "dms",
                    onSelect = { selectedId = it },
                    onMore = { moreClicked = true }
                )
            }
        }

        rule.onNodeWithTag("nav_item_profile").assertIsDisplayed()
        rule.onNodeWithTag("nav_item_dms").assertIsDisplayed()
        rule.onNodeWithTag("nav_item_settings").assertIsDisplayed()

        rule.onNodeWithTag("nav_item_profile").performClick()
        assertEquals("profile", selectedId)

        rule.onNodeWithTag("echo_nav_bar").performTouchInput {
            swipeLeft(startX = width * 0.9f, endX = 0f, durationMillis = 180)
        }
        rule.waitForIdle()
        rule.onNodeWithTag("nav_more_button").assertIsDisplayed()
        rule.onNodeWithTag("nav_more_button").performClick()
        assertTrue(moreClicked)
    }

    @Test
    fun hidesMoreButtonWhenAllKnownItemsAreVisible() {
        val specs = NavIconCatalog.specs(NavTab.allTabs)
        val layout = NavLayoutPref(
            size = "MEDIUM",
            items = NavTab.allTabs.map { NavItemPref(it.id, visible = true) }
        )

        rule.setContent {
            MaterialTheme {
                EchoNavBar(
                    layout = layout,
                    specs = specs,
                    selectedId = "settings",
                    onSelect = {},
                    onMore = {}
                )
            }
        }

        rule.onNodeWithTag("nav_more_button").assertDoesNotExist()
    }
}

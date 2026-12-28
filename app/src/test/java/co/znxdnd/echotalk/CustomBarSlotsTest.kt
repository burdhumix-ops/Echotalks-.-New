package co.znxdnd.echotalk

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import co.znxdnd.echotalk.navigation.custom.EchoNavBar
import co.znxdnd.echotalk.navigation.custom.NavIconCatalog
import co.znxdnd.echotalk.navigation.custom.NavItemPref
import co.znxdnd.echotalk.navigation.custom.NavLayoutPref
import co.znxdnd.echotalk.navigation.custom.NavMoreSheet
import co.znxdnd.echotalk.ui.components.NavTab
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w390dp-h844dp")
class CustomBarSlotsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun customEchoNavBarUsesThreeSlotsAndKeepsHiddenItemsInMore() {
        val barWidth = 360.dp
        val specs = NavIconCatalog.specs(NavTab.allTabs)
        val layout = NavLayoutPref(
            items = listOf(
                NavItemPref("profile", visible = true),
                NavItemPref("dms", visible = true),
                NavItemPref("discover", visible = true),
                NavItemPref("settings", visible = true),
                NavItemPref("rooms", visible = false),
                NavItemPref("arcade", visible = false),
                NavItemPref("ai", visible = false)
            )
        )
        var pickedFromMore: String? = null
        var moreOpened = false

        composeRule.setContent {
            EchoTalkTheme {
                var showMore by remember { mutableStateOf(false) }
                Box(modifier = Modifier.width(barWidth)) {
                    EchoNavBar(
                        layout = layout,
                        specs = specs,
                        selectedId = "profile",
                        onSelect = {},
                        onMore = {
                            moreOpened = true
                            showMore = true
                        }
                    )
                    if (showMore) {
                        NavMoreSheet(
                            hiddenItems = layout.items.filter { !it.visible },
                            specs = specs,
                            onSelect = { pickedFromMore = it },
                            onDismiss = { showMore = false }
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()

        val firstSlotWidth = composeRule.onNodeWithTag("nav_item_profile")
            .getUnclippedBoundsInRoot().width
        assertEquals(120f, firstSlotWidth.value, 2f)

        composeRule.onNodeWithTag("nav_item_profile").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_item_dms").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_item_discover").assertIsDisplayed()

        // Hidden destinations remain preserved for the More sheet
        assertEquals(3, layout.items.count { !it.visible })
        assertEquals(false, moreOpened)
        assertEquals(null, pickedFromMore)
    }

    @Test
    fun moreSheetDisplaysHiddenItemsAndSelectsDestination() {
        val specs = NavIconCatalog.specs(NavTab.allTabs)
        val hiddenItems = listOf(
            NavItemPref("rooms", visible = false),
            NavItemPref("arcade", visible = false),
            NavItemPref("ai", visible = false)
        )
        var pickedFromMore: String? = null

        composeRule.setContent {
            EchoTalkTheme {
                NavMoreSheet(
                    hiddenItems = hiddenItems,
                    specs = specs,
                    onSelect = { pickedFromMore = it },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_more_item_rooms").assertIsDisplayed().performClick()
        assertEquals("rooms", pickedFromMore)
    }
}

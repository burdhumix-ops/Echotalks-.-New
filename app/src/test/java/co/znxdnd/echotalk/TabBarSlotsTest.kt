package co.znxdnd.echotalk

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.ui.components.NavTab
import co.znxdnd.echotalk.ui.components.SWIPE_VISIBLE_TAB_SLOTS
import co.znxdnd.echotalk.ui.components.SwipeTabBar
import co.znxdnd.echotalk.ui.components.swipeTabTargetStartIndex
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w390dp-h844dp")
class TabBarSlotsTest {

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
    fun targetStartIndexKeepsSelectedTabVisibleInThreeSlotWindow() {
        assertEquals(3, SWIPE_VISIBLE_TAB_SLOTS)
        assertEquals(0, swipeTabTargetStartIndex(selectedIndex = 0, itemCount = 7))
        assertEquals(2, swipeTabTargetStartIndex(selectedIndex = 2, itemCount = 7))
        assertEquals(4, swipeTabTargetStartIndex(selectedIndex = 6, itemCount = 7))
    }

    @Test
    fun exactlyThreeSlotsFitWidthAndTapSelectsTab() {
        val barWidthDp = 360.dp
        val widths = mutableMapOf<NavTab, Float>()
        var expectedSlotPx = 0f
        var selectedTab = NavTab.PROFILE

        composeRule.setContent {
            expectedSlotPx = with(LocalDensity.current) { (barWidthDp / 3).toPx() }
            EchoTalkTheme {
                var current by remember { mutableStateOf(NavTab.PROFILE) }
                val listState = rememberLazyListState()
                Box(modifier = Modifier.width(barWidthDp)) {
                    SwipeTabBar(
                        tabs = NavTab.allTabs,
                        selected = current,
                        listState = listState,
                        onSelect = { tab ->
                            current = tab
                            selectedTab = tab
                        },
                        slotContent = { tab, slotWidth, selected, onClick ->
                            co.znxdnd.echotalk.ui.components.NavSlot(
                                tab = tab,
                                width = slotWidth,
                                selected = selected,
                                onClick = onClick,
                                modifier = Modifier.onGloballyPositioned { coords ->
                                    widths[tab] = coords.size.width.toFloat()
                                }
                            )
                        }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Each rendered slot occupies exactly one third of the bar width
        assertTrue(widths.isNotEmpty())
        widths.values.forEach { w ->
            assertEquals(expectedSlotPx, w, 2f)
        }

        // First three tabs visible; tap selects the second tab
        composeRule.onNodeWithTag("nav_tab_${NavTab.PROFILE.id}").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_${NavTab.DMS.id}").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_${NavTab.DISCOVER.id}").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_${NavTab.DMS.id}").performClick()
        composeRule.waitForIdle()
        assertEquals(NavTab.DMS, selectedTab)

        // Swiping left reveals the next tab in the snapping row
        composeRule.onNodeWithTag("nav_tab_${NavTab.DMS.id}").performTouchInput {
            swipeLeft(startX = width * 0.9f, endX = 0f, durationMillis = 180)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_tab_${NavTab.SETTINGS.id}").assertIsDisplayed()
    }
}

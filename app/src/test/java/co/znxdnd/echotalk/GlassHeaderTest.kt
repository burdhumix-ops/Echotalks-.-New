package co.znxdnd.echotalk

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.ui.components.EchoGlassHeaderSpecs
import co.znxdnd.echotalk.ui.components.EchoGlassSearchField
import co.znxdnd.echotalk.ui.components.EchoGlassTopBar
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GlassHeaderTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun glassHeaderSpecsMatchRequirements() {
        assertEquals(56.dp, EchoGlassHeaderSpecs.COLLAPSED_HEIGHT)
        assertEquals(120.dp, EchoGlassHeaderSpecs.EXPANDED_HEIGHT)
        assertEquals(20.dp, EchoGlassHeaderSpecs.BLUR_RADIUS)
        assertEquals(44.dp, EchoGlassHeaderSpecs.SEARCH_FIELD_HEIGHT)
        assertEquals(8.dp, EchoGlassHeaderSpecs.DIVIDER_SCROLL_THRESHOLD)
        assertEquals(0.72f, EchoGlassHeaderSpecs.SURFACE_ALPHA, 0.001f)
        assertEquals(17f, EchoGlassHeaderSpecs.COLLAPSED_TITLE_SP, 0.001f)
        assertEquals(28.dp, EchoGlassHeaderSpecs.SHEET_TOP_CORNER)
        assertEquals(32.dp, EchoGlassHeaderSpecs.DRAG_HANDLE_WIDTH)
        assertEquals(4.dp, EchoGlassHeaderSpecs.DRAG_HANDLE_HEIGHT)
        assertEquals(0.40f, EchoGlassHeaderSpecs.SHEET_SCRIM_ALPHA, 0.001f)
    }

    @Test
    fun expandedHeaderShowsLargeTitleAndNoDivider() {
        composeTestRule.setContent {
            EchoTalkTheme {
                EchoGlassTopBar(
                    title = "Settings",
                    collapsed = false,
                    showDivider = false,
                    onBack = {},
                    onCollapsedSearchClick = {}
                )
            }
        }
        composeTestRule.onNodeWithTag("echo_glass_top_bar_expanded_title").assertIsDisplayed()
        composeTestRule.onNodeWithTag("echo_glass_top_bar_divider").assertDoesNotExist()
        composeTestRule.onNodeWithTag("echo_glass_header_search_button").assertDoesNotExist()
    }

    @Test
    fun collapsedHeaderShowsCompactTitleDividerAndSearchIcon() {
        composeTestRule.setContent {
            EchoTalkTheme {
                EchoGlassTopBar(
                    title = "Settings",
                    collapsed = true,
                    showDivider = true,
                    onBack = {},
                    onCollapsedSearchClick = {}
                )
            }
        }
        composeTestRule.onNodeWithTag("echo_glass_top_bar_collapsed_title").assertIsDisplayed()
        composeTestRule.onNodeWithTag("echo_glass_top_bar_divider").assertIsDisplayed()
        composeTestRule.onNodeWithTag("echo_glass_header_search_button").assertIsDisplayed()
    }

    @Test
    fun searchFieldRendersInsideListContract() {
        composeTestRule.setContent {
            EchoTalkTheme {
                EchoGlassSearchField(query = "", onQueryChange = {})
            }
        }
        composeTestRule.onNodeWithTag("settings_search_input").assertIsDisplayed()
        assertTrue(EchoGlassHeaderSpecs.SEARCH_FIELD_HEIGHT == 44.dp)
    }
}

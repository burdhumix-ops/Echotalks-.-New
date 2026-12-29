package co.znxdnd.echotalk

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import co.znxdnd.echotalk.ui.screens.profile.ProfileCompactCollapsingBar
import co.znxdnd.echotalk.ui.screens.profile.computeBannerParallaxOffsetPx
import co.znxdnd.echotalk.ui.screens.profile.computeCollapseFraction
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ParallaxHeaderTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun bannerParallaxMovesAtHalfScrollSpeedAndClampsCollapseFraction() {
        assertEquals(0f, computeBannerParallaxOffsetPx(-20f), 0.001f)
        assertEquals(50f, computeBannerParallaxOffsetPx(100f), 0.001f)
        assertEquals(0.5f, computeCollapseFraction(100f, 200f), 0.001f)
        assertEquals(1f, computeCollapseFraction(500f, 200f), 0.001f)
    }

    @Test
    fun collapsedStickyBarShowsNameShareAndMoreActions() {
        composeTestRule.setContent {
            EchoTalkTheme {
                ProfileCompactCollapsingBar(
                    visible = true,
                    displayName = "Maya Lin",
                    avatarUrl = "",
                    onShare = {},
                    onMore = {}
                )
            }
        }
        composeTestRule.onNodeWithTag("profile_compact_collapsing_bar").assertIsDisplayed()
        composeTestRule.onNodeWithText("Maya Lin").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_compact_share_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_compact_more_btn").assertIsDisplayed()
    }
}

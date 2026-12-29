package co.znxdnd.echotalk

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import co.znxdnd.echotalk.ui.screens.profile.ProfileActionRow
import co.znxdnd.echotalk.ui.screens.profile.ProfileBioBlock
import co.znxdnd.echotalk.ui.screens.profile.ProfileChipsRow
import co.znxdnd.echotalk.ui.screens.profile.ProfileFieldLimits
import co.znxdnd.echotalk.ui.screens.profile.RedesignedProfileBannerHeader
import co.znxdnd.echotalk.ui.screens.profile.formatJoinedMonthYear
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProfileLayoutTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun bannerBioMaxSixChipsAndActionRowRenderCleanly() {
        assertEquals(16f / 5f, ProfileFieldLimits.BANNER_ASPECT_RATIO, 0.001f)
        assertEquals(6, ProfileFieldLimits.MAX_CHIPS)
        assertNotNull(formatJoinedMonthYear(1_700_000_000_000L))

        val nineChips = (1..9).map { "Tag$it" }
        composeTestRule.setContent {
            EchoTalkTheme {
                Column {
                    RedesignedProfileBannerHeader(
                        displayName = "Maya Lin",
                        username = "maya_lin",
                        bannerUrl = "",
                        avatarUrl = "",
                        isVerified = true,
                        isPremium = false
                    )
                    ProfileBioBlock(bio = "Exploring quiet design and warm soundscapes.")
                    ProfileChipsRow(chips = nineChips)
                    ProfileActionRow(isOwnProfile = true, friendLabel = "Add friend")
                }
            }
        }

        composeTestRule.onNodeWithTag("redesigned_profile_header").assertIsDisplayed()
        composeTestRule.onNodeWithText("Maya Lin").assertIsDisplayed()
        composeTestRule.onNodeWithText("@maya_lin").assertIsDisplayed()
        composeTestRule.onNodeWithText("Tag6").assertIsDisplayed()
        composeTestRule.onNodeWithText("Tag7").assertDoesNotExist()
        composeTestRule.onNodeWithTag("profile_edit_button").assertIsDisplayed()
    }
}

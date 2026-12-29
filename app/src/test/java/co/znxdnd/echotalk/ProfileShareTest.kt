package co.znxdnd.echotalk

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import co.znxdnd.echotalk.ui.screens.profile.ProfileLinkHelper
import co.znxdnd.echotalk.ui.screens.profile.ProfileShareSheet
import co.znxdnd.echotalk.ui.screens.profile.generateProfileQrBitmap
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProfileShareTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun profileLinkRoundTripsAndGeneratesZxingQrBitmap() {
        val link = ProfileLinkHelper.buildProfileLink("  @Maya_01 ")
        assertEquals("echotalk://user/maya_01", link)
        assertEquals("maya_01", ProfileLinkHelper.parseUsername(link))
        assertNull(ProfileLinkHelper.parseUsername("https://example.com/user/maya_01"))

        val bitmap = generateProfileQrBitmap(link, 256)
        assertNotNull(bitmap)
        assertEquals(256, bitmap?.width)
        assertEquals(256, bitmap?.height)
    }

    @Test
    fun profileShareSheetShowsQrLinkCopyAndShareButtons() {
        composeTestRule.setContent {
            EchoTalkTheme {
                ProfileShareSheet(
                    username = "maya_01",
                    displayName = "Maya Lin",
                    onDismiss = {}
                )
            }
        }
        composeTestRule.onNodeWithTag("profile_share_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_qr_image").assertIsDisplayed()
        composeTestRule.onNodeWithText("echotalk://user/maya_01").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_copy_link_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_system_share_btn").assertIsDisplayed()
    }
}

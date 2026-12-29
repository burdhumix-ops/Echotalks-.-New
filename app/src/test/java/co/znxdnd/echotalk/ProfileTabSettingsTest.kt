package co.znxdnd.echotalk

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import co.znxdnd.echotalk.ui.screens.profile.ProfileTabSettings
import co.znxdnd.echotalk.ui.screens.profile.ProfileTabVisibilityRules
import co.znxdnd.echotalk.ui.screens.profile.ProfileVisibilitySheet
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProfileTabSettingsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun normalizesTabSettingsAndSavesThroughVisibilitySheet() {
        val normalized = ProfileTabVisibilityRules.normalize(
            ProfileTabSettings(mainTab = "links", momentsVisibility = "FRIENDS", photosVisibility = "invalid", musicVisibility = "only_me")
        )
        assertEquals("photos", normalized.mainTab)
        assertEquals("friends", normalized.momentsVisibility)
        assertEquals("everyone", normalized.photosVisibility)
        assertEquals("only_me", normalized.musicVisibility)

        var saved: ProfileTabSettings? = null
        composeTestRule.setContent {
            EchoTalkTheme {
                ProfileVisibilitySheet(
                    initialSettings = ProfileTabSettings(),
                    onSaved = { saved = it },
                    onDismiss = {},
                    saver = { Result.success(it) }
                )
            }
        }
        composeTestRule.onNodeWithTag("visibility_main_tab_music").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("visibility_moments_friends").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("profile_visibility_save_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("profile_visibility_saved_label").performScrollTo().assertIsDisplayed()
        assertEquals("music", saved?.mainTab)
        assertEquals("friends", saved?.momentsVisibility)
    }
}

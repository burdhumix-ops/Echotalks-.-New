package co.znxdnd.echotalk

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import co.znxdnd.echotalk.ui.screens.profile.ProfileAccentGate
import co.znxdnd.echotalk.ui.screens.profile.ProfileAccentPicker
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PremiumAccentGateTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun nonPremiumFallsBackToThemePrimaryAndShowsCalmSeePremiumCta() {
        val fallback = Color(0xFF88AAFF)
        assertFalse(ProfileAccentGate.canApplyAccent(false))
        assertEquals(fallback, ProfileAccentGate.effectiveAccent(false, "coral", fallback))
        assertTrue(ProfileAccentGate.canApplyAccent(true))

        var seePremiumClicked = false
        composeTestRule.setContent {
            EchoTalkTheme {
                ProfileAccentPicker(
                    isPremium = false,
                    selectedAccentId = "sky",
                    onSelectAccent = {},
                    onSeePremium = { seePremiumClicked = true }
                )
            }
        }
        composeTestRule.onNodeWithTag("profile_accent_premium_label").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_accent_see_premium_btn").assertIsDisplayed().performClick()
        assertTrue(seePremiumClicked)
    }

    @Test
    fun premiumAllowsSelectingAccentSwatchDirectly() {
        var selected: String? = null
        composeTestRule.setContent {
            EchoTalkTheme {
                ProfileAccentPicker(
                    isPremium = true,
                    selectedAccentId = "sky",
                    onSelectAccent = { selected = it },
                    onSeePremium = {}
                )
            }
        }
        composeTestRule.onNodeWithTag("profile_accent_premium_label").assertDoesNotExist()
        composeTestRule.onNodeWithTag("profile_accent_swatch_mint").performClick()
        assertEquals("mint", selected)
    }
}

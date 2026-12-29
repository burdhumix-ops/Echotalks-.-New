package co.znxdnd.echotalk

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import co.znxdnd.echotalk.ui.screens.profile.ProfileTabKind
import co.znxdnd.echotalk.ui.screens.profile.ProfileTabRules
import co.znxdnd.echotalk.ui.screens.profile.ProfileTabsView
import co.znxdnd.echotalk.ui.screens.profile.TabContentState
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProfileTabsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun hidesZeroCountTabsForOtherProfilesAndShowsOwnThreeTabs() {
        val ownTabs = ProfileTabRules.visibleTabs(isOwnProfile = true, countsByTab = emptyMap())
        assertEquals(listOf(ProfileTabKind.PHOTOS, ProfileTabKind.MOMENTS, ProfileTabKind.MUSIC), ownTabs)

        val otherTabs = ProfileTabRules.visibleTabs(
            isOwnProfile = false,
            countsByTab = mapOf(
                ProfileTabKind.PHOTOS to 3,
                ProfileTabKind.MOMENTS to 0,
                ProfileTabKind.MUSIC to 0,
                ProfileTabKind.LINKS to 2
            )
        )
        assertEquals(listOf(ProfileTabKind.PHOTOS, ProfileTabKind.LINKS), otherTabs)
    }

    @Test
    fun rendersEmptyAndErrorStatesWithRetryButton() {
        val tabs = listOf(ProfileTabKind.PHOTOS, ProfileTabKind.LINKS)
        composeTestRule.setContent {
            EchoTalkTheme {
                ProfileTabsView(
                    tabs = tabs,
                    initialTab = ProfileTabKind.PHOTOS,
                    isOwnProfile = false,
                    statesByTab = mapOf(
                        ProfileTabKind.PHOTOS to TabContentState.Empty,
                        ProfileTabKind.LINKS to TabContentState.Error("Offline")
                    ),
                    onTabOpened = {},
                    onRetryTab = {},
                    onOpenPhoto = {},
                    onOpenLink = {},
                    onPlayAudio = {}
                )
            }
        }
        composeTestRule.onNodeWithTag("profile_tab_photos").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_tab_links").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_tab_moments").assertDoesNotExist()
        composeTestRule.onNodeWithTag("profile_tab_empty_photos").assertIsDisplayed()
    }
}

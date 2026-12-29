package co.znxdnd.echotalk

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import co.znxdnd.echotalk.ui.screens.profile.ProfileTabKind
import co.znxdnd.echotalk.ui.screens.profile.ProfileTabsView
import co.znxdnd.echotalk.ui.screens.profile.SharedMediaItem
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
class TabItemActionsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun clickingTabItemsRoutesPhotosLinksAndAudioToExpectedHandlers() {
        var openedPhotoId: String? = null
        var openedLinkId: String? = null
        var playedAudioId: String? = null

        val tabs = listOf(ProfileTabKind.PHOTOS, ProfileTabKind.LINKS, ProfileTabKind.AUDIO)
        composeTestRule.setContent {
            EchoTalkTheme {
                ProfileTabsView(
                    tabs = tabs,
                    initialTab = ProfileTabKind.PHOTOS,
                    isOwnProfile = false,
                    statesByTab = mapOf(
                        ProfileTabKind.PHOTOS to TabContentState.Loaded(
                            listOf(SharedMediaItem(id = "ph1", kind = "photos", url = "", title = "Harbor Photo"))
                        ),
                        ProfileTabKind.LINKS to TabContentState.Loaded(
                            listOf(SharedMediaItem(id = "lk1", kind = "links", url = "https://echotalk.example", title = "Design Link"))
                        ),
                        ProfileTabKind.AUDIO to TabContentState.Loaded(
                            listOf(SharedMediaItem(id = "au1", kind = "audio", url = "", title = "Rain Clip"))
                        )
                    ),
                    onTabOpened = {},
                    onRetryTab = {},
                    onOpenPhoto = { openedPhotoId = it.id },
                    onOpenLink = { openedLinkId = it.id },
                    onPlayAudio = { playedAudioId = it.id }
                )
            }
        }

        composeTestRule.onNodeWithText("Harbor Photo").performClick()
        assertEquals("ph1", openedPhotoId)

        composeTestRule.onNodeWithText("Links").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Design Link").performClick()
        assertEquals("lk1", openedLinkId)

        composeTestRule.onNodeWithText("Audio").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Rain Clip").performClick()
        assertEquals("au1", playedAudioId)
    }
}

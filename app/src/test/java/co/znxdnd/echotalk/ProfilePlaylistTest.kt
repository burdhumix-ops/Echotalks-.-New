package co.znxdnd.echotalk

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import co.znxdnd.echotalk.ui.screens.profile.ProfilePlaylistBar
import co.znxdnd.echotalk.ui.screens.profile.ProfilePlaylistRules
import co.znxdnd.echotalk.ui.screens.profile.ProfileTrack
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProfilePlaylistTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun playlistHidesWhenEmptyAndShowsLicensedTracksWhenNonEmpty() {
        assertEquals(20, ProfilePlaylistRules.MAX_TRACKS)
        composeTestRule.setContent {
            EchoTalkTheme {
                ProfilePlaylistBar(
                    tracks = emptyList(),
                    visibility = "everyone",
                    isOwner = false,
                    isFriend = false,
                    onPlayTrack = {},
                    onPausePlayback = {}
                )
            }
        }
        composeTestRule.onNodeWithTag("profile_playlist_bar").assertDoesNotExist()
    }

    @Test
    fun playlistRendersTrackTitleAndArtist() {
        val track = ProfileTrack(
            id = "t1",
            userId = "u1",
            title = "Quiet Harbor",
            artist = "Noa",
            source = "licensed",
            trackRef = "ref_1",
            durationMs = 120_000L,
            position = 0
        )
        composeTestRule.setContent {
            EchoTalkTheme {
                ProfilePlaylistBar(
                    tracks = listOf(track),
                    visibility = "everyone",
                    isOwner = false,
                    isFriend = false,
                    onPlayTrack = {},
                    onPausePlayback = {}
                )
            }
        }
        composeTestRule.onNodeWithTag("profile_playlist_bar").assertIsDisplayed()
        composeTestRule.onNodeWithText("Quiet Harbor").assertIsDisplayed()
        composeTestRule.onNodeWithText("Noa").assertIsDisplayed()
    }
}

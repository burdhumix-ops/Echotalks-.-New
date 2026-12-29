package co.znxdnd.echotalk

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import co.znxdnd.echotalk.ui.screens.profile.ProfilePlaylistBar
import co.znxdnd.echotalk.ui.screens.profile.ProfilePlaylistRules
import co.znxdnd.echotalk.ui.screens.profile.ProfileTrack
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlaylistPlaybackTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun inAppPlaybackStopsOnLeaveUnlessBackgroundPlaybackEnabled() {
        assertTrue(ProfilePlaylistRules.shouldStopPlaybackOnLeave(startedOnProfile = true, backgroundPlaybackEnabled = false))
        assertFalse(ProfilePlaylistRules.shouldStopPlaybackOnLeave(startedOnProfile = true, backgroundPlaybackEnabled = true))
        assertFalse(ProfilePlaylistRules.shouldStopPlaybackOnLeave(startedOnProfile = false, backgroundPlaybackEnabled = false))
    }

    @Test
    fun leavingProfileAfterStartingTrackInvokesPause() {
        val track = ProfileTrack(id = "t1", title = "Dusk", artist = "Koi", source = "licensed", trackRef = "r1")
        var showPlaylist by mutableStateOf(true)
        var pausedCalled = false

        composeTestRule.setContent {
            EchoTalkTheme {
                var playing by remember { mutableStateOf(false) }
                if (showPlaylist) {
                    ProfilePlaylistBar(
                        tracks = listOf(track),
                        visibility = "everyone",
                        isOwner = false,
                        isFriend = true,
                        playingTrackId = if (playing) "t1" else null,
                        backgroundPlaybackEnabled = false,
                        onPlayTrack = { playing = true },
                        onPausePlayback = {
                            playing = false
                            pausedCalled = true
                        }
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("profile_track_toggle_t1").performClick()
        showPlaylist = false
        composeTestRule.waitForIdle()
        assertTrue(pausedCalled)
    }
}

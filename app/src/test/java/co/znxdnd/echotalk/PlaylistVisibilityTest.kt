package co.znxdnd.echotalk

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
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
class PlaylistVisibilityTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun enforcesEveryoneFriendsAndOnlyMeVisibility() {
        assertTrue(ProfilePlaylistRules.canViewPlaylist("everyone", isOwner = false, isFriend = false))
        assertFalse(ProfilePlaylistRules.canViewPlaylist("friends", isOwner = false, isFriend = false))
        assertTrue(ProfilePlaylistRules.canViewPlaylist("friends", isOwner = false, isFriend = true))
        assertFalse(ProfilePlaylistRules.canViewPlaylist("only_me", isOwner = false, isFriend = true))
        assertTrue(ProfilePlaylistRules.canViewPlaylist("only_me", isOwner = true, isFriend = false))
    }

    @Test
    fun playlistHiddenForNonFriendWhenFriendsOnly() {
        val t1 = ProfileTrack(id = "t1", title = "Secret Track", artist = "A", source = "upload", trackRef = "r1")
        composeTestRule.setContent {
            EchoTalkTheme {
                ProfilePlaylistBar(
                    tracks = listOf(t1),
                    visibility = "friends",
                    isOwner = false,
                    isFriend = false,
                    onPlayTrack = {},
                    onPausePlayback = {}
                )
            }
        }
        composeTestRule.onNodeWithTag("profile_playlist_bar").assertDoesNotExist()
    }
}

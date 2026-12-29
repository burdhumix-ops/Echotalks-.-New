package co.znxdnd.echotalk

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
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
class PlaylistEditTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun reorderUpdatesPositionsDeterministically() {
        val t1 = ProfileTrack(id = "t1", title = "One", source = "licensed", trackRef = "r1", position = 0)
        val t2 = ProfileTrack(id = "t2", title = "Two", source = "licensed", trackRef = "r2", position = 1)
        val t3 = ProfileTrack(id = "t3", title = "Three", source = "licensed", trackRef = "r3", position = 2)

        val reordered = ProfilePlaylistRules.reorder(listOf(t1, t2, t3), 2, 0)
        assertEquals(listOf("t3", "t1", "t2"), reordered.map { it.id })
        assertEquals(listOf(0, 1, 2), reordered.map { it.position })
    }

    @Test
    fun editModeShowsRemoveActionForOwner() {
        val t1 = ProfileTrack(id = "t1", title = "One", artist = "A", source = "licensed", trackRef = "r1")
        var removedId: String? = null
        composeTestRule.setContent {
            EchoTalkTheme {
                ProfilePlaylistBar(
                    tracks = listOf(t1),
                    visibility = "everyone",
                    isOwner = true,
                    isFriend = false,
                    isEditMode = true,
                    onPlayTrack = {},
                    onPausePlayback = {},
                    onRemoveTrack = { removedId = it.id }
                )
            }
        }
        composeTestRule.onNodeWithTag("profile_track_remove_t1").assertIsDisplayed().performClick()
        assertEquals("t1", removedId)
    }
}

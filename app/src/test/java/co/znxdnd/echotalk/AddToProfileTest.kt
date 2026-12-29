package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.screens.profile.ProfilePlaylistRules
import co.znxdnd.echotalk.ui.screens.profile.ProfileTrack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AddToProfileTest {

    @Test
    fun blocksStreamingRejectsDuplicatesAndEnforcesTwentyTrackCap() {
        assertTrue(ProfilePlaylistRules.isAllowedSource("licensed"))
        assertTrue(ProfilePlaylistRules.isAllowedSource("upload"))
        assertFalse(ProfilePlaylistRules.isAllowedSource("streaming"))

        val candidate = ProfileTrack(
            id = "new",
            title = "Morning Dew",
            artist = "Aria",
            source = "licensed",
            trackRef = "ref_dup"
        )
        assertEquals(
            ProfilePlaylistRules.DUPLICATE_MESSAGE,
            ProfilePlaylistRules.validateAddition(listOf(candidate), candidate)
        )

        val twenty = (1..20).map { idx ->
            ProfileTrack(
                id = "t$idx",
                title = "Track $idx",
                artist = "Artist",
                source = "upload",
                trackRef = "ref_$idx"
            )
        }
        assertEquals(
            ProfilePlaylistRules.FULL_MESSAGE,
            ProfilePlaylistRules.validateAddition(twenty, candidate.copy(trackRef = "ref_21"))
        )
        assertNull(ProfilePlaylistRules.validateAddition(twenty.take(19), candidate.copy(trackRef = "ref_20")))
    }

    @Test
    fun messengerFloatingTrayGatesAddToProfileOnOfflineLicensedOrUploadedTracksOnly() {
        val trayFile = File("src/main/java/co/znxdnd/echotalk/ui/components/MessengerFloatingTray.kt")
            .takeIf { it.exists() } ?: File("app/src/main/java/co/znxdnd/echotalk/ui/components/MessengerFloatingTray.kt")
        val src = trayFile.readText()
        assertTrue(src.contains("message.musicTrack?.isOnlineOnly == false"))
        assertTrue(src.contains("label = \"Add to profile\""))
    }
}

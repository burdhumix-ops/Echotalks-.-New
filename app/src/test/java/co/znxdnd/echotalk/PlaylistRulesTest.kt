package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.experience.ExperienceFeatureRules
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PlaylistRulesTest {

    @Test
    fun track101Refused() {
        assertNotNull(ExperienceFeatureRules.validatePlaylistTrack("vid_101", 100))
    }

    @Test
    fun blankTrackRefRefused() {
        assertNotNull(ExperienceFeatureRules.validatePlaylistTrack("", 0))
        assertNotNull(ExperienceFeatureRules.validatePlaylistTrack("   ", 5))
    }

    @Test
    fun validTrackWithinLimitAllowed() {
        assertNull(ExperienceFeatureRules.validatePlaylistTrack("vid_abc123", 0))
        assertNull(ExperienceFeatureRules.validatePlaylistTrack("vid_abc123", 99))
    }
}

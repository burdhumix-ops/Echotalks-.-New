package co.znxdnd.echotalk

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.ui.screens.profile.ProfileAutoplayPolicy
import co.znxdnd.echotalk.ui.screens.profile.ProfileOptionalPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProfileAutoplayTest {
    @Test
    fun autoplaySettingDefaultsOffAndCanBeEnabled() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertFalse(ProfileOptionalPreferences.isProfileSongAutoplayEnabled(context))
        ProfileOptionalPreferences.setProfileSongAutoplayEnabled(context, true)
        assertTrue(ProfileOptionalPreferences.isProfileSongAutoplayEnabled(context))
    }

    @Test
    fun autoplayPolicyAndLinearFadeOutMatchSpec() {
        assertEquals(20_000L, ProfileOptionalPreferences.AUTOPLAY_DURATION_MS)
        assertEquals(2_000L, ProfileOptionalPreferences.AUTOPLAY_FADE_OUT_MS)
        assertFalse(ProfileAutoplayPolicy.shouldAutoplay(settingEnabled = false, hasTracks = true, hasAudioFocus = true))
        assertFalse(ProfileAutoplayPolicy.shouldAutoplay(settingEnabled = true, hasTracks = false, hasAudioFocus = true))
        assertFalse(ProfileAutoplayPolicy.shouldAutoplay(settingEnabled = true, hasTracks = true, hasAudioFocus = false))
        assertTrue(ProfileAutoplayPolicy.shouldAutoplay(settingEnabled = true, hasTracks = true, hasAudioFocus = true))

        assertEquals(ProfileOptionalPreferences.AUTOPLAY_TARGET_VOLUME, ProfileAutoplayPolicy.fadeOutVolume(0, 10), 0.0001f)
        assertEquals(ProfileOptionalPreferences.AUTOPLAY_TARGET_VOLUME / 2f, ProfileAutoplayPolicy.fadeOutVolume(5, 10), 0.0001f)
        assertEquals(0f, ProfileAutoplayPolicy.fadeOutVolume(10, 10), 0.0001f)
    }
}

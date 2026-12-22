package co.znxdnd.echotalk

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.data.local.EchoSettings
import co.znxdnd.echotalk.data.local.SettingsDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Acceptance test for P4.3: Background music playback toggle defaults ON and persists updates.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MusicBackgroundSettingTest {

    @Test
    fun echoSettingsDefaultsKeepMusicPlayingInBackgroundToTrue() {
        assertTrue(EchoSettings().keepMusicPlayingInBackground)
    }

    @Test
    fun dataStorePersistsKeepMusicPlayingInBackgroundToggle() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SettingsDataStore.getInstance(context)
        store.updateKeepMusicPlayingInBackground(false)
        assertFalse(store.settingsFlow.first().keepMusicPlayingInBackground)
        store.updateKeepMusicPlayingInBackground(true)
        assertTrue(store.settingsFlow.first().keepMusicPlayingInBackground)
    }
}

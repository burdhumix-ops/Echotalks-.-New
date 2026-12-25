package co.znxdnd.echotalk

import android.content.ComponentCallbacks2
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.core.cache.BackgroundAudioReleaser
import co.znxdnd.echotalk.core.cache.EchoMemoryGuard
import co.znxdnd.echotalk.ui.components.SoundscapePlayer
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = EchoTalkApplication::class)
class BackgroundReleaseTest {

    @Test
    fun uiHiddenMemoryTrimTriggersBackgroundAudioRelease() {
        val context = ApplicationProvider.getApplicationContext<EchoTalkApplication>()
        var registeredReleased = false
        val player = SoundscapePlayer()
        val ref = BackgroundAudioReleaser.register { registeredReleased = true }
        val guard = EchoMemoryGuard(context)

        try {
            guard.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN)
            assertTrue("Expected BackgroundAudioReleaser callback on UI_HIDDEN", registeredReleased)
        } finally {
            BackgroundAudioReleaser.unregister(ref)
            player.close()
        }
    }
}

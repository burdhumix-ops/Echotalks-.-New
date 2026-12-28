package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.model.MusicTrack
import co.znxdnd.echotalk.media.MusicPlaybackNotificationController
import co.znxdnd.echotalk.media.MusicPlaybackState
import co.znxdnd.echotalk.media.PlaybackEngine
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MediaNotificationPermissionTest {

    @Test
    fun notificationControllerDoesNotCrashWhenPostNotificationsDenied() {
        val context = RuntimeEnvironment.getApplication()
        val state = MusicPlaybackState(
            activeTrack = MusicTrack(
                videoId = "perm-1",
                title = "Quiet Harbor",
                artist = "Trio",
                thumbnailUrl = "",
                durationSeconds = 180,
                sourcePlatform = "EchoTalk Licensed"
            ),
            isPlaying = true,
            activeEngine = PlaybackEngine.NATIVE_STREAM
        )
        MusicPlaybackNotificationController.resetForTests()
        val notification = MusicPlaybackNotificationController.buildNotification(context, state)
        assertNotNull(notification)
        // Must silently return without throwing when POST_NOTIFICATIONS is not granted
        MusicPlaybackNotificationController.notifyBuilt(context, notification!!)
        MusicPlaybackNotificationController.cancel(context)
    }
}

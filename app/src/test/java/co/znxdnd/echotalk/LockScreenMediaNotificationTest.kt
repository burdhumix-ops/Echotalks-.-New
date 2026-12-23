package co.znxdnd.echotalk

import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.data.model.MusicTrack
import co.znxdnd.echotalk.media.MusicPlaybackManager
import co.znxdnd.echotalk.media.MusicPlaybackNotificationController
import co.znxdnd.echotalk.media.MusicPlaybackState
import co.znxdnd.echotalk.media.PlaybackEngine
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LockScreenMediaNotificationTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        MusicPlaybackManager.getInstance().stop(clearTrack = true)
    }

    @After
    fun tearDown() {
        MusicPlaybackManager.getInstance().stop(clearTrack = true)
    }

    @Test
    fun buildNotification_setsPublicVisibilityAndTransportCategory() {
        val track = MusicTrack(
            videoId = "vid-1",
            title = "Midnight Echoes",
            artist = "Aria Nova",
            thumbnailUrl = "https://example.com/thumb.jpg"
        )
        val state = MusicPlaybackState(
            activeTrack = track,
            isPlaying = true,
            activeEngine = PlaybackEngine.NATIVE_STREAM
        )

        val notification = MusicPlaybackNotificationController.buildNotification(context, state)
        assertNotNull("Notification should be built for active track", notification)

        notification?.let {
            assertEquals(NotificationCompat.VISIBILITY_PUBLIC, it.visibility)
            assertEquals(NotificationCompat.CATEGORY_TRANSPORT, it.category)
            assertEquals("Midnight Echoes", it.extras.getString(NotificationCompat.EXTRA_TITLE))
            assertTrue(it.extras.getString(NotificationCompat.EXTRA_TEXT)?.contains("Aria Nova") == true)

            // Should have Pause and Stop actions
            val actionTitles = it.actions.map { action -> action.title.toString() }
            assertTrue("Should contain Pause action", actionTitles.contains("Pause"))
            assertTrue("Should contain Stop action", actionTitles.contains("Stop"))
            assertEquals(R.drawable.ic_launcher_monochrome, it.smallIcon.resId)
        }
    }

    @Test
    fun update_cancelsAndDoesNotPostWhenOptInDisabled() {
        val track = MusicTrack(
            videoId = "vid-optin",
            title = "Quiet Harbor",
            artist = "Echo",
            thumbnailUrl = "https://example.com/harbor.jpg"
        )
        val state = MusicPlaybackState(
            activeTrack = track,
            isPlaying = true,
            activeEngine = PlaybackEngine.NATIVE_STREAM
        )
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        val shadowManager = org.robolectric.Shadows.shadowOf(notificationManager)

        val built = MusicPlaybackNotificationController.buildNotification(context, state)
        assertNotNull(built)
        notificationManager.notify(MusicPlaybackNotificationController.NOTIFICATION_ID, built!!)
        assertEquals(1, shadowManager.allNotifications.size)

        MusicPlaybackNotificationController.update(context, state, keepInBackground = false)
        assertTrue(
            "Opting out of background playback must cancel the playback notification",
            shadowManager.allNotifications.none { it.extras.getString(NotificationCompat.EXTRA_TITLE) == "Quiet Harbor" }
        )
    }

    @Test
    fun buildNotification_includesNextActionWhenQueueHasItems() {
        val currentTrack = MusicTrack(
            videoId = "vid-1",
            title = "Midnight Echoes",
            artist = "Aria Nova",
            thumbnailUrl = "https://example.com/thumb.jpg"
        )
        val queuedTrack = MusicTrack(
            videoId = "vid-2",
            title = "Neon Skyline",
            artist = "Solaris",
            thumbnailUrl = "https://example.com/thumb2.jpg"
        )

        MusicPlaybackManager.getInstance().enqueueSharedTrack(queuedTrack)

        val state = MusicPlaybackState(
            activeTrack = currentTrack,
            isPlaying = true,
            activeEngine = PlaybackEngine.NATIVE_STREAM
        )

        val notification = MusicPlaybackNotificationController.buildNotification(context, state)
        assertNotNull(notification)

        notification?.let {
            val actionTitles = it.actions.map { action -> action.title.toString() }
            assertTrue("Should contain Next action when queue is not empty", actionTitles.contains("Next"))
            assertTrue("Should contain Pause action", actionTitles.contains("Pause"))
            assertTrue("Should contain Stop action", actionTitles.contains("Stop"))
        }
    }
}

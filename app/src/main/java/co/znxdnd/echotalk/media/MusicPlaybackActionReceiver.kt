package co.znxdnd.echotalk.media

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Handles Play/Pause and Stop taps from the music playback notification.
 */
class MusicPlaybackActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val manager = MusicPlaybackManager.getInstance()
        when (intent.action) {
            MusicPlaybackNotificationController.ACTION_TOGGLE_PLAY_PAUSE -> {
                val state = manager.playbackState.value
                val track = state.activeTrack ?: return
                manager.toggleTrackPlayback(track)
            }
            MusicPlaybackNotificationController.ACTION_STOP -> {
                manager.stop(clearTrack = true)
                MediaPlaybackService.stop(context)
            }
            MusicPlaybackNotificationController.ACTION_NEXT -> {
                manager.advanceSharedQueue()
            }
        }
    }
}

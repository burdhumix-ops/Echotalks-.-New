package co.znxdnd.echotalk.media

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import co.znxdnd.echotalk.data.local.SettingsDataStore
import co.znxdnd.echotalk.utils.AppDispatchers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Handles Play/Pause, Next, Background toggle, and Stop taps from the music playback notification.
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
            MusicPlaybackNotificationController.ACTION_TOGGLE_BACKGROUND -> {
                val next = !manager.keepPlayingInBackground.value
                manager.setKeepPlayingInBackground(next)
                val appCtx = context.applicationContext
                val pendingResult = goAsync()
                CoroutineScope(SupervisorJob() + AppDispatchers.io).launch {
                    try {
                        runCatching {
                            SettingsDataStore.getInstance(appCtx).updateKeepMusicPlayingInBackground(next)
                        }
                    } finally {
                        runCatching { pendingResult.finish() }
                    }
                }
            }
            MusicPlaybackNotificationController.ACTION_STOP -> {
                manager.stop(clearTrack = true)
                EchoMediaService.stop(context)
                MediaPlaybackService.stop(context)
            }
            MusicPlaybackNotificationController.ACTION_NEXT -> {
                manager.advanceSharedQueue()
            }
        }
    }
}

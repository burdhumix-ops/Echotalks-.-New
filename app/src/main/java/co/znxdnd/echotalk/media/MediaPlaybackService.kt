package co.znxdnd.echotalk.media

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Foreground media playback service keeping active EchoTalk music playing cleanly
 * in the background with Play/Pause/Stop notification controls.
 */
class MediaPlaybackService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var stateObserverJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val manager = MusicPlaybackManager.getInstance()
        when (intent?.action) {
            ACTION_TOGGLE -> {
                val track = manager.playbackState.value.activeTrack
                if (track != null) manager.toggleTrackPlayback(track)
            }
            ACTION_NEXT -> {
                manager.advanceSharedQueue()
            }
            ACTION_STOP -> {
                manager.stop(clearTrack = true)
                stopForegroundCompat()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_SYNC -> {
                val state = manager.playbackState.value
                val keepEnabled = manager.keepPlayingInBackground.value
                if (!keepEnabled || state.activeTrack == null || state.activeEngine == PlaybackEngine.NONE) {
                    stopForegroundCompat()
                    stopSelf()
                    return START_NOT_STICKY
                }
                promoteOrUpdate(state)
            }
            else -> {
                val state = manager.playbackState.value
                val keepEnabled = manager.keepPlayingInBackground.value
                if (!keepEnabled || state.activeTrack == null || (!state.isPlaying && !state.isBuffering)) {
                    stopForegroundCompat()
                    stopSelf()
                    return START_NOT_STICKY
                }
                promoteOrUpdate(state)
            }
        }
        observePlaybackState()
        return START_NOT_STICKY
    }

    private fun observePlaybackState() {
        if (stateObserverJob?.isActive == true) return
        stateObserverJob = serviceScope.launch {
            MusicPlaybackManager.getInstance().playbackState.collectLatest { state ->
                val keepEnabled = MusicPlaybackManager.getInstance().keepPlayingInBackground.value
                val hasActiveTrack = state.activeTrack != null && state.activeEngine != PlaybackEngine.NONE
                if (!hasActiveTrack || !keepEnabled) {
                    stopForegroundCompat()
                    stopSelf()
                    return@collectLatest
                }
                promoteOrUpdate(state)
            }
        }
    }

    private fun promoteOrUpdate(state: MusicPlaybackState) {
        val notification = MusicPlaybackNotificationController.buildNotification(this, state) ?: return
        val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else {
            0
        }
        runCatching {
            if (state.isPlaying || state.isBuffering) {
                ServiceCompat.startForeground(
                    this,
                    MusicPlaybackNotificationController.NOTIFICATION_ID,
                    notification,
                    serviceType
                )
            } else {
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
                MusicPlaybackNotificationController.notifyBuilt(this, notification)
            }
        }
    }

    private fun stopForegroundCompat() {
        runCatching {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
        MusicPlaybackNotificationController.cancel(this)
    }

    override fun onDestroy() {
        stateObserverJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "co.znxdnd.echotalk.media.ACTION_START"
        const val ACTION_SYNC = "co.znxdnd.echotalk.media.ACTION_SYNC"
        const val ACTION_TOGGLE = "co.znxdnd.echotalk.media.ACTION_TOGGLE"
        const val ACTION_NEXT = "co.znxdnd.echotalk.media.ACTION_NEXT"
        const val ACTION_STOP = "co.znxdnd.echotalk.media.ACTION_STOP"

        fun sync(context: Context, state: MusicPlaybackState, keepInBackground: Boolean) {
            val shouldRun = state.activeTrack != null &&
                state.activeEngine != PlaybackEngine.NONE &&
                !state.isPreviewMode &&
                (state.isPlaying || state.isBuffering) &&
                keepInBackground
            val appCtx = context.applicationContext
            if (shouldRun) {
                runCatching {
                    val intent = Intent(appCtx, MediaPlaybackService::class.java).apply {
                        action = ACTION_SYNC
                    }
                    ContextCompat.startForegroundService(appCtx, intent)
                }
            } else if (state.activeTrack == null || state.activeEngine == PlaybackEngine.NONE) {
                stop(appCtx)
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.applicationContext.stopService(
                    Intent(context.applicationContext, MediaPlaybackService::class.java)
                )
            }
        }
    }
}

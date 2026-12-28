package co.znxdnd.echotalk.media

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import co.znxdnd.echotalk.MainActivity

/**
 * Media3 [MediaSessionService] providing background playback and lock-screen
 * controls backed by the single player owned by [MusicPlaybackManager].
 *
 * Online-only / embedded web tracks are intentionally excluded from background
 * execution and pause when EchoTalk leaves the foreground.
 */
class EchoMediaService : MediaSessionService() {

    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val manager = MusicPlaybackManager.getInstance()
        manager.attachContext(applicationContext)
        val player: Player = manager.sharedPlayer(applicationContext) ?: return

        val sessionActivityIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        mediaSession = MediaSession.Builder(this, player)
            .setId(SESSION_ID)
            .setSessionActivity(sessionActivityIntent)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val manager = MusicPlaybackManager.getInstance()
        when (intent?.action) {
            ACTION_STOP -> {
                manager.stop(clearTrack = true)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE -> {
                val track = manager.playbackState.value.activeTrack
                if (track != null) manager.toggleTrackPlayback(track)
            }
            ACTION_NEXT -> {
                manager.advanceSharedQueue()
            }
        }
        return super.onStartCommand(intent, flags, startId)
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val manager = MusicPlaybackManager.getInstance()
        val state = manager.playbackState.value
        val keepRunning = shouldRunBackgroundService(state, manager.keepPlayingInBackground.value)
        if (!keepRunning) {
            manager.pause(fromSync = false)
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        lastRunningSignature = ""
        mediaSession?.release()
        mediaSession = null
        super.onDestroy()
    }

    companion object {
        const val SESSION_ID = "echotalk_media_session"
        const val ACTION_STOP = "co.znxdnd.echotalk.media.SESSION_STOP"
        const val ACTION_TOGGLE = "co.znxdnd.echotalk.media.SESSION_TOGGLE"
        const val ACTION_NEXT = "co.znxdnd.echotalk.media.SESSION_NEXT"

        @Volatile
        private var lastRunningSignature: String = ""

        fun shouldRunBackgroundService(
            state: MusicPlaybackState,
            keepPlayingInBackground: Boolean
        ): Boolean {
            val track = state.activeTrack ?: return false
            if (!keepPlayingInBackground) return false
            if (state.isPreviewMode) return false
            if (track.isOnlineOnly) return false
            if (state.activeEngine == PlaybackEngine.YOUTUBE_IFRAME) return false
            if (state.activeEngine == PlaybackEngine.NONE) return false
            return state.isPlaying || state.isBuffering
        }

        fun sync(context: Context, state: MusicPlaybackState, keepInBackground: Boolean) {
            val appCtx = context.applicationContext
            if (shouldRunBackgroundService(state, keepInBackground)) {
                val track = state.activeTrack
                val signature = "${track?.videoId}|${state.activeEngine}|${state.isPlaying}|${state.isBuffering}"
                if (signature == lastRunningSignature) return
                lastRunningSignature = signature
                runCatching {
                    val intent = Intent(appCtx, EchoMediaService::class.java)
                    ContextCompat.startForegroundService(appCtx, intent)
                }.onFailure {
                    lastRunningSignature = ""
                }
            } else if (
                !keepInBackground ||
                state.activeTrack == null ||
                state.activeEngine == PlaybackEngine.NONE ||
                state.activeTrack.isOnlineOnly
            ) {
                stop(appCtx)
            } else {
                lastRunningSignature = ""
            }
        }

        fun stop(context: Context) {
            lastRunningSignature = ""
            runCatching {
                context.applicationContext.stopService(
                    Intent(context.applicationContext, EchoMediaService::class.java)
                )
            }
        }
    }
}

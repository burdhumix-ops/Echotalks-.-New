package co.znxdnd.echotalk.media

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import co.znxdnd.echotalk.MainActivity
import co.znxdnd.echotalk.R

/**
 * Manages the ongoing lock-screen and notification-shade playback controls
 * for EchoTalk music playback without requiring extra media-session artifacts.
 */
object MusicPlaybackNotificationController {
    const val CHANNEL_ID = "echotalk_music_playback"
    const val NOTIFICATION_ID = 4401

    const val ACTION_TOGGLE_PLAY_PAUSE = "co.znxdnd.echotalk.ACTION_MUSIC_TOGGLE"
    const val ACTION_STOP = "co.znxdnd.echotalk.ACTION_MUSIC_STOP"
    const val ACTION_NEXT = "co.znxdnd.echotalk.ACTION_MUSIC_NEXT"
    const val ACTION_TOGGLE_BACKGROUND = "co.znxdnd.echotalk.ACTION_MUSIC_TOGGLE_BG"

    @Volatile
    private var lastSignature: String = ""

    @Volatile
    private var cachedLargeIcon: android.graphics.Bitmap? = null

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Music Playback",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Lock screen and shade controls for EchoTalk music playback."
            setShowBadge(false)
            lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(channel)
    }

    fun buildNotification(
        context: Context,
        state: MusicPlaybackState,
        keepInBackground: Boolean = MusicPlaybackManager.getInstance().keepPlayingInBackground.value
    ): android.app.Notification? {
        val track = state.activeTrack ?: return null
        if (state.activeEngine == PlaybackEngine.NONE) return null
        ensureChannel(context)
        val contentIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleIntent = PendingIntent.getBroadcast(
            context,
            1,
            Intent(context, MusicPlaybackActionReceiver::class.java).apply {
                action = ACTION_TOGGLE_PLAY_PAUSE
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getBroadcast(
            context,
            2,
            Intent(context, MusicPlaybackActionReceiver::class.java).apply {
                action = ACTION_STOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val nextIntent = PendingIntent.getBroadcast(
            context,
            3,
            Intent(context, MusicPlaybackActionReceiver::class.java).apply {
                action = ACTION_NEXT
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val subtitle = when {
            state.isBuffering -> "Buffering • ${track.artist}"
            track.isOnlineOnly -> "${track.artist} • Online only"
            else -> track.artist
        }
        val playPauseIcon = if (state.isPlaying) {
            android.R.drawable.ic_media_pause
        } else {
            android.R.drawable.ic_media_play
        }
        val playPauseLabel = if (state.isPlaying) "Pause" else "Play"

        val hasNext = MusicPlaybackManager.getInstance().listenTogetherState.value.sharedQueue.isNotEmpty()

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(track.title)
            .setContentText(subtitle)
            .setContentIntent(contentIntent)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setOngoing(state.isPlaying || state.isBuffering)
            .setAutoCancel(false)
            .addAction(playPauseIcon, playPauseLabel, toggleIntent)

        if (hasNext) {
            builder.addAction(android.R.drawable.ic_media_next, "Next", nextIntent)
        }
        if (!track.isOnlineOnly) {
            val bgIntent = PendingIntent.getBroadcast(
                context,
                4,
                Intent(context, MusicPlaybackActionReceiver::class.java).apply {
                    action = ACTION_TOGGLE_BACKGROUND
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val bgIcon = if (keepInBackground) R.drawable.ic_bg_play_on else R.drawable.ic_bg_play_off
            builder.addAction(bgIcon, "", bgIntent)
        }
        builder.addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)

        val albumArtBitmap = cachedLargeIcon ?: runCatching {
            android.graphics.BitmapFactory.decodeResource(context.resources, R.mipmap.ic_launcher)
        }.getOrNull()?.also { cachedLargeIcon = it }
        if (albumArtBitmap != null) {
            builder.setLargeIcon(albumArtBitmap)
        }

        return builder.build()
    }

    fun notifyBuilt(context: Context, notification: android.app.Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = runCatching {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
            }.getOrDefault(false)
            if (!granted) return
        }
        val compat = NotificationManagerCompat.from(context)
        if (!runCatching { compat.areNotificationsEnabled() }.getOrDefault(true)) return
        runCatching {
            compat.notify(NOTIFICATION_ID, notification)
        }
    }

    fun update(
        context: Context,
        state: MusicPlaybackState,
        keepInBackground: Boolean = MusicPlaybackManager.getInstance().keepPlayingInBackground.value
    ) {
        val track = state.activeTrack
        if (!keepInBackground || track == null || state.activeEngine == PlaybackEngine.NONE) {
            cancel(context)
            return
        }
        val queueCount = MusicPlaybackManager.getInstance().listenTogetherState.value.sharedQueue.size
        val signature = "${track.videoId}|${track.title}|${track.artist}|${state.isPlaying}|${state.isBuffering}|${track.sourcePlatform}|$queueCount|$keepInBackground"
        if (signature == lastSignature) return

        val notification = buildNotification(context, state, keepInBackground) ?: return
        lastSignature = signature
        notifyBuilt(context, notification)
    }

    fun cancel(context: Context) {
        lastSignature = ""
        runCatching {
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
        }
    }

    /**
     * Releases the cached notification artwork bitmap under system memory pressure
     * without interrupting active playback notifications.
     */
    fun clearCachedLargeIcon() {
        cachedLargeIcon = null
    }

    internal fun resetForTests() {
        lastSignature = ""
        cachedLargeIcon = null
    }
}

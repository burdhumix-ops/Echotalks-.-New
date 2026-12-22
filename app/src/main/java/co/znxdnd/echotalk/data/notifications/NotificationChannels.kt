package co.znxdnd.echotalk.data.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build

/**
 * Creates the five notification channels once at app start.
 * Keeps existing message and call channel IDs unchanged and never deletes existing channels.
 */
object NotificationChannels {

    fun createAll(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return

        val messagesSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val messageAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val callRingtone = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        val callAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val channels = listOf(
            NotificationChannel(
                NotificationRules.CHANNEL_MESSAGES,
                "EchoTalk Chat Messages",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Real-time push notifications for incoming chat messages and message requests"
                setSound(messagesSound, messageAttrs)
                setShowBadge(true)
            },
            NotificationChannel(
                NotificationRules.CHANNEL_CALLS,
                "EchoTalks Voice & Video Calls",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Incoming and missed 1-to-1 voice and video call alerts"
                setSound(callRingtone, callAttrs)
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 400, 250, 400)
                setShowBadge(true)
            },
            NotificationChannel(
                NotificationRules.CHANNEL_ROOMS,
                "EchoTalks Live Audio Rooms",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Real-time alerts and invites for Live Audio Rooms"
                setSound(messagesSound, messageAttrs)
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 200, 100, 200)
                setShowBadge(true)
            },
            NotificationChannel(
                NotificationRules.CHANNEL_VERIFICATION,
                "Verification Updates",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Updates about your blue tick verification"
                setSound(null, null)
                setShowBadge(true)
            },
            NotificationChannel(
                NotificationRules.CHANNEL_SOCIAL,
                "Social & Community",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Friend updates, forums, letters, and communities"
                setSound(null, null)
                setShowBadge(false)
            },
            NotificationChannel(
                NotificationRules.CHANNEL_SYSTEM,
                "Announcements",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Service updates and announcements"
                setSound(null, null)
                setShowBadge(false)
            }
        )

        manager.createNotificationChannels(channels)
    }
}

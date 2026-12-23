package co.znxdnd.echotalk.fcm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import co.znxdnd.echotalk.BuildConfig
import co.znxdnd.echotalk.MainActivity
import co.znxdnd.echotalk.R
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.launch

/**
 * EchoTalkFirebaseMessagingService: Handles Firebase Cloud Messaging (FCM) events
 * for incoming chat messages and token refreshes.
 */
class EchoTalkFirebaseMessagingService : FirebaseMessagingService() {

    companion object {
        const val TAG = "EchoTalkFCM"
        const val CHANNEL_ID = "echotalk_messages_channel"
        const val CHANNEL_NAME = "EchoTalk Chat Messages"
        const val CHANNEL_DESCRIPTION = "Real-time push notifications for incoming chat messages and 1v1 challenges"
        const val CHANNEL_CALLS_ID = "echotalk_calls_channel"
        const val CHANNEL_CALLS_NAME = "EchoTalks Voice & Video Calls"
        const val CHANNEL_CALLS_DESCRIPTION = "Incoming and missed 1-to-1 voice and video call alerts"
        const val CHANNEL_ROOMS_ID = "echotalk_rooms_channel"
        const val CHANNEL_ROOMS_NAME = "EchoTalks Live Audio Rooms"
        const val CHANNEL_ROOMS_DESCRIPTION = "Real-time alerts and invites for Live Audio Rooms"
        const val GROUP_KEY_MESSAGES = "co.znxdnd.echotalk.GROUP_MESSAGES"

        fun stableNotificationId(key: String): Int =
            (key.hashCode() and 0x7FFFFFFF).coerceAtLeast(1)

        fun createNotificationChannel(context: Context) {
            co.znxdnd.echotalk.data.notifications.NotificationChannels.createAll(context)
        }

        fun showNotification(
            context: Context,
            title: String,
            message: String,
            senderId: String? = null,
            roomId: String? = null,
            silent: Boolean = false
        ) {
            createNotificationChannel(context)
            val prefs = EchoTalkRepository.getInstance().settings.value

            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                if (!senderId.isNullOrBlank() && senderId != "u-unknown") {
                    putExtra("ACTIVE_PARTNER_ID", senderId)
                }
                if (!roomId.isNullOrBlank()) {
                    putExtra("ROOM_ID", roomId)
                }
            }

            val idSeed = when {
                !roomId.isNullOrBlank() -> "room_$roomId"
                !senderId.isNullOrBlank() && senderId != "u-unknown" -> "dm_$senderId"
                else -> "msg_$title"
            }
            val notificationId = stableNotificationId(idSeed)

            val pendingIntent = PendingIntent.getActivity(
                context,
                notificationId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher_monochrome)
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setGroup(GROUP_KEY_MESSAGES)
                .setPriority(if (silent) NotificationCompat.PRIORITY_LOW else NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)

            if (silent || (!prefs.notificationSound && !prefs.notificationVibration)) {
                builder.setSilent(true)
            } else if (prefs.notificationVibration) {
                builder.setVibrate(longArrayOf(0, 150, 100, 200))
            }

            val isDirectMessage = roomId.isNullOrBlank() && !senderId.isNullOrBlank() && senderId != "u-unknown"
            val quickReplyEnabled = co.znxdnd.echotalk.data.experience.ExperienceFeatureRules.isEnabled(
                co.znxdnd.echotalk.data.experience.ExperienceSettingsRepository.getInstance(context).toggles.value,
                co.znxdnd.echotalk.data.experience.ExperienceToggleKeys.QUICK_REPLY_NOTIFICATIONS
            )
            val keyguardManager = context.getSystemService(Context.KEYGUARD_SERVICE) as? android.app.KeyguardManager
            val isUnlocked = keyguardManager?.isKeyguardLocked == false

            if (isDirectMessage && quickReplyEnabled && isUnlocked) {
                val remoteInput = androidx.core.app.RemoteInput.Builder(QuickReplyReceiver.KEY_REPLY_TEXT)
                    .setLabel("Reply")
                    .build()
                val replyIntent = Intent(context, QuickReplyReceiver::class.java).apply {
                    action = QuickReplyReceiver.ACTION_QUICK_REPLY
                    putExtra(QuickReplyReceiver.EXTRA_SENDER_ID, senderId)
                    putExtra(QuickReplyReceiver.EXTRA_NOTIFICATION_ID, notificationId)
                }
                val replyFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                } else {
                    PendingIntent.FLAG_UPDATE_CURRENT
                }
                val replyPendingIntent = PendingIntent.getBroadcast(
                    context,
                    notificationId,
                    replyIntent,
                    replyFlags
                )
                val replyAction = androidx.core.app.NotificationCompat.Action.Builder(
                    android.R.drawable.ic_menu_send,
                    "Reply",
                    replyPendingIntent
                )
                    .addRemoteInput(remoteInput)
                    .setAllowGeneratedReplies(false)
                    .build()
                builder.addAction(replyAction)
                builder.setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            }

            val notificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            try {
                notificationManager?.notify(notificationId, builder.build())
                if (BuildConfig.DEBUG) {
                    Log.d(TAG, "Notification posted (id=$notificationId)")
                }
            } catch (e: SecurityException) {
                Log.w(TAG, "Notification skipped (POST_NOTIFICATIONS permission not granted): ${e.message}")
            } catch (e: Exception) {
                Log.w(TAG, "Notification display fallback: ${e.message}")
            }
        }

        fun showIncomingCallNotification(
            context: Context,
            title: String,
            message: String,
            callId: String,
            callType: String,
            callerId: String?,
            callerName: String?
        ) {
            createNotificationChannel(context)
            val prefs = EchoTalkRepository.getInstance().settings.value

            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra("CALL_ID", callId)
                putExtra("CALL_TYPE", callType)
                putExtra("CALLER_ID", callerId)
                putExtra("CALLER_NAME", callerName)
                putExtra("ACTIVE_PARTNER_ID", callerId)
            }

            val pendingIntent = PendingIntent.getActivity(
                context,
                callId.hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val builder = NotificationCompat.Builder(context, CHANNEL_CALLS_ID)
                .setSmallIcon(R.drawable.ic_launcher_monochrome)
                .setContentTitle(title)
                .setContentText(message)
                .setCategory(NotificationCompat.CATEGORY_CALL)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)

            if (!prefs.notificationSound && !prefs.notificationVibration) {
                builder.setSilent(true)
            } else if (prefs.notificationVibration) {
                builder.setVibrate(longArrayOf(0, 400, 250, 400))
            }

            val notificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            try {
                notificationManager?.notify(callId.hashCode(), builder.build())
            } catch (e: SecurityException) {
                Log.w(TAG, "Call notification skipped (POST_NOTIFICATIONS not granted): ${e.message}")
            } catch (e: Exception) {
                Log.w(TAG, "Call notification fallback: ${e.message}")
            }
        }

        fun showRoomInviteNotification(
            context: Context,
            title: String,
            message: String,
            roomId: String,
            senderId: String? = null,
            roomTitle: String = "Live Audio Room",
            silent: Boolean = false
        ) {
            createNotificationChannel(context)
            val prefs = EchoTalkRepository.getInstance().settings.value
            if (!prefs.notifyRoomInvitations || !prefs.allowRoomInvitations) {
                return
            }

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra("ROOM_ID", roomId)
                putExtra("ACTIVE_ROOM_TITLE", roomTitle)
                if (!senderId.isNullOrBlank() && senderId != "u-unknown") {
                    putExtra("ROOM_INVITE_SENDER_ID", senderId)
                }
            }

            val notificationId = ("room_invite_$roomId".hashCode() and 0x7FFFFFFF)

            val pendingIntent = PendingIntent.getActivity(
                context,
                notificationId,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val joinIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra("ROOM_ID", roomId)
                putExtra("AUTO_JOIN_ROOM", true)
            }
            val joinPendingIntent = PendingIntent.getActivity(
                context,
                notificationId + 1,
                joinIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val joinAction = NotificationCompat.Action.Builder(
                android.R.drawable.ic_menu_today,
                "Join Room",
                joinPendingIntent
            ).build()

            val builder = NotificationCompat.Builder(context, CHANNEL_ROOMS_ID)
                .setSmallIcon(R.drawable.ic_launcher_monochrome)
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                .setPriority(if (silent) NotificationCompat.PRIORITY_LOW else NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_SOCIAL)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .addAction(joinAction)

            if (silent || (!prefs.notificationSound && !prefs.notificationVibration)) {
                builder.setSilent(true)
            } else if (prefs.notificationVibration) {
                builder.setVibrate(longArrayOf(0, 200, 100, 200))
            }

            val notificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            try {
                notificationManager?.notify(notificationId, builder.build())
                if (BuildConfig.DEBUG) {
                    Log.d(TAG, "Room invite notification posted (id=$notificationId, roomId=$roomId)")
                }
            } catch (e: SecurityException) {
                Log.w(TAG, "Room notification skipped (POST_NOTIFICATIONS not granted): ${e.message}")
            } catch (e: Exception) {
                Log.w(TAG, "Room notification display fallback: ${e.message}")
            }
        }
    }

    @Deprecated("Overrides deprecated FirebaseMessagingService.onNewToken")
    override fun onNewToken(token: String) {
        @Suppress("DEPRECATION")
        super.onNewToken(token)
        Log.i(TAG, "New FCM Registration Token received (len=${token.length})")
        FcmNotificationManager.onTokenRefreshed(token)
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        if (BuildConfig.DEBUG) {
            Log.d(TAG, "FCM Message received")
        }

        val prefs = EchoTalkRepository.getInstance().settings.value
        val notificationType = remoteMessage.data["notification_type"] ?: ""
        val callId = remoteMessage.data["call_id"]
        val callType = remoteMessage.data["call_type"] ?: "audio"
        val roomId = remoteMessage.data["room_id"]

        val title = remoteMessage.notification?.title
            ?: remoteMessage.data["title"]
            ?: remoteMessage.data["sender_name"]
            ?: "New Message on EchoTalk"

        val body = remoteMessage.notification?.body
            ?: remoteMessage.data["body"]
            ?: remoteMessage.data["text"]
            ?: "You have a new message waiting."

        val senderId = remoteMessage.data["sender_id"] ?: "u-unknown"
        val senderName = remoteMessage.data["sender_name"] ?: title

        val isBlockedSender = senderId != "u-unknown" && prefs.blockedUsers.contains(senderId)

        if (notificationType == "incoming_call" && !callId.isNullOrBlank()) {
            if (isBlockedSender || !prefs.allowIncomingCalls || !prefs.notifyIncomingCalls) {
                return
            }
            co.znxdnd.echotalk.calling.CallController.initialize(applicationContext)
            co.znxdnd.echotalk.calling.CallController.getInstance().handleNotificationOrDeepLinkIntent(
                callId = callId,
                callTypeWire = callType,
                callerId = senderId.takeIf { it != "u-unknown" },
                callerName = senderName
            )
            showIncomingCallNotification(
                context = applicationContext,
                title = title,
                message = body,
                callId = callId,
                callType = callType,
                callerId = senderId.takeIf { it != "u-unknown" },
                callerName = senderName
            )
            return
        }

        if (notificationType == "missed_call") {
            if (isBlockedSender || !prefs.notifyMissedCalls) return
            if (prefs.notificationVibration) {
                co.znxdnd.echotalk.utils.EchoHapticManager.getInstance(applicationContext).performAlertReceived()
            }
            showIncomingCallNotification(
                context = applicationContext,
                title = title,
                message = body,
                callId = callId ?: "missed-${System.currentTimeMillis()}",
                callType = callType,
                callerId = senderId.takeIf { it != "u-unknown" },
                callerName = senderName
            )
            return
        }

        if (notificationType == "chess_challenge") {
            val repo = EchoTalkRepository.getInstance()
            val quietHours = NotificationPreferenceRepository.getInstance(applicationContext).quietHours.value
            val chessDecision = NotificationRelevanceManager.evaluate(
                category = NotificationRelevanceManager.classifyType(notificationType, roomId),
                senderId = senderId,
                roomId = roomId,
                activePartnerId = repo.activePartnerId.value,
                activeRoomId = repo.activeRoomId.value,
                settings = prefs,
                quietHours = quietHours
            )
            if (!chessDecision.shouldDeliver) return

            val challengeId = remoteMessage.data["challenge_id"]
            val challengeCode = remoteMessage.data["challenge_code"]
            val chessGameId = remoteMessage.data["chess_game_id"]
            val launchIntent = Intent(applicationContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                if (!challengeId.isNullOrBlank()) putExtra("CHESS_CHALLENGE_ID", challengeId)
                if (!challengeCode.isNullOrBlank()) putExtra("CHESS_CHALLENGE_CODE", challengeCode)
                if (!chessGameId.isNullOrBlank()) putExtra("CHESS_GAME_ID", chessGameId)
                putExtra("CHESS_OPPONENT_NAME", senderName)
            }
            createNotificationChannel(applicationContext)
            val notificationId = stableNotificationId("chess_${challengeId ?: challengeCode ?: senderName}")
            val pendingIntent = PendingIntent.getActivity(
                applicationContext,
                notificationId,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val builder = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher_monochrome)
                .setContentTitle(title.ifBlank { "Chess Challenge" })
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setCategory(NotificationCompat.CATEGORY_SOCIAL)
                .setPriority(if (chessDecision.silent) NotificationCompat.PRIORITY_LOW else NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
            if (chessDecision.silent || (!prefs.notificationSound && !prefs.notificationVibration)) {
                builder.setSilent(true)
            } else if (prefs.notificationVibration) {
                builder.setVibrate(longArrayOf(0, 120, 80, 160))
            }
            val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            try {
                nm?.notify(notificationId, builder.build())
            } catch (e: SecurityException) {
                Log.w(TAG, "Chess notification skipped (POST_NOTIFICATIONS not granted): ${e.message}")
            } catch (e: Exception) {
                Log.w(TAG, "Chess notification display fallback: ${e.message}")
            }
            return
        }

        val msgId = remoteMessage.data["message_id"] ?: "fcm-${System.currentTimeMillis()}"
        val chatMsg = co.znxdnd.echotalk.data.model.ChatMessage(
            id = msgId,
            sender = senderName,
            text = body,
            timestamp = "Just now",
            status = "delivered"
        )
        if (roomId.isNullOrBlank() && senderId.isNotBlank() && senderId != "u-unknown") {
            EchoTalkRepository.getInstance().cacheIncomingMessage(senderId, chatMsg)
        }

        val repo = EchoTalkRepository.getInstance()
        val quietHours = NotificationPreferenceRepository.getInstance(applicationContext).quietHours.value
        val category = NotificationRelevanceManager.classifyType(notificationType, roomId)
        val decision = NotificationRelevanceManager.evaluate(
            category = category,
            senderId = senderId,
            roomId = roomId,
            activePartnerId = repo.activePartnerId.value,
            activeRoomId = repo.activeRoomId.value,
            settings = prefs,
            quietHours = quietHours
        )
        if (!decision.shouldDeliver) {
            if (BuildConfig.DEBUG) {
                Log.d(TAG, "Notification suppressed: ${decision.suppressionReason}")
            }
            return
        }

        if (!decision.silent && prefs.notificationVibration) {
            co.znxdnd.echotalk.utils.EchoHapticManager.getInstance(applicationContext).performAlertReceived()
        }

        if (category == co.znxdnd.echotalk.data.experience.NotificationCategory.ROOM_INVITE ||
            notificationType in setOf("room_invite", "live_audio_invite", "live_room_invite", "audio_room_invite")
        ) {
            val targetRoomId = roomId ?: remoteMessage.data["target_room_id"] ?: ""
            if (targetRoomId.isNotBlank()) {
                val roomTitle = remoteMessage.data["room_title"]
                    ?: remoteMessage.data["room_name"]
                    ?: "Live Audio Room"
                showRoomInviteNotification(
                    context = applicationContext,
                    title = title.ifBlank { "Live Audio Room Invite" },
                    message = body,
                    roomId = targetRoomId,
                    senderId = senderId.takeIf { it != "u-unknown" },
                    roomTitle = roomTitle,
                    silent = decision.silent
                )
                return
            }
        }

        showNotification(applicationContext, title, body, senderId, roomId, silent = decision.silent)
    }
}

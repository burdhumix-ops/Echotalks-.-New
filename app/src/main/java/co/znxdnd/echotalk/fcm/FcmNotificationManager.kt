package co.znxdnd.echotalk.fcm

import android.content.Context
import android.util.Log
import co.znxdnd.echotalk.data.remote.SupabaseConfig
import co.znxdnd.echotalk.data.remote.SupabaseSocialRepository
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.utils.AppDispatchers
import co.znxdnd.echotalk.utils.ResilienceGuardian
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * FcmNotificationManager: Manages FCM registration, Supabase device_tokens sync,
 * and local notification previews.
 */
object FcmNotificationManager {

    private const val TAG = "FcmNotificationManager"
    private val ioScope = CoroutineScope(
        SupervisorJob() + AppDispatchers.io + ResilienceGuardian.safeScopeExceptionHandler(TAG)
    )
    private val _fcmToken = MutableStateFlow<String?>(null)
    val fcmToken: StateFlow<String?> = _fcmToken.asStateFlow()

    fun initialize(context: Context) {
        EchoTalkFirebaseMessagingService.createNotificationChannel(context)
        co.znxdnd.echotalk.calling.EchoCallForegroundService.createChannel(context)

        try {
            if (FirebaseApp.getApps(context.applicationContext).isEmpty()) {
                Log.w(TAG, "FirebaseMessaging skipped: FirebaseApp not initialized.")
                return
            }
            @Suppress("DEPRECATION")
            FirebaseMessaging.getInstance().token
                .addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        val token = task.result
                        if (!token.isNullOrBlank()) {
                            _fcmToken.value = token
                            EchoTalkRepository.getInstance().setFcmToken(token)
                            syncTokenToBackend(token)
                            Log.i(TAG, "FCM registration token initialized (len=${token.length})")
                        }
                    } else {
                        Log.w(TAG, "Fetching FCM registration token failed", task.exception)
                    }
                }
        } catch (t: Throwable) {
            Log.w(TAG, "FirebaseMessaging not initialized in current environment: ${t.message}")
        }
    }

    fun onTokenRefreshed(token: String) {
        if (token.isBlank()) return
        _fcmToken.value = token
        EchoTalkRepository.getInstance().setFcmToken(token)
        syncTokenToBackend(token)
    }

    fun syncCurrentTokenToBackend() {
        val token = _fcmToken.value ?: return
        if (token.isNotBlank() && !token.startsWith("fcm_token_")) {
            syncTokenToBackend(token)
        }
    }

    private fun syncTokenToBackend(token: String) {
        if (!SupabaseConfig.isConfigured) return
        ioScope.launch {
            SupabaseSocialRepository.getInstance().registerDeviceToken(token)
        }
    }

    /**
     * Sends a local notification to simulate an incoming push message.
     */
    fun simulateIncomingPush(
        context: Context,
        senderName: String,
        message: String,
        senderId: String? = null
    ) {
        simulateIncomingDirectMessage(context, senderName, message, senderId)
    }

    /**
     * Sends a local notification to simulate an incoming direct message.
     */
    fun simulateIncomingDirectMessage(
        context: Context,
        senderName: String,
        message: String,
        senderId: String? = null
    ) {
        EchoTalkFirebaseMessagingService.showNotification(
            context = context,
            title = "New message from $senderName",
            message = message,
            senderId = senderId
        )
    }

    /**
     * Sends a local notification to simulate an incoming Live Audio Room invite.
     */
    fun simulateIncomingRoomInvite(
        context: Context,
        senderName: String,
        roomTitle: String,
        roomId: String,
        senderId: String? = null
    ) {
        EchoTalkFirebaseMessagingService.showRoomInviteNotification(
            context = context,
            title = "Live Audio Room Invite from $senderName",
            message = "$senderName invited you to join the \"$roomTitle\" audio room",
            roomId = roomId,
            senderId = senderId,
            roomTitle = roomTitle
        )
    }
}

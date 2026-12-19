package co.znxdnd.echotalk.fcm

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.RemoteInput
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.data.repository.SessionMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Handles inline RemoteInput quick replies from unlocked DM notifications.
 * A reply is sent only when the app has a signed-in session. Otherwise the reply is not
 * sent and the notification stays visible. The notification is removed only after the
 * message has been accepted for sending.
 * Never logs message text, sender names, or user ids.
 */
class QuickReplyReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "QuickReplyReceiver"
        const val ACTION_QUICK_REPLY = "co.znxdnd.echotalk.ACTION_QUICK_REPLY"
        const val KEY_REPLY_TEXT = "key_echo_quick_reply"
        const val EXTRA_SENDER_ID = "extra_sender_id"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_QUICK_REPLY) return
        val replyText = RemoteInput.getResultsFromIntent(intent)
            ?.getCharSequence(KEY_REPLY_TEXT)
            ?.toString()
            ?.trim()
            .orEmpty()
        val recipientId = intent.getStringExtra(EXTRA_SENDER_ID).orEmpty()
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)

        if (replyText.isBlank() || recipientId.isBlank() || recipientId == "u-unknown") {
            return
        }

        val appContext = context.applicationContext
        val pendingResult = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            try {
                val repo = EchoTalkRepository.getInstance()
                if (repo.sessionMode.value != SessionMode.AUTHENTICATED) {
                    Log.w(TAG, "Quick reply skipped: no signed-in session")
                    return@launch
                }
                val (sent, _) = repo.sendDM(recipientId = recipientId, text = replyText)
                if (sent) {
                    if (notificationId >= 0) {
                        val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                        nm?.cancel(notificationId)
                    }
                } else {
                    Log.w(TAG, "Quick reply was not accepted for sending")
                }
            } catch (e: Exception) {
                Log.w(TAG, "Quick reply failed: ${e.javaClass.simpleName}")
            } finally {
                pendingResult.finish()
            }
        }
    }
}

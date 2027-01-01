package co.znxdnd.echotalk.fcm

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.RemoteInput
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.utils.AppDispatchers
import co.znxdnd.echotalk.utils.ResilienceGuardian
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Handles inline RemoteInput quick replies from unlocked DM notifications.
 * Sends via the existing EchoTalkRepository.sendDM path so messages record normally.
 * Never logs message text, sender names, or user ids.
 */
class QuickReplyReceiver : BroadcastReceiver() {

    companion object {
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

        if (replyText.isBlank() || recipientId.isBlank() || recipientId == "u-unknown") return

        val pendingResult = goAsync()
        val scope = CoroutineScope(
            SupervisorJob() + AppDispatchers.io + ResilienceGuardian.safeScopeExceptionHandler("QuickReplyReceiver")
        )
        scope.launch {
            try {
                withTimeoutOrNull(8_500L) {
                    EchoTalkRepository.getInstance().sendDM(
                        recipientId = recipientId,
                        text = replyText
                    )
                    if (notificationId >= 0) {
                        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                        nm?.cancel(notificationId)
                    }
                }
            } finally {
                runCatching { pendingResult.finish() }
            }
        }
    }
}

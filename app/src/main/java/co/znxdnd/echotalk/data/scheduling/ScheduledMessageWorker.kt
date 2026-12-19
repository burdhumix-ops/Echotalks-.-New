package co.znxdnd.echotalk.data.scheduling

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import co.znxdnd.echotalk.data.remote.SupabaseMappers
import co.znxdnd.echotalk.data.remote.SupabaseSocialRepository

class ScheduledMessageWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    companion object {
        const val KEY_ENTRY_ID = "scheduled_entry_id"
    }

    override suspend fun doWork(): Result {
        val entryId = inputData.getString(KEY_ENTRY_ID) ?: return Result.success()
        SupabaseClientProvider.initContext(applicationContext)
        val store = ScheduledMessageStore.getInstance(applicationContext)
        val entry = store.getById(entryId) ?: return Result.success()

        val nowMs = System.currentTimeMillis()
        val msg = ChatMessage(
            id = entry.id,
            sender = entry.senderName.ifBlank { "Member" },
            text = entry.text,
            timestamp = SupabaseMappers.formatDisplayTime(null),
            status = "sending",
            timestampMillis = nowMs,
            expiresAtMillis = nowMs + 24L * 60L * 60L * 1000L,
            clientMsgId = entry.id
        )

        val sendResult = SupabaseSocialRepository.getInstance().sendDirectMessage(
            partnerId = entry.conversationId,
            senderName = entry.senderName.ifBlank { "Member" },
            message = msg,
            clientMsgId = entry.id
        )

        return if (sendResult.isSuccess) {
            store.remove(entry.id)
            Result.success()
        } else {
            // Retry once after 10 minutes on first failure; afterward keep in "Couldn't send" list.
            val shouldScheduleRetryOnce = entry.retryCount == 0
            store.markFailedAndMaybeRetry(entry.id, scheduleRetry = shouldScheduleRetryOnce)
            Result.success()
        }
    }
}

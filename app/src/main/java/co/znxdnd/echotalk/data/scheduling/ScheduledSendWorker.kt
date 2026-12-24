package co.znxdnd.echotalk.data.scheduling

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import java.util.concurrent.TimeUnit

class ScheduledSendWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val id = inputData.getString(KEY_ID) ?: return Result.failure()
        val store = ScheduledMessageStore.getInstance(applicationContext)
        val item = store.getById(id) ?: return Result.success()
        val (sent, _) = EchoTalkRepository.getInstance().sendDM(
            recipientId = item.conversationId,
            text = item.text
        )
        return when {
            sent -> {
                store.remove(id)
                Result.success()
            }
            runAttemptCount < 2 -> Result.retry()
            else -> {
                store.markFailedAndMaybeRetry(id, scheduleRetry = false)
                Result.failure()
            }
        }
    }

    companion object {
        const val KEY_ID = "scheduled_id"

        fun enqueue(context: Context, id: String, sendAtMillis: Long) {
            val delay = (sendAtMillis - System.currentTimeMillis()).coerceAtLeast(0L)
            val request = OneTimeWorkRequestBuilder<ScheduledSendWorker>()
                .setInputData(workDataOf(KEY_ID to id))
                .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniqueWork("scheduled_$id", ExistingWorkPolicy.REPLACE, request)
        }
    }
}

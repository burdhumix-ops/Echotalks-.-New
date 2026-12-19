package co.znxdnd.echotalk.data.notifications

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import co.znxdnd.echotalk.MainActivity
import co.znxdnd.echotalk.R
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class NotificationDailySummaryWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val repo = NotificationRepository.getInstance()
        val localSettings = NotificationLocalSettings.getInstance(applicationContext)
        val prefs = repo.getPreferences().getOrNull() ?: repo.preferences.value

        if (!prefs.digestEnabled) {
            cancel(applicationContext)
            return Result.success()
        }

        val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        if (localSettings.getLastDailySummaryDay() == todayKey) {
            scheduleNext(applicationContext, enabled = true, digestTimeMinutes = prefs.digestTime)
            return Result.success()
        }

        val unread = repo.unreadTotal().getOrNull() ?: 0
        if (unread > 0 && NotificationPermission.getInstance(applicationContext).isPermissionGranted()) {
            NotificationChannels.createAll(applicationContext)
            val intent = Intent(applicationContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra("OPEN_NOTIFICATION_CENTER", true)
            }
            val pendingIntent = PendingIntent.getActivity(
                applicationContext,
                SUMMARY_NOTIFICATION_ID,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val summaryText = if (unread == 1) {
                "You have 1 unread update waiting in Notifications."
            } else {
                "You have $unread unread updates waiting in Notifications."
            }
            val notification = NotificationCompat.Builder(applicationContext, NotificationRules.CHANNEL_SOCIAL)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("Daily notification summary")
                .setContentText(summaryText)
                .setSilent(true)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()

            val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            runCatching {
                manager?.notify(SUMMARY_NOTIFICATION_ID, notification)
                localSettings.setLastDailySummaryDay(todayKey)
            }
        }

        scheduleNext(applicationContext, enabled = true, digestTimeMinutes = prefs.digestTime)
        return Result.success()
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "echotalk_daily_notification_summary"
        private const val SUMMARY_NOTIFICATION_ID = 48120

        fun scheduleNext(
            context: Context,
            enabled: Boolean,
            digestTimeMinutes: Int
        ) {
            val workManager = runCatching { WorkManager.getInstance(context.applicationContext) }.getOrNull()
                ?: return
            if (!enabled) {
                workManager.cancelUniqueWork(UNIQUE_WORK_NAME)
                return
            }

            val safeMinutes = digestTimeMinutes.coerceIn(0, 1439)
            val nowCal = Calendar.getInstance()
            val targetCal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, safeMinutes / 60)
                set(Calendar.MINUTE, safeMinutes % 60)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (timeInMillis <= nowCal.timeInMillis) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }
            val delayMs = (targetCal.timeInMillis - nowCal.timeInMillis).coerceAtLeast(60_000L)

            val request = OneTimeWorkRequestBuilder<NotificationDailySummaryWorker>()
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .build()
            workManager.enqueueUniqueWork(
                UNIQUE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }

        fun cancel(context: Context) {
            runCatching {
                WorkManager.getInstance(context.applicationContext).cancelUniqueWork(UNIQUE_WORK_NAME)
            }
        }
    }
}

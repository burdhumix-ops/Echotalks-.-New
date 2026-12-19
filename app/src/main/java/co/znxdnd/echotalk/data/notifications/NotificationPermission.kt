package co.znxdnd.echotalk.data.notifications

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class NotificationPermission private constructor(
    private val appContext: Context
) {

    companion object {
        const val MAX_PERMISSION_ASKS = 2

        @Volatile
        private var instance: NotificationPermission? = null

        fun getInstance(context: Context): NotificationPermission =
            instance ?: synchronized(this) {
                instance ?: NotificationPermission(context.applicationContext).also { instance = it }
            }
    }

    private val localSettings = NotificationLocalSettings.getInstance(appContext)

    private val _showRationalePrompt = MutableStateFlow(false)
    val showRationalePrompt: StateFlow<Boolean> = _showRationalePrompt.asStateFlow()

    fun isPermissionGranted(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasReachedMaxRefusals(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        return !isPermissionGranted() && localSettings.getPermissionAskCount() >= MAX_PERMISSION_ASKS
    }

    fun canPromptAgain(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        if (isPermissionGranted()) return false
        return localSettings.getPermissionAskCount() < MAX_PERMISSION_ASKS
    }

    fun onFirstMessageSent() {
        if (localSettings.hasSentFirstMessage()) return
        localSettings.markFirstMessageSent()
        if (canPromptAgain()) {
            _showRationalePrompt.value = true
        }
    }

    fun onNotificationCenterOpened() {
        val firstTime = !localSettings.hasOpenedCenter()
        localSettings.markCenterOpened()
        if (firstTime && canPromptAgain()) {
            _showRationalePrompt.value = true
        }
    }

    fun dismissRationale() {
        _showRationalePrompt.value = false
    }

    fun recordAskAndDismissRationale() {
        val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        localSettings.recordPermissionAsk(todayKey)
        _showRationalePrompt.value = false
    }

    fun recordRefusalOnDismiss() {
        val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        localSettings.recordPermissionAsk(todayKey)
        _showRationalePrompt.value = false
    }

    fun openSystemNotificationSettings(context: Context = appContext) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }
}

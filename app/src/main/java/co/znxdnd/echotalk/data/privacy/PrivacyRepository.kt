package co.znxdnd.echotalk.data.privacy

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import co.znxdnd.echotalk.utils.ResilienceGuardian
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import java.io.File
import java.time.LocalDate

object ExportKeys {
    val REQUIRED_TOP_LEVEL_KEYS: Set<String> = setOf(
        "generated_at",
        "profile",
        "notification_preferences",
        "friends",
        "forum_topics",
        "forum_replies",
        "moments",
        "letters_sent",
        "direct_messages_sent",
        "collections",
        "albums",
        "profile_answers",
        "profile_languages",
        "feedback",
        "reports",
        "verification"
    )

    fun hasAllRequiredKeys(jsonText: String): Boolean {
        val obj = runCatching {
            SupabaseClientProvider.json.parseToJsonElement(jsonText) as? JsonObject
        }.getOrNull() ?: return false
        return REQUIRED_TOP_LEVEL_KEYS.all { it in obj.keys }
    }

    fun hasExactRequiredKeys(jsonText: String): Boolean {
        val obj = runCatching {
            SupabaseClientProvider.json.parseToJsonElement(jsonText) as? JsonObject
        }.getOrNull() ?: return false
        return obj.keys == REQUIRED_TOP_LEVEL_KEYS
    }
}

class PrivacyRepository private constructor() {

    companion object {
        const val EXPORTS_DIR_NAME = "exports"

        @Volatile
        private var instance: PrivacyRepository? = null

        fun getInstance(): PrivacyRepository =
            instance ?: synchronized(this) {
                instance ?: PrivacyRepository().also { instance = it }
            }
    }

    private fun currentUid(): String? =
        runCatching { SupabaseClientProvider.getClientOrNull()?.auth?.currentUserOrNull()?.id }.getOrNull()

    suspend fun exportMyData(): Result<String> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))

        ResilienceGuardian.executeSupabaseCall("myDataExport", maxTransientRetries = 0) {
            val raw = client.postgrest.rpc(function = "my_data_export").data
            if (raw.isBlank()) {
                throw IllegalStateException("Export returned empty data.")
            }
            raw
        }
    }

    fun writeExportToCache(context: Context, jsonText: String): File {
        val dir = File(context.applicationContext.cacheDir, EXPORTS_DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        val dateStr = LocalDate.now().toString()
        val file = File(dir, "echotalk-export-$dateStr.json")
        file.writeText(jsonText, Charsets.UTF_8)
        return file
    }

    fun buildShareIntent(context: Context, exportFile: File): Intent {
        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, exportFile)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(sendIntent, "Save or share your data")
    }

    fun cleanupExportsDir(context: Context) {
        val dir = File(context.applicationContext.cacheDir, EXPORTS_DIR_NAME)
        if (dir.exists()) {
            dir.listFiles()?.forEach { file ->
                runCatching { if (file.isFile) file.delete() }
            }
        }
    }
}

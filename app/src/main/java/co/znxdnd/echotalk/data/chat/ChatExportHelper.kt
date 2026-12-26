package co.znxdnd.echotalk.data.chat

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import co.znxdnd.echotalk.data.model.ChatMessage
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class ExportedMessageItem(
    val id: String,
    val sender: String,
    val text: String,
    val timestampMillis: Long,
    val mediaUrl: String? = null,
    val editedAt: String? = null
)

@Serializable
data class ExportedChatPayload(
    val conversationId: String,
    val exportedAtMillis: Long,
    val messages: List<ExportedMessageItem>
)

object ChatExportHelper {
    private const val EXPORT_DIR = "chat_exports"
    private val exportJson = Json { prettyPrint = true }

    fun buildJson(
        conversationId: String,
        messages: List<ChatMessage>,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val payload = ExportedChatPayload(
            conversationId = conversationId,
            exportedAtMillis = nowMillis,
            messages = messages.map {
                ExportedMessageItem(
                    id = it.id,
                    sender = it.sender,
                    text = it.text,
                    timestampMillis = it.timestampMillis,
                    mediaUrl = it.mediaUrl,
                    editedAt = it.editedAt
                )
            }
        )
        return exportJson.encodeToString(payload)
    }

    fun writeToCache(context: Context, conversationId: String, messages: List<ChatMessage>): File {
        val dir = File(context.applicationContext.cacheDir, EXPORT_DIR)
        if (!dir.exists()) dir.mkdirs()
        val safeId = conversationId.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(32)
        val file = File(dir, "chat-export-$safeId.json")
        file.writeText(buildJson(conversationId, messages), Charsets.UTF_8)
        return file
    }

    fun createShareIntent(context: Context, file: File): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return Intent.createChooser(
            Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            },
            "Export chat"
        )
    }

    fun deleteExport(file: File): Boolean =
        runCatching { if (file.exists()) file.delete() else true }.getOrDefault(false)
}

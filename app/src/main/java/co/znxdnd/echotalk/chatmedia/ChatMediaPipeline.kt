package co.znxdnd.echotalk.chatmedia

import android.util.Base64
import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import co.znxdnd.echotalk.data.remote.SupabaseConfig
import co.znxdnd.echotalk.utils.AppDispatchers
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.functions.functions
import io.github.jan.supabase.storage.storage
import io.ktor.client.statement.bodyAsText
import java.util.UUID
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

enum class ChatMediaKind { IMAGE, DOODLE, VIDEO, AUDIO }

data class PreparedFile(
    val bytes: ByteArray,
    val mime: String,
    val extension: String
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PreparedFile) return false
        return mime == other.mime && extension == other.extension && bytes.contentEquals(other.bytes)
    }

    override fun hashCode(): Int {
        var result = bytes.contentHashCode()
        result = 31 * result + mime.hashCode()
        result = 31 * result + extension.hashCode()
        return result
    }
}

@Serializable
data class IntakeResult(
    val decision: String,
    val blocked: Boolean = false,
    val blurred: Boolean = false,
    @SerialName("media_url") val mediaUrl: String? = null
)

data class SentMedia(
    val url: String,
    val blurred: Boolean,
    val blocked: Boolean,
    val userMessage: String?
)

object SafetyIntake {
    private val parser = Json { ignoreUnknownKeys = true }

    fun buildRequestBody(
        prepared: PreparedFile,
        sourceKind: String,
        conversationId: String?,
        roomId: String?
    ) = buildJsonObject {
        put("bytes_base64", Base64.encodeToString(prepared.bytes, Base64.NO_WRAP))
        put("mime_type", prepared.mime)
        put("source_kind", sourceKind)
        if (conversationId != null) put("conversation_id", conversationId)
        if (roomId != null) put("room_id", roomId)
    }

    fun parseDecision(rawJson: String): IntakeResult =
        parser.decodeFromString(IntakeResult.serializer(), rawJson)

    suspend fun check(
        prepared: PreparedFile,
        sourceKind: String,
        conversationId: String?,
        roomId: String?
    ): IntakeResult = withContext(AppDispatchers.io) {
        val response = SupabaseClientProvider.requireClient().functions.invoke(
            function = SupabaseConfig.EDGE_FN_VAULT_IMAGE_INTAKE,
            body = buildRequestBody(prepared, sourceKind, conversationId, roomId)
        )
        parseDecision(response.bodyAsText())
    }
}

object ChatMediaPipeline {
    const val MAX_IMAGE_BYTES = 900 * 1024
    const val BUCKET_CHAT_MEDIA = SupabaseConfig.STORAGE_BUCKET_CHAT_MEDIA
    const val BLOCKED_MESSAGE = "This file can't be sent."

    fun buildUploadPath(uid: String, extension: String): String {
        val cleanExt = extension.trim().trimStart('.').lowercase().ifBlank { "bin" }
        return "$uid/${UUID.randomUUID()}.$cleanExt"
    }

    fun interpretIntake(intake: IntakeResult): SentMedia? = when {
        intake.blocked || intake.decision == "block_csam" -> SentMedia(
            url = "",
            blurred = false,
            blocked = true,
            userMessage = BLOCKED_MESSAGE
        )
        intake.decision == "deliver_blurred" -> {
            val url = intake.mediaUrl?.takeIf { it.isNotBlank() }
                ?: error("Upload did not return a link")
            SentMedia(url = url, blurred = true, blocked = false, userMessage = null)
        }
        intake.decision == "deliver_unblurred" -> {
            val url = intake.mediaUrl?.takeIf { it.isNotBlank() }
                ?: error("Upload did not return a link")
            SentMedia(url = url, blurred = intake.blurred, blocked = false, userMessage = null)
        }
        intake.decision == "unconfigured" -> null
        else -> {
            val url = intake.mediaUrl?.takeIf { it.isNotBlank() }
                ?: error("Upload did not return a link")
            SentMedia(url = url, blurred = intake.blurred, blocked = false, userMessage = null)
        }
    }

    suspend fun send(
        prepared: PreparedFile,
        kind: ChatMediaKind,
        sourceKind: String,
        conversationId: String?,
        roomId: String?
    ): Result<SentMedia> = withContext(AppDispatchers.io) {
        runCatching {
            val isImage = kind == ChatMediaKind.IMAGE || kind == ChatMediaKind.DOODLE
            require(!isImage || prepared.bytes.size <= MAX_IMAGE_BYTES) {
                "This image is too large. Choose a smaller one."
            }
            val client = SupabaseClientProvider.requireClient()
            val uid = client.auth.currentUserOrNull()?.id ?: error("Sign in first")

            if (isImage) {
                val intake = SafetyIntake.check(prepared, sourceKind, conversationId, roomId)
                val handled = interpretIntake(intake)
                if (handled != null) {
                    return@runCatching handled
                }
            }

            val path = buildUploadPath(uid, prepared.extension)
            val parsedType = runCatching { io.ktor.http.ContentType.parse(prepared.mime) }
                .getOrDefault(io.ktor.http.ContentType.Image.JPEG)
            val publicUrl = co.znxdnd.echotalk.data.media.ReliableImageUploadEngine.executeWithRetry("chatMediaPipelineUpload") {
                val bucket = client.storage.from(BUCKET_CHAT_MEDIA)
                bucket.upload(path, prepared.bytes) {
                    upsert = false
                    contentType = parsedType
                }
                bucket.publicUrl(path)
            }.getOrThrow()
            SentMedia(
                url = publicUrl,
                blurred = false,
                blocked = false,
                userMessage = null
            )
        }
    }
}

package co.znxdnd.echotalk.data.verification

import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import co.znxdnd.echotalk.utils.ResilienceGuardian
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.storage.storage
import io.ktor.http.ContentType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.util.UUID
import kotlin.time.Duration.Companion.seconds

@Serializable
data class VerificationStatusInfo(
    val state: String = "none",
    @SerialName("is_verified") val isVerified: Boolean = false,
    @SerialName("verified_at") val verifiedAt: String? = null,
    val reason: String? = null,
    @SerialName("last_decided_at") val lastDecidedAt: String? = null
)

@Serializable
data class VerificationQueueItem(
    @SerialName("request_id") val requestId: String,
    @SerialName("user_id") val userId: String,
    @SerialName("display_name") val displayName: String = "",
    @SerialName("selfie_path") val selfiePath: String,
    @SerialName("submitted_at") val submittedAt: String? = null,
    @SerialName("expires_at") val expiresAt: String? = null
)

@Serializable
data class VerificationPendingDeletionItem(
    @SerialName("request_id") val requestId: String,
    @SerialName("selfie_path") val selfiePath: String
)

/**
 * Repository for blue tick selfie verification and reviewer queue operations.
 * Never throws to callers; wraps every operation in Result with plain-English messages.
 */
class VerificationRepository private constructor() {

    companion object {
        const val BUCKET_VERIFICATION_SELFIES = "verification-selfies"
        private val CONTENT_TYPE_WEBP = ContentType("image", "webp")

        @Volatile
        private var instance: VerificationRepository? = null

        fun getInstance(): VerificationRepository =
            instance ?: synchronized(this) {
                instance ?: VerificationRepository().also { instance = it }
            }

        internal fun sanitizeErrorMessage(throwable: Throwable?, fallback: String): String {
            val raw = throwable?.message.orEmpty().trim()
            if (raw.isBlank()) return fallback
            if (raw.contains("Bearer", ignoreCase = true) ||
                raw.contains("Authorization", ignoreCase = true) ||
                raw.contains("Headers:", ignoreCase = true) ||
                raw.contains("URL:", ignoreCase = true) ||
                raw.contains("http://", ignoreCase = true) ||
                raw.contains("https://", ignoreCase = true)
            ) {
                val firstLine = raw.lineSequence().firstOrNull()?.trim().orEmpty()
                return if (firstLine.isNotBlank() &&
                    !firstLine.contains("http", ignoreCase = true) &&
                    !firstLine.contains("Bearer", ignoreCase = true) &&
                    !firstLine.contains("URL:", ignoreCase = true)
                ) {
                    firstLine
                } else {
                    fallback
                }
            }
            return raw.lineSequence().firstOrNull()?.trim()?.takeIf { it.isNotBlank() } ?: fallback
        }
    }

    private fun currentUid(): String? {
        val client = SupabaseClientProvider.getClientOrNull() ?: return null
        return runCatching { client.auth.currentUserOrNull()?.id }.getOrNull()
    }

    suspend fun status(): Result<VerificationStatusInfo> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Verification service is unavailable."))
        currentUid()
            ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
        ResilienceGuardian.executeSupabaseCall("verificationStatus", maxTransientRetries = 1) {
            client.postgrest.rpc(function = "verification_status")
                .decodeAs<VerificationStatusInfo>()
        }.recoverCatching { err ->
            throw IllegalStateException(
                sanitizeErrorMessage(err, "Could not load verification status.")
            )
        }
    }

    suspend fun submit(file: File): Result<String> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Verification service is unavailable."))
        val uid = currentUid()
            ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
        if (!file.exists() || !SelfieFiles.isAllowedSelfieSize(file.length())) {
            return@withContext Result.failure(IllegalArgumentException(SelfieFiles.PREPARE_ERROR_MESSAGE))
        }

        val path = "$uid/${UUID.randomUUID()}.webp"
        if (!SelfieFiles.isValidSelfiePath(path, uid)) {
            return@withContext Result.failure(IllegalArgumentException("Invalid verification picture path."))
        }

        val bytes = co.znxdnd.echotalk.data.media.ReliableImageUploadEngine.readFileBytesCapped(
            file = file,
            maxBytes = SelfieFiles.MAX_SELFIE_BYTES,
            emptyMessage = SelfieFiles.PREPARE_ERROR_MESSAGE,
            tooLargeMessage = SelfieFiles.PREPARE_ERROR_MESSAGE
        ).getOrElse {
            return@withContext Result.failure(IllegalStateException(SelfieFiles.PREPARE_ERROR_MESSAGE))
        }
        if (!SelfieFiles.isAllowedSelfieSize(bytes.size.toLong())) {
            return@withContext Result.failure(IllegalArgumentException(SelfieFiles.PREPARE_ERROR_MESSAGE))
        }

        val bucket = client.storage.from(BUCKET_VERIFICATION_SELFIES)
        val uploadResult = ResilienceGuardian.executeSupabaseCall("verificationUpload", maxTransientRetries = 0) {
            bucket.upload(path, bytes) {
                upsert = false
                contentType = CONTENT_TYPE_WEBP
            }
            Unit
        }
        if (uploadResult.isFailure) {
            return@withContext Result.failure(
                IllegalStateException(
                    sanitizeErrorMessage(uploadResult.exceptionOrNull(), "Could not upload verification picture. Try again.")
                )
            )
        }

        val submitResult = ResilienceGuardian.executeSupabaseCall("verificationSubmit", maxTransientRetries = 0) {
            client.postgrest.rpc(
                function = "verification_submit",
                parameters = buildJsonObject {
                    put("p_selfie_path", path)
                }
            ).data.trim().trim('"')
        }

        if (submitResult.isSuccess) {
            return@withContext Result.success(submitResult.getOrThrow())
        }

        // Upload succeeded but verification_submit failed: delete uploaded file; retry once after 5s if delete fails.
        var cleanupSucceeded = runCatching { bucket.delete(path) }.isSuccess
        if (!cleanupSucceeded) {
            delay(5_000L)
            cleanupSucceeded = runCatching { bucket.delete(path) }.isSuccess
        }
        val submitMessage = sanitizeErrorMessage(
            submitResult.exceptionOrNull(),
            "Could not submit your verification request."
        )
        val finalMessage = if (!cleanupSucceeded) {
            "$submitMessage The uploaded picture could not be cleared automatically; please try again shortly."
        } else {
            submitMessage
        }
        Result.failure(IllegalStateException(finalMessage))
    }

    suspend fun reviewerRole(): Result<String?> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.success(null)
        currentUid() ?: return@withContext Result.success(null)
        return@withContext try {
            val raw = client.postgrest.rpc(function = "vault_current_reviewer_role")
                .data
                .trim()
                .trim('"')
            Result.success(raw.takeIf { it.isNotBlank() && it != "null" })
        } catch (_: Throwable) {
            Result.success(null)
        }
    }

    suspend fun queue(): Result<List<VerificationQueueItem>> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Verification service is unavailable."))
        currentUid()
            ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
        ResilienceGuardian.executeSupabaseCall("verificationQueue", maxTransientRetries = 1) {
            client.postgrest.rpc(function = "verification_queue")
                .decodeList<VerificationQueueItem>()
        }.recoverCatching { err ->
            throw IllegalStateException(sanitizeErrorMessage(err, "Could not load verification queue."))
        }
    }

    suspend fun decide(
        requestId: String,
        approve: Boolean,
        reason: String?
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Verification service is unavailable."))
        currentUid()
            ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
        val cleanReason = reason?.trim()
        if (!approve && !SelfieFiles.isValidRejectionReason(cleanReason.orEmpty())) {
            return@withContext Result.failure(
                IllegalArgumentException("Please enter a reason up to ${SelfieFiles.MAX_REJECTION_REASON_LENGTH} characters.")
            )
        }
        ResilienceGuardian.executeSupabaseCall("verificationDecide", maxTransientRetries = 0) {
            client.postgrest.rpc(
                function = "verification_decide",
                parameters = buildJsonObject {
                    put("p_request", requestId)
                    put("p_approve", approve)
                    if (!approve && !cleanReason.isNullOrBlank()) {
                        put("p_reason", cleanReason)
                    } else {
                        put("p_reason", JsonNull)
                    }
                }
            )
            Unit
        }.recoverCatching { err ->
            throw IllegalStateException(sanitizeErrorMessage(err, "Could not save verification decision."))
        }
    }

    suspend fun expireOld(): Result<Unit> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Verification service is unavailable."))
        currentUid()
            ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
        ResilienceGuardian.executeSupabaseCall("verificationExpireOld", maxTransientRetries = 0) {
            client.postgrest.rpc(function = "verification_expire_old")
            Unit
        }.recoverCatching { err ->
            throw IllegalStateException(sanitizeErrorMessage(err, "Could not expire old requests."))
        }
    }

    suspend fun pendingDeletions(): Result<List<VerificationPendingDeletionItem>> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Verification service is unavailable."))
        currentUid()
            ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
        ResilienceGuardian.executeSupabaseCall("verificationPendingDeletions", maxTransientRetries = 1) {
            client.postgrest.rpc(function = "verification_pending_deletions")
                .decodeList<VerificationPendingDeletionItem>()
        }.recoverCatching { err ->
            throw IllegalStateException(sanitizeErrorMessage(err, "Could not load pending picture deletions."))
        }
    }

    suspend fun markSelfieDeleted(requestId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Verification service is unavailable."))
        currentUid()
            ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
        ResilienceGuardian.executeSupabaseCall("verificationMarkSelfieDeleted", maxTransientRetries = 0) {
            client.postgrest.rpc(
                function = "verification_mark_selfie_deleted",
                parameters = buildJsonObject {
                    put("p_request", requestId)
                }
            )
            Unit
        }.recoverCatching { err ->
            throw IllegalStateException(sanitizeErrorMessage(err, "Could not mark picture as deleted."))
        }
    }

    suspend fun signedUrl(path: String): Result<String> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Verification service is unavailable."))
        currentUid()
            ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
        if (path.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Picture path missing."))
        }
        ResilienceGuardian.executeSupabaseCall("verificationSignedUrl", maxTransientRetries = 0) {
            client.storage.from(BUCKET_VERIFICATION_SELFIES)
                .createSignedUrl(path = path, expiresIn = 60.seconds)
        }.recoverCatching { err ->
            throw IllegalStateException(sanitizeErrorMessage(err, "Could not load picture."))
        }
    }

    suspend fun deleteSelfieFile(path: String): Result<Unit> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Verification service is unavailable."))
        currentUid()
            ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
        if (path.isBlank()) {
            return@withContext Result.success(Unit)
        }
        ResilienceGuardian.executeSupabaseCall("verificationDeleteFile", maxTransientRetries = 0) {
            client.storage.from(BUCKET_VERIFICATION_SELFIES).delete(path)
            Unit
        }.recoverCatching { err ->
            throw IllegalStateException(sanitizeErrorMessage(err, "The picture could not be deleted. Try again."))
        }
    }
}

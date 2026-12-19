package co.znxdnd.echotalk.data.feedback

import android.content.Context
import android.os.Build
import co.znxdnd.echotalk.BuildConfig
import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import co.znxdnd.echotalk.utils.ResilienceGuardian
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
data class FeedbackItem(
    @SerialName("reference_code") val referenceCode: String = "",
    val kind: String = "bug",
    val title: String = "",
    val body: String = "",
    val status: String = "received",
    @SerialName("status_note") val statusNote: String? = null,
    val votes: Int = 0,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("my_vote") val myVote: Boolean = false,
    @SerialName("is_mine") val isMine: Boolean = false
)

class FeedbackRepository private constructor() {

    companion object {
        @Volatile
        private var instance: FeedbackRepository? = null

        fun getInstance(): FeedbackRepository =
            instance ?: synchronized(this) {
                instance ?: FeedbackRepository().also { instance = it }
            }

        fun collectAllowedDeviceInfo(context: Context): Map<String, String> {
            val densityDpi = context.resources.displayMetrics.densityDpi
            return FeedbackRules.sanitizeDeviceInfo(
                mapOf(
                    "app_version_name" to BuildConfig.VERSION_NAME,
                    "android_version" to (Build.VERSION.RELEASE ?: Build.VERSION.SDK_INT.toString()),
                    "device_model" to "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
                    "screen_density" to "${densityDpi}dpi"
                )
            )
        }
    }

    private fun currentUid(): String? =
        runCatching { SupabaseClientProvider.getClientOrNull()?.auth?.currentUserOrNull()?.id }.getOrNull()

    suspend fun submit(
        context: Context,
        kind: String,
        title: String,
        description: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanKind = if (kind == "feature") "feature" else "bug"
        val cleanTitle = title.trim()
        val cleanDesc = description.trim()
        if (!FeedbackRules.isValidTitle(cleanTitle)) {
            return@withContext Result.failure(IllegalArgumentException("Title must be 5 to 120 characters."))
        }
        if (!FeedbackRules.isValidDescription(cleanDesc)) {
            return@withContext Result.failure(IllegalArgumentException("Description must be 10 to 2000 characters."))
        }
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))

        val deviceMap = collectAllowedDeviceInfo(context)
        val deviceJson = buildJsonObject {
            deviceMap.forEach { (k, v) -> put(k, v) }
        }

        ResilienceGuardian.executeSupabaseCall("feedbackSubmit", maxTransientRetries = 0) {
            client.postgrest.rpc(
                function = "feedback_submit",
                parameters = buildJsonObject {
                    put("p_kind", cleanKind)
                    put("p_title", cleanTitle)
                    put("p_body", cleanDesc)
                    put("p_device", deviceJson)
                }
            ).data.trim().trim('"')
        }
    }

    suspend fun list(
        kind: String? = null,
        mineOnly: Boolean = false,
        limit: Int = 50
    ): Result<List<FeedbackItem>> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))

        ResilienceGuardian.executeSupabaseCall("feedbackList", maxTransientRetries = 1) {
            client.postgrest.rpc(
                function = "feedback_list",
                parameters = buildJsonObject {
                    if (!kind.isNullOrBlank()) put("p_kind", kind) else put("p_kind", JsonNull)
                    put("p_mine", mineOnly)
                    put("p_limit", limit)
                }
            ).decodeList<FeedbackItem>()
        }
    }

    suspend fun toggleVote(referenceCode: String): Result<Unit> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))

        ResilienceGuardian.executeSupabaseCall("feedbackToggleVote", maxTransientRetries = 0) {
            client.postgrest.rpc(
                function = "feedback_toggle_vote",
                parameters = buildJsonObject {
                    put("p_reference", referenceCode)
                }
            )
            Unit
        }
    }
}

package co.znxdnd.echotalk.data.drafts

import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import co.znxdnd.echotalk.utils.ResilienceGuardian
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
data class DraftContent(
    val title: String = "",
    val body: String = "",
    @SerialName("updated_at") val updatedAt: String? = null
)

@Serializable
data class DraftSummary(
    @SerialName("draft_key") val draftKey: String = "",
    val title: String = "",
    val preview: String = "",
    @SerialName("updated_at") val updatedAt: String? = null
)

class DraftsRepository private constructor() {

    companion object {
        @Volatile
        private var instance: DraftsRepository? = null

        fun getInstance(): DraftsRepository =
            instance ?: synchronized(this) {
                instance ?: DraftsRepository().also { instance = it }
            }
    }

    private fun currentUid(): String? =
        runCatching { SupabaseClientProvider.getClientOrNull()?.auth?.currentUserOrNull()?.id }.getOrNull()

    suspend fun save(key: String, title: String?, body: String?): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanKey = key.trim().take(DraftRules.MAX_KEY_LENGTH)
        if (cleanKey.isBlank()) return@withContext Result.failure(IllegalArgumentException("Invalid draft key."))
        val cleanTitle = title.orEmpty().trim()
        val cleanBody = body.orEmpty().trim()
        if (DraftRules.shouldDelete(cleanTitle, cleanBody)) {
            return@withContext delete(cleanKey)
        }
        LocalDraftCrashBuffer.saveImmediate(null, cleanKey, cleanTitle, cleanBody)
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))

        ResilienceGuardian.executeSupabaseCall("draftSave", maxTransientRetries = 3) {
            client.postgrest.rpc(
                function = "draft_save",
                parameters = buildJsonObject {
                    put("p_key", cleanKey)
                    put("p_title", cleanTitle)
                    put("p_body", cleanBody)
                }
            )
            Unit
        }
    }

    suspend fun get(key: String): Result<DraftContent?> = withContext(Dispatchers.IO) {
        val cleanKey = key.trim().take(DraftRules.MAX_KEY_LENGTH)
        if (cleanKey.isBlank()) return@withContext Result.success(null)
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext LocalDraftCrashBuffer.load(null, cleanKey)?.let { Result.success(it) }
                ?: Result.failure(IllegalStateException("Service is unavailable."))
        currentUid() ?: return@withContext LocalDraftCrashBuffer.load(null, cleanKey)?.let { Result.success(it) }
            ?: Result.failure(IllegalStateException("Please sign in first."))

        val remote = ResilienceGuardian.executeSupabaseCall("draftGet", maxTransientRetries = 3) {
            val raw = client.postgrest.rpc(
                function = "draft_get",
                parameters = buildJsonObject {
                    put("p_key", cleanKey)
                }
            ).data.trim()
            if (raw.isBlank() || raw == "null") {
                null
            } else {
                SupabaseClientProvider.json.decodeFromString<DraftContent>(raw)
            }
        }
        if (remote.isFailure) {
            LocalDraftCrashBuffer.load(null, cleanKey)?.let { return@withContext Result.success(it) }
        }
        remote
    }

    suspend fun delete(key: String): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanKey = key.trim().take(DraftRules.MAX_KEY_LENGTH)
        if (cleanKey.isBlank()) return@withContext Result.success(Unit)
        LocalDraftCrashBuffer.removeImmediate(null, cleanKey)
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))

        ResilienceGuardian.executeSupabaseCall("draftDelete", maxTransientRetries = 3) {
            client.postgrest.rpc(
                function = "draft_delete",
                parameters = buildJsonObject {
                    put("p_key", cleanKey)
                }
            )
            Unit
        }
    }

    suspend fun list(): Result<List<DraftSummary>> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))

        ResilienceGuardian.executeSupabaseCall("draftsList", maxTransientRetries = 1) {
            client.postgrest.rpc(function = "drafts_list").decodeList<DraftSummary>()
        }
    }
}

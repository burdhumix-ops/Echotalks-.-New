package co.znxdnd.echotalk.data.safety

import co.znxdnd.echotalk.data.remote.ActiveRestrictionInfo
import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import co.znxdnd.echotalk.data.remote.SupabaseSocialRepository
import co.znxdnd.echotalk.data.verification.VerificationRepository
import co.znxdnd.echotalk.data.verification.VerificationStatusInfo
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
data class MyReportEntry(
    @SerialName("case_id") val caseId: String = "",
    @SerialName("item_kind") val itemKind: String = "text",
    @SerialName("reason_code") val reasonCode: String = "",
    val status: String = "pending",
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("decided_at") val decidedAt: String? = null
)

@Serializable
data class BlockedAccountEntry(
    @SerialName("user_id") val userId: String = "",
    val name: String = "",
    @SerialName("avatar_url") val avatarUrl: String? = null,
    @SerialName("blocked_at") val blockedAt: String? = null
)

data class SafetyCenterSnapshot(
    val reports: List<MyReportEntry> = emptyList(),
    val blocked: List<BlockedAccountEntry> = emptyList(),
    val activeRestriction: ActiveRestrictionInfo? = null,
    val verificationStatus: VerificationStatusInfo? = null
)

class SafetyCenterRepository private constructor() {

    companion object {
        @Volatile
        private var instance: SafetyCenterRepository? = null

        fun getInstance(): SafetyCenterRepository =
            instance ?: synchronized(this) {
                instance ?: SafetyCenterRepository().also { instance = it }
            }
    }

    private fun currentUid(): String? =
        runCatching { SupabaseClientProvider.getClientOrNull()?.auth?.currentUserOrNull()?.id }.getOrNull()

    suspend fun myReports(): Result<List<MyReportEntry>> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
        ResilienceGuardian.executeSupabaseCall("myReports", maxTransientRetries = 1) {
            client.postgrest.rpc(function = "my_reports").decodeList<MyReportEntry>()
        }
    }

    suspend fun blockedList(): Result<List<BlockedAccountEntry>> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
        ResilienceGuardian.executeSupabaseCall("blockedList", maxTransientRetries = 1) {
            client.postgrest.rpc(function = "blocked_list").decodeList<BlockedAccountEntry>()
        }
    }

    suspend fun unblockUser(userId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
        ResilienceGuardian.executeSupabaseCall("safetyUnblockUser", maxTransientRetries = 0) {
            client.postgrest.rpc(
                function = "unblock_user",
                parameters = buildJsonObject {
                    put("p_user", userId)
                }
            )
            Unit
        }
    }

    suspend fun loadSnapshot(): Result<SafetyCenterSnapshot> = withContext(Dispatchers.IO) {
        val reportsRes = myReports()
        val blockedRes = blockedList()
        if (reportsRes.isFailure && blockedRes.isFailure) {
            return@withContext Result.failure(
                reportsRes.exceptionOrNull() ?: IllegalStateException("Could not load safety information.")
            )
        }
        val restriction = SupabaseSocialRepository.getInstance().fetchMyActiveRestriction().getOrNull()
        val verification = VerificationRepository.getInstance().status().getOrNull()
        Result.success(
            SafetyCenterSnapshot(
                reports = reportsRes.getOrDefault(emptyList()),
                blocked = blockedRes.getOrDefault(emptyList()),
                activeRestriction = restriction,
                verificationStatus = verification
            )
        )
    }
}

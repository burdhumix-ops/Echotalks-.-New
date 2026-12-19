package co.znxdnd.echotalk.data.challenges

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
data class CommunityChallenge(
    val id: String = "",
    val title: String = "",
    val description: String = "",
    @SerialName("starts_at") val startsAt: String = "",
    @SerialName("ends_at") val endsAt: String = "",
    val state: String = "upcoming",
    @SerialName("entry_count") val entryCount: Int = 0,
    @SerialName("i_entered") val iEntered: Boolean = false
)

class ChallengesRepository private constructor() {

    companion object {
        @Volatile
        private var instance: ChallengesRepository? = null

        fun getInstance(): ChallengesRepository =
            instance ?: synchronized(this) {
                instance ?: ChallengesRepository().also { instance = it }
            }
    }

    private fun currentUid(): String? =
        runCatching { SupabaseClientProvider.getClientOrNull()?.auth?.currentUserOrNull()?.id }.getOrNull()

    suspend fun challengeCreate(
        communityId: String,
        title: String,
        description: String,
        startsAtIso: String,
        endsAtIso: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanTitle = title.trim()
        val cleanDesc = description.trim()
        if (cleanTitle.length !in 3..80) {
            return@withContext Result.failure(IllegalArgumentException("Title must be 3 to 80 characters."))
        }
        if (cleanDesc.length > 500) {
            return@withContext Result.failure(IllegalArgumentException("Description must be 500 characters or fewer."))
        }
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))

        ResilienceGuardian.executeSupabaseCall("challengeCreate", maxTransientRetries = 0) {
            client.postgrest.rpc(
                function = "challenge_create",
                parameters = buildJsonObject {
                    put("p_community", communityId)
                    put("p_title", cleanTitle)
                    put("p_description", cleanDesc)
                    put("p_starts", startsAtIso)
                    put("p_ends", endsAtIso)
                }
            ).data.trim().trim('"')
        }
    }

    suspend fun challengeEnter(challengeId: String, postId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))

        ResilienceGuardian.executeSupabaseCall("challengeEnter", maxTransientRetries = 0) {
            client.postgrest.rpc(
                function = "challenge_enter",
                parameters = buildJsonObject {
                    put("p_challenge", challengeId)
                    put("p_post", postId)
                }
            )
            Unit
        }
    }

    suspend fun challengeList(communityId: String): Result<List<CommunityChallenge>> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))

        ResilienceGuardian.executeSupabaseCall("challengeList", maxTransientRetries = 1) {
            client.postgrest.rpc(
                function = "challenge_list",
                parameters = buildJsonObject {
                    put("p_community", communityId)
                }
            ).decodeList<CommunityChallenge>()
        }
    }
}

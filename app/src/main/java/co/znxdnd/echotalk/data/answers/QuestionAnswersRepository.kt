package co.znxdnd.echotalk.data.answers

import co.znxdnd.echotalk.data.experience.ExperienceCatalog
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

object QuestionKeys {
    const val MAX_ANSWER_LENGTH = 300

    val VALID_KEYS: List<String> = ExperienceCatalog.profileQuestions.map { it.id }

    fun isValidKey(key: String): Boolean = key in VALID_KEYS

    val VISIBILITIES: List<Pair<String, String>> = listOf(
        "everyone" to "Everyone",
        "friends" to "Friends",
        "only_me" to "Only me"
    )

    fun visibilityLabel(value: String): String = when (value) {
        "everyone" -> "Everyone"
        "friends" -> "Friends"
        "only_me" -> "Only me"
        else -> "Everyone"
    }
}

@Serializable
data class QuestionAnswerItem(
    @SerialName("question_key") val questionKey: String = "",
    val answer: String = "",
    val visibility: String = "everyone",
    @SerialName("updated_at") val updatedAt: String? = null
)

class QuestionAnswersRepository private constructor() {

    companion object {
        @Volatile
        private var instance: QuestionAnswersRepository? = null

        fun getInstance(): QuestionAnswersRepository =
            instance ?: synchronized(this) {
                instance ?: QuestionAnswersRepository().also { instance = it }
            }
    }

    private fun currentUid(): String? =
        runCatching { SupabaseClientProvider.getClientOrNull()?.auth?.currentUserOrNull()?.id }.getOrNull()

    suspend fun answersSet(
        key: String,
        answer: String,
        visibility: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!QuestionKeys.isValidKey(key)) {
            return@withContext Result.failure(IllegalArgumentException("Unknown question key."))
        }
        val clean = answer.trim()
        if (clean.length > QuestionKeys.MAX_ANSWER_LENGTH) {
            return@withContext Result.failure(IllegalArgumentException("Answer must be 300 characters or fewer."))
        }
        val cleanVis = if (visibility in setOf("everyone", "friends", "only_me")) visibility else "everyone"
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))

        ResilienceGuardian.executeSupabaseCall("answersSet", maxTransientRetries = 0) {
            client.postgrest.rpc(
                function = "answers_set",
                parameters = buildJsonObject {
                    put("p_key", key)
                    put("p_answer", clean)
                    put("p_visibility", cleanVis)
                }
            )
            Unit
        }
    }

    suspend fun answersFor(userId: String): Result<List<QuestionAnswerItem>> = withContext(Dispatchers.IO) {
        if (userId.isBlank()) return@withContext Result.success(emptyList())
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))

        ResilienceGuardian.executeSupabaseCall("answersFor", maxTransientRetries = 1) {
            client.postgrest.rpc(
                function = "answers_for",
                parameters = buildJsonObject {
                    put("p_user", userId)
                }
            ).decodeList<QuestionAnswerItem>()
        }
    }
}

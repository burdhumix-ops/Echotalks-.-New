package co.znxdnd.echotalk.data.letters

import co.znxdnd.echotalk.data.remote.ProfileDto
import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import co.znxdnd.echotalk.data.remote.SupabaseSocialRepository
import co.znxdnd.echotalk.utils.ResilienceGuardian
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.Instant
import java.util.UUID

class LettersRepository private constructor() {

    private fun currentUid(): String? =
        SupabaseClientProvider.getClientOrNull()?.auth?.currentUserOrNull()?.id

    private fun isUuid(value: String?): Boolean {
        if (value.isNullOrBlank()) return false
        return runCatching { UUID.fromString(value.trim()) }.isSuccess
    }

    private suspend fun fetchProfiles(ids: Collection<String>): Map<String, ProfileDto> {
        val cleanIds = ids.filter { isUuid(it) }.distinct()
        if (cleanIds.isEmpty()) return emptyMap()
        val client = SupabaseClientProvider.getClientOrNull() ?: return emptyMap()
        return runCatching {
            client.postgrest.from("profiles")
                .select { filter { isIn("id", cleanIds) } }
                .decodeList<ProfileDto>()
                .associateBy { it.id }
        }.getOrDefault(emptyMap())
    }

    private fun isInTransit(dto: SlowLetterDto): Boolean {
        if (!dto.deliveredAt.isNullOrBlank()) return false
        val deliverInstant = runCatching { Instant.parse(dto.deliverAt) }.getOrNull() ?: return false
        return deliverInstant.isAfter(Instant.now())
    }

    suspend fun listInboxThreads(): Result<List<LetterThreadSummary>> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Backend is not configured."))
        val uid = currentUid()
            ?: return@withContext Result.failure(IllegalStateException("Sign in required."))

        ResilienceGuardian.executeSupabaseCall("listLetterInbox", maxTransientRetries = 1) {
            val dtos = client.postgrest.from("slow_letters")
                .select {
                    filter {
                        or {
                            eq("sender_id", uid)
                            eq("recipient_id", uid)
                        }
                    }
                    order("created_at", Order.DESCENDING)
                    limit(100)
                }
                .decodeList<SlowLetterDto>()

            if (dtos.isEmpty()) return@executeSupabaseCall emptyList()

            val grouped = dtos.groupBy { dto ->
                if (dto.senderId == uid) dto.recipientId else dto.senderId
            }
            val profiles = fetchProfiles(grouped.keys)
            grouped.entries.map { (partnerId, items) ->
                val latest = items.first()
                val profile = profiles[partnerId]
                LetterThreadSummary(
                    partnerId = partnerId,
                    partnerName = profile?.displayName?.ifBlank { "Friend" } ?: "Friend",
                    partnerHandle = profile?.username?.takeIf { it.isNotBlank() }?.let { "@$it" } ?: "",
                    partnerAvatarUrl = profile?.avatarUrl.orEmpty(),
                    lastSubject = latest.subject.ifBlank { "Slow Letter" },
                    lastUpdatedAt = latest.createdAt,
                    hasInTransit = items.any { isInTransit(it) }
                )
            }
        }
    }

    suspend fun loadThreadLetters(
        partnerId: String,
        beforeCreatedAt: String? = null,
        limit: Int = LetterRules.PAGE_SIZE
    ): Result<List<SlowLetter>> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Backend is not configured."))
        val uid = currentUid()
            ?: return@withContext Result.failure(IllegalStateException("Sign in required."))
        if (!isUuid(partnerId)) {
            return@withContext Result.failure(IllegalArgumentException("Valid friend profile required."))
        }

        ResilienceGuardian.executeSupabaseCall("loadLetterThread", maxTransientRetries = 1) {
            val dtos = client.postgrest.rpc(
                function = "letter_list_thread",
                parameters = buildJsonObject {
                    put("p_partner_id", partnerId)
                    if (!beforeCreatedAt.isNullOrBlank()) {
                        put("p_before", beforeCreatedAt)
                    } else {
                        put("p_before", JsonNull)
                    }
                    put("p_limit", limit.coerceIn(1, 50))
                }
            ).decodeList<SlowLetterDto>()

            val profiles = fetchProfiles(listOf(uid, partnerId))
            dtos.map { dto ->
                val senderProfile = profiles[dto.senderId]
                SlowLetter(
                    id = dto.id,
                    senderId = dto.senderId,
                    recipientId = dto.recipientId,
                    senderName = if (dto.senderId == uid) "You" else (senderProfile?.displayName?.ifBlank { "Friend" } ?: "Friend"),
                    subject = dto.subject,
                    body = dto.body,
                    stationery = dto.stationery,
                    deliverAt = dto.deliverAt,
                    deliveredAt = dto.deliveredAt,
                    isInTransit = isInTransit(dto),
                    isSaved = dto.isSaved,
                    createdAt = dto.createdAt
                )
            }
        }
    }

    suspend fun listSavedLetters(): Result<List<SlowLetter>> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Backend is not configured."))
        val uid = currentUid()
            ?: return@withContext Result.failure(IllegalStateException("Sign in required."))

        ResilienceGuardian.executeSupabaseCall("listSavedLetters", maxTransientRetries = 1) {
            val dtos = client.postgrest.from("slow_letters")
                .select {
                    filter {
                        eq("is_saved", true)
                        or {
                            eq("sender_id", uid)
                            eq("recipient_id", uid)
                        }
                    }
                    order("created_at", Order.DESCENDING)
                    limit(100)
                }
                .decodeList<SlowLetterDto>()

            val profiles = fetchProfiles(dtos.flatMap { listOf(it.senderId, it.recipientId) })
            dtos.map { dto ->
                val senderProfile = profiles[dto.senderId]
                SlowLetter(
                    id = dto.id,
                    senderId = dto.senderId,
                    recipientId = dto.recipientId,
                    senderName = if (dto.senderId == uid) "You" else (senderProfile?.displayName?.ifBlank { "Friend" } ?: "Friend"),
                    subject = dto.subject,
                    body = dto.body,
                    stationery = dto.stationery,
                    deliverAt = dto.deliverAt,
                    deliveredAt = dto.deliveredAt,
                    isInTransit = isInTransit(dto),
                    isSaved = dto.isSaved,
                    createdAt = dto.createdAt
                )
            }
        }
    }

    suspend fun loadDraft(partnerId: String): Result<LetterDraft?> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.success(null)
        val uid = currentUid() ?: return@withContext Result.success(null)
        if (!isUuid(partnerId)) return@withContext Result.success(null)

        ResilienceGuardian.executeSupabaseCall("loadLetterDraft", maxTransientRetries = 1) {
            val dto = client.postgrest.from("letter_drafts")
                .select {
                    filter {
                        eq("author_id", uid)
                        eq("recipient_id", partnerId)
                    }
                    limit(1)
                }
                .decodeSingleOrNull<LetterDraftDto>()
            dto?.let {
                LetterDraft(
                    recipientId = it.recipientId,
                    subject = it.subject,
                    body = it.body,
                    stationery = it.stationery
                )
            }
        }
    }

    suspend fun saveDraft(
        partnerId: String,
        subject: String,
        body: String,
        stationery: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Backend is not configured."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Sign in required."))
        if (!isUuid(partnerId)) {
            return@withContext Result.failure(IllegalArgumentException("Valid friend required."))
        }

        ResilienceGuardian.executeSupabaseCall("saveLetterDraft", maxTransientRetries = 0) {
            client.postgrest.rpc(
                function = "letter_save_draft",
                parameters = buildJsonObject {
                    put("p_recipient_id", partnerId)
                    put("p_subject", LetterRules.clampSubject(subject).trim())
                    put("p_body", LetterRules.clampBody(body))
                    put("p_stationery", stationery)
                }
            )
            Unit
        }.fold(
            onSuccess = { Result.success(Unit) },
            onFailure = { Result.failure(IllegalStateException(LetterRules.mapLetterError(it.message))) }
        )
    }

    suspend fun sendLetter(
        partnerId: String,
        subject: String,
        body: String,
        stationery: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Backend is not configured."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Sign in required."))
        if (!isUuid(partnerId)) {
            return@withContext Result.failure(IllegalArgumentException("Valid friend required."))
        }
        if (!LetterRules.isValidBody(body)) {
            return@withContext Result.failure(IllegalArgumentException("Write a letter before sending."))
        }

        ResilienceGuardian.executeSupabaseCall("sendSlowLetter", maxTransientRetries = 0) {
            client.postgrest.rpc(
                function = "letter_send",
                parameters = buildJsonObject {
                    put("p_recipient_id", partnerId)
                    put("p_subject", LetterRules.clampSubject(subject).trim())
                    put("p_body", LetterRules.clampBody(body).trim())
                    put("p_stationery", stationery)
                }
            ).data.trim().trim('"')
        }.fold(
            onSuccess = { Result.success(it) },
            onFailure = { Result.failure(IllegalStateException(LetterRules.mapLetterError(it.message))) }
        )
    }

    suspend fun setLetterSaved(letterId: String, saved: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Backend is not configured."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Sign in required."))
        if (!isUuid(letterId)) {
            return@withContext Result.failure(IllegalArgumentException("Valid letter required."))
        }

        ResilienceGuardian.executeSupabaseCall("setLetterSaved", maxTransientRetries = 0) {
            client.postgrest.rpc(
                function = "letter_set_saved",
                parameters = buildJsonObject {
                    put("p_letter_id", letterId)
                    put("p_saved", saved)
                }
            )
            Unit
        }.fold(
            onSuccess = { Result.success(Unit) },
            onFailure = { Result.failure(IllegalStateException(LetterRules.mapLetterError(it.message))) }
        )
    }

    suspend fun reportLetter(
        subjectUserId: String,
        reasonCode: String,
        letterId: String,
        previewText: String,
        note: String
    ): Result<String> {
        if (!LetterRules.isAllowedReportReason(reasonCode)) {
            return Result.failure(IllegalArgumentException("Choose a listed safety reason."))
        }
        val cleanNote = LetterRules.trimReportNote(note)
        val combined = if (cleanNote.isNotBlank()) "$cleanNote\n---\n$previewText" else previewText
        return SupabaseSocialRepository.getInstance().submitSafetyReport(
            subjectUserId = subjectUserId,
            reasonCode = reasonCode,
            itemKind = "text",
            itemRef = "letter:$letterId",
            itemText = combined.take(1000),
            contextKind = "profile"
        )
    }

    companion object {
        @Volatile
        private var instance: LettersRepository? = null

        fun getInstance(): LettersRepository {
            return instance ?: synchronized(this) {
                instance ?: LettersRepository().also { instance = it }
            }
        }
    }
}

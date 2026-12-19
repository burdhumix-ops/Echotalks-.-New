package co.znxdnd.echotalk.data.letters

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

data class LetterReportReason(
    val code: String,
    val label: String
)

@Serializable
data class SlowLetterDto(
    val id: String,
    @SerialName("sender_id") val senderId: String = "",
    @SerialName("recipient_id") val recipientId: String = "",
    val subject: String = "",
    val body: String = "",
    val stationery: String = "classic",
    @SerialName("deliver_at") val deliverAt: String = "",
    @SerialName("delivered_at") val deliveredAt: String? = null,
    @SerialName("is_saved") val isSaved: Boolean = false,
    @SerialName("created_at") val createdAt: String = ""
)

@Serializable
data class LetterDraftDto(
    @SerialName("recipient_id") val recipientId: String,
    val subject: String = "",
    val body: String = "",
    val stationery: String = "classic",
    @SerialName("updated_at") val updatedAt: String = ""
)

data class SlowLetter(
    val id: String,
    val senderId: String,
    val recipientId: String,
    val senderName: String,
    val subject: String,
    val body: String,
    val stationery: String,
    val deliverAt: String,
    val deliveredAt: String?,
    val isInTransit: Boolean,
    val isSaved: Boolean,
    val createdAt: String
)

data class LetterThreadSummary(
    val partnerId: String,
    val partnerName: String,
    val partnerHandle: String,
    val partnerAvatarUrl: String,
    val lastSubject: String,
    val lastUpdatedAt: String,
    val hasInTransit: Boolean
)

data class LetterDraft(
    val recipientId: String,
    val subject: String = "",
    val body: String = "",
    val stationery: String = "classic"
)

object LetterRules {
    const val DRAFT_DELAY_MS = 2000L
    const val MAX_BODY = 10000
    const val MAX_SUBJECT = 120
    const val MAX_NOTE_LENGTH = 500
    const val MAX_REPORT_NOTE_LENGTH = 300
    const val PAGE_SIZE = 20
    const val REPORT_CONFIRMATION_MESSAGE = "Thank you. Our team will review it."

    val PROMPTS: List<String> = listOf(
        "What small moment brought you peace this week?",
        "Tell me about a place from your childhood you still picture clearly.",
        "What book, film, or song has stayed with you lately and why?",
        "If we could share a quiet cup of tea anywhere, where would it be?",
        "What is something new you are learning or hoping to try soon?",
        "Describe a kindness a stranger or friend showed you that you still remember.",
        "What does an ideal slow Sunday look like for you?",
        "What season feels most like home to you, and what do you love about it?",
        "What habit or ritual helps you unwind after a long day?",
        "If you could send a postcard to your younger self, what would it say?",
        "What tradition or festival do you look forward to every year?",
        "What is one goal you are quietly working toward over the next few months?"
    )

    val STATIONERY_OPTIONS: List<Pair<String, String>> = listOf(
        "classic" to "Warm Parchment",
        "sky" to "Morning Sky",
        "sage" to "Quiet Sage",
        "dusk" to "Evening Dusk"
    )

    /**
     * Strictly 9 safety report reasons for Slow Letters.
     */
    val REPORT_REASONS: List<LetterReportReason> = listOf(
        LetterReportReason("harassment", "Harassment"),
        LetterReportReason("hate_speech", "Hate speech"),
        LetterReportReason("threats_violence", "Threats or violence"),
        LetterReportReason("sexual_explicit", "Sexual content"),
        LetterReportReason("graphic_violence", "Graphic violence"),
        LetterReportReason("self_harm", "Self-harm"),
        LetterReportReason("scam_impersonation", "Scam or impersonation"),
        LetterReportReason("spam_abuse", "Spam or abuse"),
        LetterReportReason("csam", "Child sexual abuse material")
    )

    fun isValidBody(body: String): Boolean {
        val len = body.trim().length
        return len in 1..MAX_BODY
    }

    fun clampBody(body: String): String =
        if (body.length > MAX_BODY) body.substring(0, MAX_BODY) else body

    fun clampSubject(subject: String): String =
        if (subject.length > MAX_SUBJECT) subject.substring(0, MAX_SUBJECT) else subject

    fun clampNote(note: String): String =
        note.trim().take(MAX_NOTE_LENGTH)

    fun trimReportNote(note: String): String =
        note.trim().take(MAX_REPORT_NOTE_LENGTH)

    fun isAllowedReportReason(code: String): Boolean =
        REPORT_REASONS.any { it.code == code }

    fun mapLetterError(raw: String?): String {
        val msg = raw.orEmpty()
        return when {
            msg.contains("RATE_LIMIT_EXCEEDED") ->
                "Please wait a bit before sending another letter."
            msg.contains("friend", ignoreCase = true) ->
                "Slow letters can only be exchanged with friends."
            msg.contains("Account is restricted", ignoreCase = true) ->
                "Your account is currently restricted."
            else -> "Could not complete request. Please try again."
        }
    }
}

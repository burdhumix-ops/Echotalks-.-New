package co.znxdnd.echotalk.data.forums

object ForumRules {
    const val MIN_TITLE_LENGTH = 3
    const val MAX_TITLE_LENGTH = 140
    const val MIN_BODY_LENGTH = 1
    const val MAX_BODY_LENGTH = 4000
    const val MAX_REPLY_LENGTH = 2000
    const val MAX_REPORT_NOTE_LENGTH = 300
    const val REPORT_CONFIRMATION_MESSAGE = "Thank you. Our team will review it."

    val CATEGORIES: List<ForumCategory> = listOf(
        ForumCategory("general", "General"),
        ForumCategory("hobbies", "Hobbies & Art"),
        ForumCategory("tech", "Tech & Gaming"),
        ForumCategory("languages", "Languages"),
        ForumCategory("culture", "Books, Film & Travel"),
        ForumCategory("support", "Questions & Advice")
    )

    /**
     * Strictly 9 safety report reasons for Forums.
     * Excludes catch-all options intentionally.
     */
    val REPORT_REASONS: List<ForumReportReason> = listOf(
        ForumReportReason("harassment", "Harassment"),
        ForumReportReason("hate_speech", "Hate speech"),
        ForumReportReason("threats_violence", "Threats or violence"),
        ForumReportReason("sexual_explicit", "Sexual content"),
        ForumReportReason("graphic_violence", "Graphic violence"),
        ForumReportReason("self_harm", "Self-harm"),
        ForumReportReason("scam_impersonation", "Scam or impersonation"),
        ForumReportReason("spam_abuse", "Spam or abuse"),
        ForumReportReason("csam", "Child sexual abuse material")
    )

    fun categoryLabel(categoryId: String): String =
        CATEGORIES.firstOrNull { it.id == categoryId }?.label ?: "General"

    fun isValidTitle(title: String): Boolean =
        title.trim().length in MIN_TITLE_LENGTH..MAX_TITLE_LENGTH

    fun isValidBody(body: String): Boolean =
        body.trim().length in MIN_BODY_LENGTH..MAX_BODY_LENGTH

    fun isValidReply(reply: String): Boolean =
        reply.trim().length in 1..MAX_REPLY_LENGTH

    fun isAllowedReportReason(code: String): Boolean =
        REPORT_REASONS.any { it.code == code }

    fun trimReportNote(note: String): String =
        note.trim().take(MAX_REPORT_NOTE_LENGTH)

    fun mapForumError(raw: String?): String {
        val msg = raw.orEmpty()
        return when {
            msg.contains("RATE_LIMIT_EXCEEDED") ->
                "You are posting too quickly. Please wait a moment and try again."
            msg.contains("Account is restricted", ignoreCase = true) ->
                "Your account is currently restricted from posting."
            msg.contains("locked", ignoreCase = true) ->
                "This topic is locked."
            else -> "Something went wrong. Please try again."
        }
    }
}

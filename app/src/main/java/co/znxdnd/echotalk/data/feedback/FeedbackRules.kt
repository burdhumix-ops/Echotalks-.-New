package co.znxdnd.echotalk.data.feedback

object FeedbackRules {
    const val MIN_TITLE_LENGTH = 5
    const val MAX_TITLE_LENGTH = 120
    const val MIN_DESCRIPTION_LENGTH = 10
    const val MAX_DESCRIPTION_LENGTH = 2000

    val ALLOWED_KINDS: Set<String> = setOf("bug", "feature")

    val ALLOWED_DEVICE_KEYS: Set<String> = setOf(
        "app_version_name",
        "android_version",
        "device_model",
        "screen_density"
    )

    private val REF_CODE_REGEX = Regex("^EC-[A-Z0-9]{8}$")

    fun isValidReferenceCode(code: String): Boolean = REF_CODE_REGEX.matches(code.trim())

    fun isValidTitle(title: String): Boolean {
        val len = title.trim().length
        return len in MIN_TITLE_LENGTH..MAX_TITLE_LENGTH
    }

    fun isValidDescription(description: String): Boolean {
        val len = description.trim().length
        return len in MIN_DESCRIPTION_LENGTH..MAX_DESCRIPTION_LENGTH
    }

    fun sanitizeDeviceInfo(raw: Map<String, String>): Map<String, String> =
        raw.filterKeys { it in ALLOWED_DEVICE_KEYS }

    fun statusLabel(status: String): String = when (status.lowercase()) {
        "received" -> "Received"
        "under_review" -> "Under review"
        "planned" -> "Planned"
        "in_progress" -> "In progress"
        "released" -> "Released"
        "not_planned" -> "Not planned"
        "duplicate" -> "Duplicate"
        else -> "Received"
    }
}

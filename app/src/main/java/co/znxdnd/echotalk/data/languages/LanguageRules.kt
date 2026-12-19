package co.znxdnd.echotalk.data.languages

import kotlinx.serialization.Serializable
import java.util.Locale

@Serializable
data class LanguagePreference(
    val code: String = "",
    val role: String = "speaks",
    val level: String = "intermediate"
)

object LanguageRules {
    const val MAX_PER_ROLE = 8

    val ALLOWED_ROLES: Set<String> = setOf("speaks", "learns")
    val ALLOWED_LEVELS: List<String> = listOf("beginner", "intermediate", "advanced", "native")

    private val CODE_REGEX = Regex("^[a-z]{2,3}(-[a-z]{2})?$")

    fun isValidCode(code: String): Boolean = CODE_REGEX.matches(code.trim())

    fun isValidRole(role: String): Boolean = role in ALLOWED_ROLES

    fun isValidLevel(level: String): Boolean = level in ALLOWED_LEVELS

    fun displayName(code: String, locale: Locale = Locale.getDefault()): String {
        val clean = code.trim()
        if (clean.isEmpty()) return clean
        val parsed = Locale.forLanguageTag(clean)
        val name = parsed.getDisplayLanguage(locale)
        val country = parsed.getDisplayCountry(locale)
        return when {
            name.isBlank() -> clean
            country.isNotBlank() && clean.contains("-") -> "$name ($country)"
            else -> name
        }
    }

    fun levelLabel(level: String): String = when (level) {
        "beginner" -> "Beginner"
        "intermediate" -> "Intermediate"
        "advanced" -> "Advanced"
        "native" -> "Native"
        else -> level.replaceFirstChar { it.uppercase() }
    }

    fun validateList(list: List<LanguagePreference>): String? {
        val speaksCount = list.count { it.role == "speaks" }
        val learnsCount = list.count { it.role == "learns" }
        if (speaksCount > MAX_PER_ROLE) {
            return "You can choose up to $MAX_PER_ROLE languages you speak."
        }
        if (learnsCount > MAX_PER_ROLE) {
            return "You can choose up to $MAX_PER_ROLE languages you are learning."
        }
        for (item in list) {
            if (!isValidCode(item.code)) {
                return "Invalid language code."
            }
            if (!isValidRole(item.role)) {
                return "Invalid language role."
            }
            if (!isValidLevel(item.level)) {
                return "Invalid language level."
            }
        }
        return null
    }
}

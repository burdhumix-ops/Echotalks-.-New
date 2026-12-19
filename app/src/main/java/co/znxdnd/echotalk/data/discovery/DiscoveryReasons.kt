package co.znxdnd.echotalk.data.discovery

import co.znxdnd.echotalk.data.experience.ExperienceCatalog
import java.util.Locale

data class DiscoveryReasonInput(
    val sharedInterests: List<String> = emptyList(),
    val sharedLanguages: List<String> = emptyList(),
    val sharedConversationStyles: List<String> = emptyList(),
    val mutualFriendsCount: Int = 0,
    val isOnline: Boolean = false,
    val lastSeenAtMillis: Long? = null,
    val nowMillis: Long = System.currentTimeMillis()
)

/**
 * Formats up to 3 honest discovery reasons from shared tags, mutual-friend count,
 * and recent presence. Mutual friends are strictly count-only (never names or lists).
 */
object DiscoveryReasons {
    const val MAX_REASONS = 3
    private const val RECENTLY_ACTIVE_WINDOW_MS = 24L * 60L * 60L * 1000L

    fun format(input: DiscoveryReasonInput): List<String> {
        val reasons = mutableListOf<String>()

        val interestLabels = input.sharedInterests
            .distinct()
            .mapNotNull { id ->
                ExperienceCatalog.interests.firstOrNull { it.id == id }?.label
                    ?: id.takeIf { it.isNotBlank() }?.replace('_', ' ')
                        ?.replaceFirstChar { it.titlecase(Locale.getDefault()) }
            }
        if (interestLabels.isNotEmpty()) {
            val label = if (interestLabels.size == 1) {
                "Shared interest: ${interestLabels.first()}"
            } else {
                "Shared interests: ${interestLabels.take(2).joinToString(", ")}"
            }
            reasons.add(label)
        }

        if (input.mutualFriendsCount > 0) {
            val mutualLabel = if (input.mutualFriendsCount == 1) {
                "1 mutual friend"
            } else {
                "${input.mutualFriendsCount} mutual friends"
            }
            reasons.add(mutualLabel)
        }

        val languageCatalog = ExperienceCatalog.languages().associateBy { it.id }
        val languageLabels = input.sharedLanguages
            .distinct()
            .mapNotNull { code ->
                languageCatalog[code]?.label
                    ?: code.takeIf { it.isNotBlank() }?.let {
                        Locale.forLanguageTag(it).getDisplayLanguage(Locale.getDefault()).ifBlank { it }
                    }
            }
        if (languageLabels.isNotEmpty()) {
            reasons.add("Speaks ${languageLabels.take(2).joinToString(", ")}")
        }

        val styleLabels = input.sharedConversationStyles
            .distinct()
            .mapNotNull { id ->
                ExperienceCatalog.conversationStyles.firstOrNull { it.id == id }?.label
            }
        if (styleLabels.isNotEmpty()) {
            reasons.add("Enjoys ${styleLabels.first()}")
        }

        val recentlyActive = input.lastSeenAtMillis != null &&
            (input.nowMillis - input.lastSeenAtMillis) in 0L..RECENTLY_ACTIVE_WINDOW_MS
        if (input.isOnline) {
            reasons.add("Online now")
        } else if (recentlyActive) {
            reasons.add("Active recently")
        }

        return reasons.take(MAX_REASONS)
    }
}

package co.znxdnd.echotalk.data.discover

import co.znxdnd.echotalk.data.experience.ExperienceCatalog
import java.util.Locale

object DiscoverRules {
    const val UNDO_WINDOW_SECONDS = 5
    const val UNDO_WINDOW_MS = 5000L
    const val MAX_REASONS = 2
    const val EXPLORE_LABEL = "New to you"

    fun formatReason(reason: DiscoverReason, locale: Locale = Locale.getDefault()): String? {
        val value = reason.value?.trim() ?: ""
        return when (reason.code) {
            "shared_interest" -> {
                val label = ExperienceCatalog.interests.firstOrNull {
                    it.id.equals(value, ignoreCase = true)
                }?.label ?: value.replace('_', ' ')
                "You both enjoy $label"
            }
            "shared_language" -> {
                val langName = try {
                    val tagLocale = Locale.forLanguageTag(value)
                    val display = tagLocale.getDisplayLanguage(locale)
                    if (!display.isNullOrBlank()) {
                        display
                    } else {
                        val simpleLocale = Locale.forLanguageTag(value)
                        val simpleDisplay = simpleLocale.getDisplayLanguage(locale)
                        if (!simpleDisplay.isNullOrBlank()) simpleDisplay else value
                    }
                } catch (_: Exception) {
                    value
                }
                "You both speak $langName"
            }
            "mutual_friends" -> {
                val count = reason.count ?: reason.value?.toIntOrNull() ?: 0
                if (count == 1) {
                    "1 mutual friend"
                } else {
                    "$count mutual friends"
                }
            }
            "same_country" -> {
                val countryName = try {
                    val cLocale = Locale.Builder().setRegion(value).build()
                    val display = cLocale.getDisplayCountry(locale)
                    if (!display.isNullOrBlank()) display else value
                } catch (_: Exception) {
                    value
                }
                "Also in $countryName"
            }
            "active_week" -> {
                "Active this week"
            }
            else -> null
        }
    }

    fun isExploreCard(card: DiscoverCard): Boolean {
        return card.kind.equals("explore", ignoreCase = true)
    }

    fun getVisibleReasons(card: DiscoverCard, locale: Locale = Locale.getDefault()): List<String> {
        if (isExploreCard(card)) {
            return emptyList()
        }
        return card.reasons
            .mapNotNull { formatReason(it, locale) }
            .take(MAX_REASONS)
    }

    fun deckProgressLabel(cardsLeft: Int, totalCards: Int): String {
        return "$cardsLeft of $totalCards today"
    }
}

class HiddenListStateManager(initial: List<DiscoverHiddenPerson> = emptyList()) {
    private val _items = initial.toMutableList()
    val items: List<DiscoverHiddenPerson> get() = _items.toList()

    private var pendingUnhidden: DiscoverHiddenPerson? = null
    var isWindowOpen: Boolean = false
        private set

    fun unhide(userId: String): Boolean {
        val person = _items.find { it.userId == userId } ?: return false
        _items.removeAll { it.userId == userId }
        pendingUnhidden = person
        isWindowOpen = true
        return true
    }

    fun undo(): Boolean {
        if (!isWindowOpen || pendingUnhidden == null) return false
        val person = pendingUnhidden!!
        _items.add(0, person)
        pendingUnhidden = null
        isWindowOpen = false
        return true
    }

    fun closeWindow() {
        isWindowOpen = false
        pendingUnhidden = null
    }

    val hasPendingUndo: Boolean get() = isWindowOpen && pendingUnhidden != null
}


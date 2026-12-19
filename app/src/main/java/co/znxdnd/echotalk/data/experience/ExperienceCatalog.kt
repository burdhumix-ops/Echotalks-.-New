package co.znxdnd.echotalk.data.experience

import java.util.Locale

data class CatalogItem(val id: String, val label: String)

data class ProfileQuestion(val id: String, val text: String)

object ExperienceCatalog {

    val interests: List<CatalogItem> = listOf(
        CatalogItem("photography", "Photography"),
        CatalogItem("music", "Music"),
        CatalogItem("books", "Books"),
        CatalogItem("art_design", "Art & design"),
        CatalogItem("languages", "Languages"),
        CatalogItem("technology", "Technology"),
        CatalogItem("films", "Films & entertainment"),
        CatalogItem("travel", "Travel & culture"),
        CatalogItem("gaming", "Gaming"),
        CatalogItem("education", "Education"),
        CatalogItem("creative_writing", "Creative writing"),
        CatalogItem("science", "Science"),
        CatalogItem("lifestyle", "Lifestyle"),
        CatalogItem("fitness", "Fitness & sport"),
        CatalogItem("food", "Food & cooking"),
        CatalogItem("general", "General conversation")
    )

    val conversationStyles: List<CatalogItem> = listOf(
        CatalogItem("quick_chats", "Quick chats"),
        CatalogItem("deep_talks", "Deep conversations"),
        CatalogItem("voice_notes", "Voice notes"),
        CatalogItem("calls", "Voice and video calls"),
        CatalogItem("text_only", "Text only"),
        CatalogItem("language_practice", "Language practice")
    )

    val profileQuestions: List<ProfileQuestion> = listOf(
        ProfileQuestion("hours_topic", "What topic could you talk about for hours?"),
        ProfileQuestion("want_to_learn", "What is something you would love to learn?"),
        ProfileQuestion("place_culture", "Which place or culture would you like to understand better?"),
        ProfileQuestion("conversations_enjoy", "What kind of conversations do you enjoy?"),
        ProfileQuestion("hobby_try", "What hobby would you like to try?"),
        ProfileQuestion("skill_developing", "What is a skill you are currently developing?"),
        ProfileQuestion("communities", "What types of communities interest you?"),
        ProfileQuestion("languages_practise", "What languages would you like to practise?")
    )

    private val languageCodes = listOf(
        "en", "ur", "hi", "ar", "es", "fr", "de", "it", "pt", "ru", "tr", "zh",
        "ja", "ko", "bn", "pa", "id", "ms", "sw", "fa", "nl", "pl", "vi", "th"
    )

    /** Names come from the device's own locale data, so they show correctly in the user's language. */
    fun languages(): List<CatalogItem> = languageCodes
        .map { code ->
            val label = Locale.forLanguageTag(code).getDisplayLanguage(Locale.getDefault())
            CatalogItem(code, label.ifBlank { code })
        }
        .sortedBy { it.label }

    fun countries(): List<CatalogItem> = Locale.getISOCountries()
        .map { code ->
            val label = Locale.Builder().setRegion(code).build().getDisplayCountry(Locale.getDefault())
            CatalogItem(code, label.ifBlank { code })
        }
        .sortedBy { it.label }
}

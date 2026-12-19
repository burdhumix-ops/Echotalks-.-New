package co.znxdnd.echotalk.ui.screens.settings

data class SettingsSearchEntry(
    val id: String,
    val title: String,
    val explanation: String,
    val sectionName: String,
    val keywords: List<String>
)

object SettingsSearchIndex {
    val entries: List<SettingsSearchEntry> = listOf(
        SettingsSearchEntry(
            id = "status",
            title = "Status",
            explanation = "Set your availability, note, and who can see it",
            sectionName = "Account",
            keywords = listOf("presence", "online", "busy", "away", "do not disturb")
        ),
        SettingsSearchEntry(
            id = "account_access",
            title = "Account access & email",
            explanation = "View your sign-in method and update your email or password",
            sectionName = "Account",
            keywords = listOf("email", "password", "login", "sign in", "security")
        ),
        SettingsSearchEntry(
            id = "saved",
            title = "Saved",
            explanation = "Browse your private collections and favourites",
            sectionName = "Account",
            keywords = listOf("collections", "bookmarks", "favourites", "saved")
        ),
        SettingsSearchEntry(
            id = "languages",
            title = "Languages",
            explanation = "Choose languages you speak and languages you are learning",
            sectionName = "Account",
            keywords = listOf("language", "exchange", "speak", "learn", "partners")
        ),
        SettingsSearchEntry(
            id = "drafts",
            title = "Drafts",
            explanation = "Review and clean up unsent message, moment, and discussion drafts",
            sectionName = "Account",
            keywords = listOf("drafts", "autosave", "unsent")
        ),
        SettingsSearchEntry(
            id = "verification",
            title = "Verification",
            explanation = "Check your blue tick selfie verification status",
            sectionName = "Account",
            keywords = listOf("verified", "blue tick", "selfie", "badge")
        ),
        SettingsSearchEntry(
            id = "little_things",
            title = "Little things",
            explanation = "Choose which optional features are turned on for you",
            sectionName = "Account",
            keywords = listOf("little things", "weather", "mood board", "time capsule", "quiet room", "playlist", "seasonal", "starters", "thank")
        ),
        SettingsSearchEntry(
            id = "notifications",
            title = "Notifications",
            explanation = "Choose which messages, calls, and room updates alert you",
            sectionName = "Notifications & privacy",
            keywords = listOf("alerts", "sound", "vibration", "calls", "dms")
        ),
        SettingsSearchEntry(
            id = "privacy_data",
            title = "Privacy and data control",
            explanation = "Download your data, check what strangers see, or delete your account",
            sectionName = "Notifications & privacy",
            keywords = listOf("export", "download", "data", "what others see", "delete account")
        ),
        SettingsSearchEntry(
            id = "safety_center",
            title = "Safety center",
            explanation = "View your reports, blocked accounts, and account status",
            sectionName = "Notifications & privacy",
            keywords = listOf("safety", "reports", "blocked", "unblock", "standing", "appeal")
        ),
        SettingsSearchEntry(
            id = "appearance",
            title = "Appearance",
            explanation = "Pick your app theme, light and dark schedule, and chat bubble look",
            sectionName = "Comfort & look",
            keywords = listOf("theme", "dark", "light", "schedule", "chat", "bubbles", "text size", "density")
        ),
        SettingsSearchEntry(
            id = "quick_replies",
            title = "Quick replies",
            explanation = "Manage short saved replies that appear above your chat composer",
            sectionName = "Comfort & look",
            keywords = listOf("replies", "shortcuts", "snippets", "chat")
        ),
        SettingsSearchEntry(
            id = "my_preferences",
            title = "My preferences",
            explanation = "Update interests, conversation style, and profile question cards",
            sectionName = "Comfort & look",
            keywords = listOf("interests", "questions", "country", "discovery")
        ),
        SettingsSearchEntry(
            id = "personalization",
            title = "Motion & feel",
            explanation = "Adjust motion intensity and interactive feedback",
            sectionName = "Comfort & look",
            keywords = listOf("motion", "haptics", "sound", "animations")
        ),
        SettingsSearchEntry(
            id = "storage_drive",
            title = "Google Drive & story storage",
            explanation = "Inspect or clean up saved story files in your Drive",
            sectionName = "Comfort & look",
            keywords = listOf("drive", "stories", "storage", "cleanup")
        ),
        SettingsSearchEntry(
            id = "support",
            title = "Help and support",
            explanation = "Report a problem, suggest a feature, or open the guide",
            sectionName = "Support",
            keywords = listOf("help", "bug", "feedback", "feature", "guide", "support")
        )
    )

    fun search(query: String): List<SettingsSearchEntry> {
        val clean = query.trim().lowercase()
        if (clean.isEmpty()) return emptyList()
        return entries.filter { entry ->
            entry.title.lowercase().contains(clean) ||
                entry.keywords.any { it.lowercase().contains(clean) }
        }
    }
}

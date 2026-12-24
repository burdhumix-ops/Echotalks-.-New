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
            explanation = "Choose languages you speak, learn, and manage offline translation packs",
            sectionName = "Account",
            keywords = listOf("language", "exchange", "speak", "learn", "partners", "translate", "offline translation", "language packs", "mobile data")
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
            id = "chats",
            title = "Chats & Messages",
            explanation = "Read receipts, typing indicators, timestamps, and media downloads",
            sectionName = "Communication & privacy",
            keywords = listOf("chats", "read receipts", "typing indicators", "timestamps", "media", "cache")
        ),
        SettingsSearchEntry(
            id = "storage_local",
            title = "Local storage & cache",
            explanation = "Inspect SQLite chat storage, cached music, offline outbox, and cached media",
            sectionName = "Comfort & look",
            keywords = listOf("storage", "local", "cache", "sqlite", "cleanup", "cached music", "music cache")
        ),
        SettingsSearchEntry(
            id = "music_background",
            title = "Keep music playing in the background",
            explanation = "Keep active music playing with notification controls when you switch apps",
            sectionName = "Communication & privacy",
            keywords = listOf("music", "background", "playback", "notification", "audio")
        ),
        SettingsSearchEntry(
            id = "open_settings_on_launch",
            title = "Open Settings when I open the app",
            explanation = "Start EchoTalk directly on the Settings tab when opening the app",
            sectionName = "Communication & privacy",
            keywords = listOf("settings", "launch", "startup", "home tab", "default tab", "open")
        ),
        SettingsSearchEntry(
            id = "storage_drive",
            title = "Story files cleanup",
            explanation = "Inspect or clean up story media files",
            sectionName = "Comfort & look",
            keywords = listOf("stories", "storage", "cleanup")
        ),
        SettingsSearchEntry(
            id = "support",
            title = "Help and support",
            explanation = "Report a problem, suggest a feature, or open the guide",
            sectionName = "Support",
            keywords = listOf("help", "bug", "feedback", "feature", "guide", "support")
        ),
        SettingsSearchEntry(
            id = "high_contrast_accessibility",
            title = "High contrast accessibility",
            explanation = "Boost text and surface contrast across themes for comfortable reading",
            sectionName = "Comfort & look",
            keywords = listOf("accessibility", "high contrast", "wcag", "readability", "vision", "large text")
        )
    )

    fun search(query: String): List<SettingsSearchEntry> {
        val clean = query.trim().lowercase()
        if (clean.isEmpty()) return emptyList()
        val tokens = clean.split(Regex("\\s+")).filter { it.isNotEmpty() }
        return entries.filter { entry ->
            val titleLower = entry.title.lowercase()
            val keywordsLower = entry.keywords.map { it.lowercase() }
            if (titleLower.contains(clean) || keywordsLower.any { it.contains(clean) }) {
                true
            } else {
                val haystack = buildString {
                    append(titleLower)
                    append(' ')
                    append(entry.explanation.lowercase())
                    append(' ')
                    append(entry.sectionName.lowercase())
                    append(' ')
                    append(keywordsLower.joinToString(" "))
                }
                tokens.all { token -> haystack.contains(token) }
            }
        }
    }
}

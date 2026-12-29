package co.znxdnd.echotalk.ui.screens.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AppSettingsAlt
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Drafts
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.ui.graphics.vector.ImageVector
import co.znxdnd.echotalk.companion.identity.CompanionIdentity

/** Exact required Settings hub section order (Section 4). */
enum class SettingsSection(val title: String, val adminOnly: Boolean = false) {
    ACCOUNT_AND_PROFILE("Account and profile"),
    PRIVACY_AND_SAFETY("Privacy and safety"),
    NOTIFICATIONS("Notifications"),
    CHATS("Chats"),
    MUSIC_AND_AUDIO("Music and audio"),
    DISCOVER("Discover"),
    AIDEN("Aiden"),
    ROOMS_AND_CALLS("Rooms and calls"),
    CUSTOMIZATION("Customization"),
    APPEARANCE_AND_THEMES("Appearance and themes"),
    LANGUAGES_AND_TRANSLATION("Languages and translation"),
    PREMIUM("Premium"),
    STORAGE_AND_DATA("Storage and data"),
    HELP_AND_ABOUT("Help and about"),
    ADMINISTRATION("Administration", adminOnly = true)
}

enum class RegistryVisibility {
    EVERYONE,
    ADMIN
}

data class SettingsRegistryEntry(
    val id: String,
    val title: String,
    val description: String,
    val icon: ImageVector,
    val section: SettingsSection,
    val route: String,
    val visibility: RegistryVisibility = RegistryVisibility.EVERYONE,
    val keywords: List<String> = emptyList(),
    val testTag: String? = null
)

/**
 * Single registry driving the Settings Hub layout and search.
 * Every bottom-bar destination, customization category, and setting stays reachable.
 */
object SettingsRegistry {

    val entries: List<SettingsRegistryEntry> = listOf(
        // 1. Account and profile
        SettingsRegistryEntry(
            id = "account_access",
            title = "Account & profile",
            description = "Sign-in methods, email, phone, password and linked accounts",
            icon = Icons.Default.Person,
            section = SettingsSection.ACCOUNT_AND_PROFILE,
            route = "account",
            keywords = listOf("account", "email", "phone", "google", "password", "linked", "username", "profile")
        ),
        SettingsRegistryEntry(
            id = "status",
            title = "Status & presence",
            description = "Set your availability, note and who can see it",
            icon = Icons.Default.VerifiedUser,
            section = SettingsSection.ACCOUNT_AND_PROFILE,
            route = "action:status",
            keywords = listOf("status", "presence", "online", "busy", "away")
        ),
        SettingsRegistryEntry(
            id = "saved",
            title = "Saved collections",
            description = "Browse private collections, bookmarks and favourites",
            icon = Icons.Default.Bookmark,
            section = SettingsSection.ACCOUNT_AND_PROFILE,
            route = "action:saved",
            keywords = listOf("saved", "collections", "bookmarks", "favourites")
        ),
        SettingsRegistryEntry(
            id = "drafts",
            title = "Drafts",
            description = "Review and clean up unsent message and post drafts",
            icon = Icons.Default.Drafts,
            section = SettingsSection.ACCOUNT_AND_PROFILE,
            route = "action:drafts",
            keywords = listOf("drafts", "unsent", "autosave")
        ),
        SettingsRegistryEntry(
            id = "verification",
            title = "Verification badge",
            description = "Check your blue tick selfie verification status",
            icon = Icons.Default.GppGood,
            section = SettingsSection.ACCOUNT_AND_PROFILE,
            route = "action:verification",
            keywords = listOf("verification", "verified", "blue tick", "badge")
        ),

        // 2. Privacy and safety
        SettingsRegistryEntry(
            id = "privacy",
            title = "Privacy and safety",
            description = "Findability, ghost mode, app lock and discovery visibility",
            icon = Icons.Default.Lock,
            section = SettingsSection.PRIVACY_AND_SAFETY,
            route = "privacy",
            keywords = listOf("privacy", "findable", "email", "username", "ghost", "pin", "biometric", "lock")
        ),
        SettingsRegistryEntry(
            id = "safety_center",
            title = "Safety center",
            description = "Reports, blocked accounts and account standing",
            icon = Icons.Default.GppGood,
            section = SettingsSection.PRIVACY_AND_SAFETY,
            route = "action:safety_center",
            keywords = listOf("safety", "reports", "blocked", "unblock", "appeal")
        ),
        SettingsRegistryEntry(
            id = "privacy_data",
            title = "Data & privacy controls",
            description = "Export your data, check visibility or manage deletion",
            icon = Icons.Default.Policy,
            section = SettingsSection.PRIVACY_AND_SAFETY,
            route = "action:privacy_data",
            keywords = listOf("export", "download", "data", "delete account")
        ),

        // 3. Notifications
        SettingsRegistryEntry(
            id = "notifications",
            title = "Notifications & haptics",
            description = "Messages, room invites, missed calls, sounds and vibration",
            icon = Icons.Default.Notifications,
            section = SettingsSection.NOTIFICATIONS,
            route = "notifications",
            keywords = listOf("notifications", "alerts", "sound", "vibration", "haptics", "push")
        ),

        // 4. Chats
        SettingsRegistryEntry(
            id = "chats",
            title = "Chats & messages",
            description = "Read receipts, typing indicators, quick replies and media",
            icon = Icons.AutoMirrored.Filled.Chat,
            section = SettingsSection.CHATS,
            route = "chats",
            keywords = listOf("chats", "messages", "dm", "receipts", "typing", "quick replies", "timestamps")
        ),

        // 5. Music and audio
        SettingsRegistryEntry(
            id = "music_background",
            title = "Music & background audio",
            description = "Keep music playing with notification controls when switching apps",
            icon = Icons.Default.MusicNote,
            section = SettingsSection.MUSIC_AND_AUDIO,
            route = "chats",
            keywords = listOf("music", "audio", "background", "playback", "soundscape", "player")
        ),

        // 6. Discover
        SettingsRegistryEntry(
            id = "discover_prefs",
            title = "Discover preferences",
            description = "Hidden topics, community visibility and feed controls",
            icon = Icons.Default.Explore,
            section = SettingsSection.DISCOVER,
            route = "account",
            keywords = listOf("discover", "feed", "moments", "forums", "communities", "explore")
        ),

        // 7. Aiden
        SettingsRegistryEntry(
            id = "aiden_character",
            title = CompanionIdentity.DISPLAY_NAME,
            description = "Companion appearance, behavior and interactive overlay",
            icon = Icons.Default.AutoAwesome,
            section = SettingsSection.AIDEN,
            route = "aiden_character",
            keywords = listOf("aiden", "companion", "character", "assistant", "overlay")
        ),
        SettingsRegistryEntry(
            id = "ruby_companion",
            title = "Ruby (Companion)",
            description = "Echo Hill 3D companion, daily hello, motion and reset",
            icon = Icons.Default.AutoAwesome,
            section = SettingsSection.AIDEN,
            route = "ruby_companion",
            keywords = listOf("ruby", "companion", "3d", "echo hill", "character", "quiet hours"),
            testTag = "settings_ruby_companion_row"
        ),

        // 8. Rooms and calls
        SettingsRegistryEntry(
            id = "rooms",
            title = "Rooms and voice calls",
            description = "Stage invites, incoming calls, spatial audio and mic access",
            icon = Icons.Default.Phone,
            section = SettingsSection.ROOMS_AND_CALLS,
            route = "rooms",
            keywords = listOf("rooms", "voice", "calls", "stage", "spatial", "mic", "microphone")
        ),

        // 9. Customization
        SettingsRegistryEntry(
            id = "customization",
            title = "Customization",
            description = "Navigation bar, weather effects, companion and app icon",
            icon = Icons.Default.Tune,
            section = SettingsSection.CUSTOMIZATION,
            route = "customization",
            keywords = listOf("customization", "customize", "dashboard", "features"),
            testTag = "settings_customization_row"
        ),
        SettingsRegistryEntry(
            id = "nav_editor",
            title = "Navigation bar",
            description = "Reorder and show or hide bottom bar destinations",
            icon = Icons.Default.ViewCarousel,
            section = SettingsSection.CUSTOMIZATION,
            route = "nav_editor",
            keywords = listOf("navigation", "bar", "tabs", "bottom bar", "more")
        ),
        SettingsRegistryEntry(
            id = "weather_effects",
            title = "Weather effects",
            description = "Ambient rain, snow, clouds and subtle screen atmosphere",
            icon = Icons.Default.WbSunny,
            section = SettingsSection.CUSTOMIZATION,
            route = "weather_effects",
            keywords = listOf("weather", "rain", "snow", "effects", "atmosphere")
        ),
        SettingsRegistryEntry(
            id = "app_icon",
            title = "App icon",
            description = "Choose an alternate launcher icon style",
            icon = Icons.Default.AppSettingsAlt,
            section = SettingsSection.CUSTOMIZATION,
            route = "app_icon",
            keywords = listOf("icon", "launcher", "logo", "app icon")
        ),

        // 10. Appearance and themes
        SettingsRegistryEntry(
            id = "appearance",
            title = "Appearance & themes",
            description = "Black default, live smoke themes, fonts and high contrast",
            icon = Icons.Default.Palette,
            section = SettingsSection.APPEARANCE_AND_THEMES,
            route = "appearance",
            keywords = listOf("theme", "themes", "appearance", "black", "live", "smoke", "dark", "light", "contrast", "font")
        ),
        SettingsRegistryEntry(
            id = "performance",
            title = "Performance & motion",
            description = "Rendering profiles, reduce motion, UI sounds and haptics",
            icon = Icons.Default.Speed,
            section = SettingsSection.APPEARANCE_AND_THEMES,
            route = "performance",
            keywords = listOf("performance", "motion", "reduce motion", "animations", "battery", "fps")
        ),
        SettingsRegistryEntry(
            id = "chess",
            title = "Chess & arcade",
            description = "Board material, piece sets, speed and game haptics",
            icon = Icons.Default.Extension,
            section = SettingsSection.APPEARANCE_AND_THEMES,
            route = "chess",
            keywords = listOf("chess", "arcade", "games", "board", "pieces")
        ),

        // 11. Languages and translation
        SettingsRegistryEntry(
            id = "languages",
            title = "Languages & translation",
            description = "Spoken languages, learning pairs and offline packs",
            icon = Icons.Default.Translate,
            section = SettingsSection.LANGUAGES_AND_TRANSLATION,
            route = "action:languages",
            keywords = listOf("languages", "translation", "translate", "offline packs", "exchange")
        ),

        // 12. Premium
        SettingsRegistryEntry(
            id = "premium",
            title = "Premium",
            description = "Live translation, higher limits and custom app icons",
            icon = Icons.Default.Star,
            section = SettingsSection.PREMIUM,
            route = "premium",
            keywords = listOf("premium", "subscription", "plan", "upgrade", "billing")
        ),

        // 13. Storage and data
        SettingsRegistryEntry(
            id = "manage_storage",
            title = "Story storage",
            description = "Manage cloud story media files and free up space",
            icon = Icons.Default.CloudQueue,
            section = SettingsSection.STORAGE_AND_DATA,
            route = "manage_storage",
            keywords = listOf("storage", "drive", "stories", "cloud", "space")
        ),
        SettingsRegistryEntry(
            id = "storage",
            title = "Local storage & cache",
            description = "Chat cache, cached music, offline outbox and cleanup",
            icon = Icons.Default.Folder,
            section = SettingsSection.STORAGE_AND_DATA,
            route = "storage",
            keywords = listOf("local", "cache", "sqlite", "offline", "outbox", "cleanup")
        ),

        // 14. Help and about
        SettingsRegistryEntry(
            id = "help",
            title = "Help and about",
            description = "Guide, FAQ, bug reports, privacy policy and app version",
            icon = Icons.AutoMirrored.Filled.HelpOutline,
            section = SettingsSection.HELP_AND_ABOUT,
            route = "help",
            keywords = listOf("help", "about", "faq", "guide", "bug", "support", "terms", "version")
        ),

        // 15. Administration (admin only)
        SettingsRegistryEntry(
            id = "admin_discover_toggle",
            title = "Discover feed control",
            description = "Enable or pause public Discover feed visibility",
            icon = Icons.Default.AdminPanelSettings,
            section = SettingsSection.ADMINISTRATION,
            route = "admin:discover",
            visibility = RegistryVisibility.ADMIN,
            keywords = listOf("admin", "administration", "discover", "moderation")
        ),
        SettingsRegistryEntry(
            id = "owner",
            title = "Owner command center",
            description = "Safety vault, verification review and system tools",
            icon = Icons.Default.AdminPanelSettings,
            section = SettingsSection.ADMINISTRATION,
            route = "owner",
            visibility = RegistryVisibility.ADMIN,
            keywords = listOf("owner", "admin", "vault", "verification review", "safety")
        )
    )

    fun visibleEntries(isAdmin: Boolean): List<SettingsRegistryEntry> =
        entries.filter { it.visibility == RegistryVisibility.EVERYONE || isAdmin }

    fun entriesBySection(isAdmin: Boolean): List<Pair<SettingsSection, List<SettingsRegistryEntry>>> =
        SettingsSection.entries.mapNotNull { section ->
            if (section.adminOnly && !isAdmin) return@mapNotNull null
            val sectionEntries = visibleEntries(isAdmin).filter { it.section == section }
            if (sectionEntries.isEmpty()) null else section to sectionEntries
        }

    fun search(query: String, isAdmin: Boolean): List<SettingsRegistryEntry> {
        val clean = query.trim().lowercase()
        if (clean.isEmpty()) return emptyList()
        val tokens = clean.split(Regex("\\s+")).filter { it.isNotEmpty() }
        return visibleEntries(isAdmin).filter { entry ->
            val titleLower = entry.title.lowercase()
            val descLower = entry.description.lowercase()
            val sectionLower = entry.section.title.lowercase()
            val keywordsLower = entry.keywords.map { it.lowercase() }
            if (titleLower.contains(clean) || keywordsLower.any { it.contains(clean) }) {
                true
            } else {
                val haystack = buildString {
                    append(titleLower).append(' ')
                    append(descLower).append(' ')
                    append(sectionLower).append(' ')
                    append(keywordsLower.joinToString(" "))
                }
                tokens.all { token -> haystack.contains(token) }
            }
        }
    }
}

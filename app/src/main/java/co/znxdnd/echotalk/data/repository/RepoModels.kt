package co.znxdnd.echotalk.data.repository

import co.znxdnd.echotalk.data.model.ChatRoom
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.remote.ProfileDto
import co.znxdnd.echotalk.data.remote.UserPreferencesDto

enum class SessionMode {
    SIGNED_OUT,
    AUTHENTICATED,
    DEBUG_DEMO_PREVIEW
}

enum class CrewLoadState {
    IDLE,
    LOADING,
    LOADED,
    ERROR
}

internal data class HydrationBundle(
    val rooms: Result<List<ChatRoom>>,
    val prefs: Result<UserPreferencesDto?>,
    val privacy: Result<ProfileDto?>,
    val blocked: Result<Set<String>>,
    val flags: Result<Pair<Set<String>, Set<String>>>
)

enum class AppTheme(val id: String, val displayName: String, val description: String) {
    CLASSIC("classic", "Classic Light", "Off-white #F8F9FA, soft elevated white cards, sapphire accents"),
    IOS_GLASS("ios_glass", "iOS Glassmorphism", "Frosted ice blue #E4EEFA, crisp white cards, sapphire accent"),
    WARM_SAND("warm_sand", "Warm Sand & Cream", "Warm cream #F9EEDD, sunlit alabaster cards, terracotta accent"),
    MIDNIGHT_EMERALD("midnight_emerald", "Midnight Emerald", "Deep pine #06160F, spruce surface cards, glowing emerald accent"),
    OBSIDIAN("obsidian", "Obsidian OLED", "Carbon slate #1C1C20, charcoal surfaces, vibrant tangerine accent"),
    VELVET_ROSE_GOLD("velvet_rose_gold", "Velvet Rose Gold", "Deep wine #1C0A12, plum velvet cards, rose gold & warm champagne"),
    MIDNIGHT_SLATE("midnight_slate", "Midnight Slate", "Deep Slate #0F172A, Cool Steel Charcoal #1E293B, Ice Cyan & Silver Accents"),
    PINK_BLUSH("pink_blush", "Pink Blush & Rose", "Soft blush #FFECF4, crisp porcelain cards, vivid rose berry accent"),
    MINT_GLOW("mint_glow", "Mint Glow", "Deep jade night #052020, frosted seafoam cards, electric mint accent"),
    MINT_GLOW_LIVE("mint_glow_live", "Mint Glow Live", "Animated full-screen drifting mint smoke over translucent jade glass"),
    AURORA_BLOOM("aurora_bloom", "Aurora Bloom", "Luminous Aqua #72CDBB, soft rose #F2A6C7, lavender & deep violet #7867D8"),
    AURORA_PULSE("aurora_pulse", "Aurora Pulse", "Living full-screen turquoise, cyan, electric blue, violet & magenta liquid gradient"),
    SPECIAL_AIKO("special_aiko", "Aiko", "Blush pink and silver lilac, soft pastel glow"),
    SPECIAL_WEB("special_web", "Ichiro", "Midnight plum and lavender, spider-web shimmer"),
    BLACK("black", "Black", "Pure black #000000 background with crisp white text"),
    EMBER_SMOKE("ember_smoke", "Ember Smoke", "Animated ember smoke over deep obsidian coal"),
    OCEAN_HAZE("ocean_haze", "Ocean Haze", "Animated deep sea haze with luminous cyan currents"),
    VIOLET_DUSK("violet_dusk", "Violet Dusk", "Animated twilight violet mist over midnight ink"),
    FOREST_MIST("forest_mist", "Forest Mist", "Animated emerald pine mist over night moss"),
    ROSE_CLOUD("rose_cloud", "Rose Cloud", "Animated velvet rose cloud over deep burgundy")
}

enum class ChatBackgroundPreset(
    val id: String,
    val displayName: String,
    val previewEmoji: String,
    val gradientColors: List<Long>? = null,
    val imageUrl: String? = null,
    val scrimAlpha: Float = 0.45f
) {
    DEFAULT("default", "Clean Theme", "✨", null, null, 0.0f),
    ROSE_GOLD("rose_gold", "Rose Gold Sunset", "🌅", listOf(0xFF2A0845, 0xFF6441A5, 0xFFE8A5C8), null, 0.40f),
    MIDNIGHT_NEBULA("midnight_nebula", "Midnight Nebula", "🌌", listOf(0xFF0B0C10, 0xFF1F2833, 0xFF45A29E), null, 0.45f),
    EMERALD_AURORA("emerald_aurora", "Emerald Aurora", "✨", listOf(0xFF051923, 0xFF003554, 0xFF00A896), null, 0.45f),
    CYBER_VIOLET("cyber_violet", "Cyber Violet", "🔮", listOf(0xFF12072B, 0xFF280B45, 0xFF6A0572), null, 0.45f),
    BLURRED_CITY("blurred_city", "Blurred Cityscape", "🏙️", null, "https://images.unsplash.com/photo-1514565131-fce0801e5785?w=1000&auto=format&fit=crop&q=80", 0.55f),
    BLURRED_STUDIO("blurred_studio", "Acoustic Studio", "🎙️", null, "https://images.unsplash.com/photo-1598488035139-bdbb2231ce04?w=1000&auto=format&fit=crop&q=80", 0.55f),
    BLURRED_NEON("blurred_neon", "Neon Loft", "🌃", null, "https://images.unsplash.com/photo-1509198397868-475647b2a1e5?w=1000&auto=format&fit=crop&q=80", 0.55f)
}

data class OwnerPreviewSession(
    val realOwner: User,
    val previewedUser: User,
    val snapshotTheme: AppTheme,
    val snapshotBackground: ChatBackgroundPreset,
    val startedAtMillis: Long = System.currentTimeMillis()
)

data class PendingSyncItem(
    val id: String = "sync-${System.currentTimeMillis()}",
    val type: String,
    val payloadDesc: String,
    val timestamp: Long = System.currentTimeMillis()
)

package co.znxdnd.echotalk.premium

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

enum class AppIconChoice(val alias: String, val label: String, val requiresPremium: Boolean) {
    DEFAULT("IconDefault", "Default", false),
    GOLD("IconGold", "Gold", true),
    NIGHT("IconNight", "Night", true),
    ROSE("IconRose", "Rose", true),
    AURORA("IconAurora", "Aurora", true),
    OBSIDIAN("IconObsidian", "Obsidian", true)
}

fun applyAppIcon(context: Context, choice: AppIconChoice) {
    val pm = context.packageManager
    val packageName = context.packageName
    AppIconChoice.entries.forEach { option ->
        pm.setComponentEnabledSetting(
            ComponentName(packageName, "co.znxdnd.echotalk.${option.alias}"),
            if (option == choice) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP
        )
    }
}

enum class PremiumFeature {
    COMPANION_EXTRAS,
    PREMIUM_ICONS,
    LIVE_TRANSLATION,
    PREMIUM_PACKS
}

fun Entitlements.unlocks(feature: PremiumFeature): Boolean = when (feature) {
    PremiumFeature.COMPANION_EXTRAS,
    PremiumFeature.PREMIUM_ICONS,
    PremiumFeature.LIVE_TRANSLATION,
    PremiumFeature.PREMIUM_PACKS -> isPremium
}

object PremiumCatalog {
    val freeReactions: List<String> = listOf("👍", "❤️", "😂", "😮", "😢", "🙏")

    val extraReactions: List<String> = listOf(
        "🔥", "✨", "🎉", "💯", "😍", "🤔", "👏",
        "🥳", "😎", "🤩", "🫶", "🌟", "💫", "🎶"
    )

    val allReactions: List<String> = freeReactions + extraReactions

    fun availableReactions(entitlements: Entitlements): List<String> =
        allReactions.take(entitlements.limit(LimitKey.REACTIONS).coerceAtLeast(freeReactions.size))

    data class StickerPackMeta(
        val id: String,
        val title: String,
        val emojis: List<String>,
        val isPremium: Boolean
    )

    val bundledStickerPacks: List<StickerPackMeta> = listOf(
        StickerPackMeta("classic", "Classic", listOf("😀", "😄", "😊", "😉", "😎"), false),
        StickerPackMeta("hearts", "Hearts", listOf("❤️", "🧡", "💛", "💚", "💙"), false),
        StickerPackMeta("hands", "Hands", listOf("👍", "👏", "🙌", "🤝", "🫶"), false),
        StickerPackMeta("weather", "Weather", listOf("❄️", "🍁", "🌧️", "🌼", "🌞"), false),
        StickerPackMeta("music", "Music", listOf("🎵", "🎶", "🎧", "🎸", "🎹"), false),
        StickerPackMeta("sparkle", "Sparkle", listOf("✨", "🌟", "💫", "⭐", "🔥"), true),
        StickerPackMeta("celebrate", "Celebrate", listOf("🎉", "🎊", "🥳", "🎁", "🎈"), true),
        StickerPackMeta("nature", "Nature", listOf("🌿", "🌸", "🌺", "🍀", "🌙"), true),
        StickerPackMeta("cozy", "Cozy", listOf("☕", "🍵", "🧸", "🕯️", "📖"), true),
        StickerPackMeta("space", "Space", listOf("🚀", "🪐", "🌌", "☄️", "🛸"), true)
    )

    fun availableStickerPacks(entitlements: Entitlements): List<StickerPackMeta> {
        val cap = entitlements.limit(LimitKey.STICKER_SETS).coerceAtLeast(1)
        val filtered = if (entitlements.isPremium) bundledStickerPacks
        else bundledStickerPacks.filter { !it.isPremium }
        return filtered.take(cap)
    }

    fun allowedCustomThemes(entitlements: Entitlements): Int =
        entitlements.limit(LimitKey.CUSTOM_THEMES)
}

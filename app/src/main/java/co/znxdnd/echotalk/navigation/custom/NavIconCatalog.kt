package co.znxdnd.echotalk.navigation.custom

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Gamepad
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.ui.graphics.vector.ImageVector
import co.znxdnd.echotalk.ui.components.NavTab

data class NavIconVariant(
    val key: String,
    val selected: ImageVector,
    val unselected: ImageVector,
    val label: String = key.replaceFirstChar { it.uppercase() }
)

data class NavTabSpec(
    val id: String,
    val label: String,
    val variants: List<NavIconVariant>
) {
    fun iconFor(key: String, selected: Boolean): ImageVector {
        val variant = variants.firstOrNull { it.key == key } ?: variants.first()
        return if (selected) variant.selected else variant.unselected
    }
}

object NavIconCatalog {
    fun specs(tabs: List<NavTab>): Map<String, NavTabSpec> = tabs.associate { tab ->
        tab.id to NavTabSpec(tab.id, tab.label, variantsFor(tab.id))
    }

    fun variantsFor(id: String): List<NavIconVariant> = when (id) {
        "profile" -> listOf(
            NavIconVariant("filled", Icons.Filled.Person, Icons.Outlined.Person, "Person"),
            NavIconVariant("account", Icons.Filled.AccountCircle, Icons.Outlined.AccountCircle, "Circle"),
            NavIconVariant("badge", Icons.Filled.Badge, Icons.Outlined.Badge, "Card")
        )
        "dms", "chats" -> listOf(
            NavIconVariant("filled", Icons.Filled.Forum, Icons.Outlined.Forum, "Forum"),
            NavIconVariant("chat", Icons.AutoMirrored.Filled.Chat, Icons.AutoMirrored.Outlined.Chat, "Chat"),
            NavIconVariant("bubble", Icons.Filled.ChatBubble, Icons.Outlined.ChatBubbleOutline, "Bubble")
        )
        "discover" -> listOf(
            NavIconVariant("filled", Icons.Filled.Explore, Icons.Outlined.Explore, "Explore"),
            NavIconVariant("groups", Icons.Filled.Groups, Icons.Outlined.Groups, "Groups"),
            NavIconVariant("person", Icons.Filled.Person, Icons.Outlined.Person, "People")
        )
        "rooms" -> listOf(
            NavIconVariant("filled", Icons.Filled.Radio, Icons.Outlined.Radio, "Radio"),
            NavIconVariant("headphones", Icons.Filled.Headphones, Icons.Outlined.Headphones, "Audio"),
            NavIconVariant("wave", Icons.Filled.GraphicEq, Icons.Outlined.GraphicEq, "Wave")
        )
        "arcade" -> listOf(
            NavIconVariant("filled", Icons.Filled.SportsEsports, Icons.Outlined.SportsEsports, "Controller"),
            NavIconVariant("gamepad", Icons.Filled.Gamepad, Icons.Outlined.Gamepad, "Pad"),
            NavIconVariant("puzzle", Icons.Filled.Extension, Icons.Outlined.Extension, "Puzzle")
        )
        "ai" -> listOf(
            NavIconVariant("filled", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome, "Sparkles"),
            NavIconVariant("bot", Icons.Filled.SmartToy, Icons.Outlined.SmartToy, "Bot"),
            NavIconVariant("brain", Icons.Filled.Psychology, Icons.Outlined.Psychology, "Mind")
        )
        "settings" -> listOf(
            NavIconVariant("filled", Icons.Filled.Settings, Icons.Outlined.Settings, "Gear"),
            NavIconVariant("tune", Icons.Filled.Tune, Icons.Outlined.Tune, "Tune"),
            NavIconVariant("more", Icons.Filled.MoreHoriz, Icons.Outlined.MoreHoriz, "More")
        )
        else -> listOf(NavIconVariant("filled", Icons.Filled.Circle, Icons.Outlined.Circle, "Dot"))
    }
}

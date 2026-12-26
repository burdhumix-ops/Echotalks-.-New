package co.znxdnd.echotalk.ui.components.part6

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.companion.identity.CompanionIdentity
import co.znxdnd.echotalk.ui.components.design.ECardSurface
import co.znxdnd.echotalk.ui.components.design.EPrimaryButton
import co.znxdnd.echotalk.ui.components.design.ESectionHeader
import co.znxdnd.echotalk.ui.theme.EchoSpacing

data class CustomizationCategory(
    val id: String,
    val title: String,
    val description: String,
    val icon: ImageVector,
    val destination: CustomizationDestination
)

sealed interface CustomizationDestination {
    data object NavigationBar : CustomizationDestination
    data object WeatherEffects : CustomizationDestination
    data object Personalization : CustomizationDestination
    data object AppIcon : CustomizationDestination
    data class ExistingSettings(val anchor: String) : CustomizationDestination
}

data class AppFeatures(
    val character: Boolean,
    val notifications: Boolean,
    val themes: Boolean,
    val animations: Boolean,
    val appIcon: Boolean = false,
    val personalization: Boolean = false
)

fun availableCategories(features: AppFeatures): List<CustomizationCategory> = buildList {
    add(
        CustomizationCategory(
            id = "nav",
            title = "Navigation Bar",
            description = "Size, icons and order",
            icon = Icons.Default.Tune,
            destination = CustomizationDestination.NavigationBar
        )
    )
    add(
        CustomizationCategory(
            id = "weather",
            title = "Weather Effects",
            description = "Emoji effects and ${CompanionIdentity.DISPLAY_NAME}'s reactions",
            icon = Icons.Default.AcUnit,
            destination = CustomizationDestination.WeatherEffects
        )
    )
    if (features.character) {
        add(
            CustomizationCategory(
                id = "aiden",
                title = CompanionIdentity.DISPLAY_NAME,
                description = "Dance, climb and sounds",
                icon = Icons.Default.Pets,
                destination = CustomizationDestination.ExistingSettings("character")
            )
        )
    }
    if (features.notifications) {
        add(
            CustomizationCategory(
                id = "notifications",
                title = "Notifications",
                description = "Sounds, previews and quiet hours",
                icon = Icons.Default.Notifications,
                destination = CustomizationDestination.ExistingSettings("notifications")
            )
        )
    }
    if (features.themes) {
        add(
            CustomizationCategory(
                id = "themes",
                title = "Appearance and Themes",
                description = "Themes, colours and wallpapers",
                icon = Icons.Default.Palette,
                destination = CustomizationDestination.ExistingSettings("themes")
            )
        )
    }
    if (features.animations) {
        add(
            CustomizationCategory(
                id = "animations",
                title = "Animations",
                description = "Normal, reduced or off",
                icon = Icons.Default.Animation,
                destination = CustomizationDestination.ExistingSettings("animations")
            )
        )
    }
    if (features.personalization) {
        add(
            CustomizationCategory(
                id = "personalization",
                title = "Personalization",
                description = "Custom themes, fonts, quick replies & display",
                icon = Icons.Default.Palette,
                destination = CustomizationDestination.Personalization
            )
        )
    }
    if (features.appIcon) {
        add(
            CustomizationCategory(
                id = "app_icon",
                title = "App Icon",
                description = "Default, Gold, Night, Rose, Aurora & Obsidian",
                icon = Icons.Default.Apps,
                destination = CustomizationDestination.AppIcon
            )
        )
    }
}

@Composable
fun SettingsCustomizationRow(
    onOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onOpen)
            .padding(horizontal = EchoSpacing.lg, vertical = EchoSpacing.sm)
            .testTag("settings_customization_row"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(EchoSpacing.lg))
        Column(modifier = Modifier.weight(1f)) {
            Text("Customization", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                text = "Navigation bar, weather effects and more",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(Icons.Default.ChevronRight, contentDescription = null)
    }
}

@Composable
fun CustomizationDashboardPage(
    features: AppFeatures,
    onSelect: (CustomizationDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val categories = availableCategories(features)
    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("customization_dashboard"),
        contentPadding = PaddingValues(EchoSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(EchoSpacing.sm)
    ) {
        items(categories, key = { it.id }) { category ->
            val interactionSource = remember { MutableInteractionSource() }
            val isPressed by interactionSource.collectIsPressedAsState()
            val scale by animateFloatAsState(
                targetValue = if (isPressed) 0.97f else 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "custCardScale_${category.id}"
            )
            ECardSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .clickable(interactionSource = interactionSource, indication = null) {
                        onSelect(category.destination)
                    }
                    .testTag("customization_category_${category.id}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .padding(horizontal = EchoSpacing.lg, vertical = EchoSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(category.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(EchoSpacing.lg))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(category.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        Text(
                            text = category.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(Icons.Default.ChevronRight, contentDescription = null)
                }
            }
        }
    }
}

/**
 * Character settings screen for Aiden.
 * This is the single controlled place in the entire app where the full name line appears.
 */
@Composable
fun AidenCharacterSettingsPage(
    onOpenStudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("aiden_character_settings_page"),
        contentPadding = PaddingValues(EchoSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(EchoSpacing.md)
    ) {
        item { ESectionHeader(title = CompanionIdentity.DISPLAY_NAME) }
        item {
            ECardSurface(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .padding(horizontal = EchoSpacing.lg, vertical = EchoSpacing.md),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Full name", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = CompanionIdentity.FULL_NAME,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.testTag("aiden_full_name_value")
                    )
                }
            }
        }
        item {
            EPrimaryButton(
                text = "Open ${CompanionIdentity.DISPLAY_NAME} Studio",
                onClick = onOpenStudio,
                modifier = Modifier.fillMaxWidth().testTag("open_aiden_studio_button")
            )
        }
    }
}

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.companion.identity.CompanionIdentity
import co.znxdnd.echotalk.ui.components.design.EPrimaryButton
import co.znxdnd.echotalk.ui.screens.settings.SettingsGroupCard
import co.znxdnd.echotalk.ui.screens.settings.SettingsGroupedNavRow
import co.znxdnd.echotalk.ui.screens.settings.SettingsRowDivider
import co.znxdnd.echotalk.ui.screens.settings.SettingsSectionTitle
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.EchoSpacing
import co.znxdnd.echotalk.ui.theme.activeSpecialTextPrimary
import co.znxdnd.echotalk.ui.theme.activeSpecialTextSecondary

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
            .heightIn(min = 52.dp)
            .clickable(onClick = onOpen)
            .padding(horizontal = 16.dp, vertical = 11.dp)
            .testTag("settings_customization_row"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(EchoSpacing.lg))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Customization",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = activeSpecialTextPrimary()
            )
            Text(
                text = "Navigation bar, weather effects and more",
                style = MaterialTheme.typography.bodySmall,
                color = activeSpecialTextSecondary()
            )
        }
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = activeSpecialTextSecondary())
    }
}

@Composable
fun CustomizationDashboardPage(
    features: AppFeatures,
    onSelect: (CustomizationDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val categories = availableCategories(features)
    val primaryGroupIds = setOf("nav", "weather", "aiden")
    val interfaceGroupIds = setOf("themes", "personalization", "app_icon", "animations")
    val primaryCategories = categories.filter { it.id in primaryGroupIds }
    val interfaceCategories = categories.filter { it.id in interfaceGroupIds }
    val remainingCategories = categories.filter { it.id !in primaryGroupIds && it.id !in interfaceGroupIds }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("customization_dashboard"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (primaryCategories.isNotEmpty()) {
            item(key = "cust_group_experience") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SettingsSectionTitle(title = "Navigation & Companion")
                    SettingsGroupCard(tint = AuroraGlassTint.CYAN) {
                        primaryCategories.forEachIndexed { idx, category ->
                            if (idx > 0) SettingsRowDivider()
                            SettingsGroupedNavRow(
                                icon = category.icon,
                                iconTint = MaterialTheme.colorScheme.primary,
                                title = category.title,
                                subtitle = category.description,
                                rowTestTag = "customization_category_${category.id}",
                                onClick = { onSelect(category.destination) }
                            )
                        }
                    }
                }
            }
        }

        if (interfaceCategories.isNotEmpty()) {
            item(key = "cust_group_appearance") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SettingsSectionTitle(title = "Style & Motion")
                    SettingsGroupCard(tint = AuroraGlassTint.VIOLET) {
                        interfaceCategories.forEachIndexed { idx, category ->
                            if (idx > 0) SettingsRowDivider()
                            SettingsGroupedNavRow(
                                icon = category.icon,
                                iconTint = MaterialTheme.colorScheme.primary,
                                title = category.title,
                                subtitle = category.description,
                                rowTestTag = "customization_category_${category.id}",
                                onClick = { onSelect(category.destination) }
                            )
                        }
                    }
                }
            }
        }

        if (remainingCategories.isNotEmpty()) {
            item(key = "cust_group_other") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SettingsSectionTitle(title = "Alerts & Other")
                    SettingsGroupCard(tint = AuroraGlassTint.BLUE) {
                        remainingCategories.forEachIndexed { idx, category ->
                            if (idx > 0) SettingsRowDivider()
                            SettingsGroupedNavRow(
                                icon = category.icon,
                                iconTint = MaterialTheme.colorScheme.primary,
                                title = category.title,
                                subtitle = category.description,
                                rowTestTag = "customization_category_${category.id}",
                                onClick = { onSelect(category.destination) }
                            )
                        }
                    }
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
    val primaryInk = activeSpecialTextPrimary()
    val secondaryInk = activeSpecialTextSecondary()
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("aiden_character_settings_page"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "aiden_identity") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SettingsSectionTitle(title = CompanionIdentity.DISPLAY_NAME)
                SettingsGroupCard(tint = AuroraGlassTint.BLUE) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Full name",
                            style = MaterialTheme.typography.bodyLarge,
                            color = secondaryInk
                        )
                        Text(
                            text = CompanionIdentity.FULL_NAME,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = primaryInk,
                            modifier = Modifier.testTag("aiden_full_name_value")
                        )
                    }
                }
            }
        }
        item(key = "aiden_3d_controls") {
            Aiden3DSettingsCard()
        }
        item(key = "aiden_open_studio") {
            EPrimaryButton(
                text = "Open ${CompanionIdentity.DISPLAY_NAME} Studio",
                onClick = onOpenStudio,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("open_aiden_studio_button")
            )
        }
    }
}

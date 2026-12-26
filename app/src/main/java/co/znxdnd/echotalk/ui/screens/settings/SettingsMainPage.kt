package co.znxdnd.echotalk.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.ui.components.BlueTickBadge
import co.znxdnd.echotalk.ui.components.LocalFloatingBottomBarClearance
import co.znxdnd.echotalk.ui.components.design.EDestructiveButton
import co.znxdnd.echotalk.ui.components.part6.SettingsCustomizationRow
import co.znxdnd.echotalk.ui.components.viewportFadeIn
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.echoAdaptiveSurfaceColor

internal object AdminSectionRules {
    fun shouldBuildAdminSection(role: String?): Boolean =
        role?.trim()?.equals("admin", ignoreCase = true) == true
}

@Composable
internal fun AdminDiscoverSwitchCard(
    checked: Boolean,
    isUpdating: Boolean,
    onToggle: (Boolean) -> Unit
) {
    SettingsFullPageSwitchCard(
        title = "Discover Feed Active",
        subtitle = "Allow users to see public posts and profile in Discover",
        checked = checked,
        onCheckedChange = onToggle
    )
}

@Composable
internal fun SettingsMainIngredientsPage(
    currentUser: User,
    isGoogleSignedIn: Boolean,
    googleEmail: String?,
    activeThemeName: String,
    isOwner: Boolean,
    discoverForEveryone: Boolean = true,
    isUpdatingDiscoverSetting: Boolean = false,
    onToggleDiscoverForEveryone: (Boolean) -> Unit = {},
    onSelectCategory: (String) -> Unit,
    onSelectSearchEntry: (SettingsSearchEntry) -> Unit,
    onOpenEditProfile: () -> Unit,
    onOpenLanguages: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onDeleteAccount: () -> Unit = {}
) {
    val floatingBottomClearance = LocalFloatingBottomBarClearance.current
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_main_list"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = floatingBottomClearance + 16.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "settings_search_sheet") {
            SettingsSearchSheet(onSelectEntry = onSelectSearchEntry)
        }

        // 1. Account
        item(key = "settings_group_account") {
            SettingsCategoryGroupHeader(title = "Account")
        }

        item(key = "settings_profile_summary_card") {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .viewportFadeIn(staggerIndex = 0, key = "settings_profile_summary")
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onSelectCategory("account") },
                shape = RoundedCornerShape(20.dp),
                color = echoAdaptiveSurfaceColor(AuroraGlassTint.BLUE, MaterialTheme.colorScheme.surfaceContainerHigh),
                tonalElevation = 1.dp
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                                .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = currentUser.name.take(1).uppercase(),
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = currentUser.name,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (currentUser.isVerified) {
                                    BlueTickBadge(size = 14.dp)
                                }
                            }
                            val cleanHandle = currentUser.handle.removePrefix("@").ifBlank { "echotalker" }
                            Text(
                                text = "@$cleanHandle • ${if (isGoogleSignedIn) "Google Account" else "Password Account"}",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowForwardIos,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item(key = "settings_item_premium") {
            SettingsIngredientCard(
                icon = Icons.Default.Star,
                iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                title = "Premium",
                subtitle = "Live translation, higher limits and custom app icons",
                onClick = { onSelectCategory("premium") }
            )
        }

        item(key = "settings_item_customization") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                SettingsCustomizationRow(onOpen = { onSelectCategory("customization") })
            }
        }

        // 2. Privacy and safety
        item(key = "settings_group_privacy") {
            SettingsCategoryGroupHeader(title = "Privacy and safety")
        }

        item(key = "settings_item_privacy") {
            SettingsIngredientCard(
                icon = Icons.Default.Security,
                iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                title = "Privacy and safety",
                subtitle = "Ghost mode, discovery visibility, blocked users and reports",
                onClick = { onSelectCategory("privacy") }
            )
        }

        // 3. Notifications
        item(key = "settings_group_notifications") {
            SettingsCategoryGroupHeader(title = "Notifications")
        }

        item(key = "settings_item_notifications") {
            SettingsIngredientCard(
                icon = Icons.Default.Notifications,
                iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                title = "Notifications",
                subtitle = "Direct messages, room invitations, missed calls and push alerts",
                onClick = { onSelectCategory("notifications") }
            )
        }

        // 4. Chats
        item(key = "settings_group_chats") {
            SettingsCategoryGroupHeader(title = "Chats")
        }

        item(key = "settings_item_chats") {
            SettingsIngredientCard(
                icon = Icons.AutoMirrored.Filled.Chat,
                iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                title = "Chats",
                subtitle = "Enter key sends, timestamps, media auto-download and local cache",
                onClick = { onSelectCategory("chats") }
            )
        }

        // 5. Music and audio
        item(key = "settings_group_music_audio") {
            SettingsCategoryGroupHeader(title = "Music and audio")
        }

        item(key = "settings_item_rooms_audio") {
            SettingsIngredientCard(
                icon = Icons.Default.Phone,
                iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                title = "Rooms and voice calls",
                subtitle = "Stage invites, incoming calls, spatial audio and mic permission",
                onClick = { onSelectCategory("rooms") }
            )
        }

        item(key = "settings_item_music_background") {
            SettingsIngredientCard(
                icon = Icons.Default.MusicNote,
                iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                title = "Music and background playback",
                subtitle = "Control whether music keeps playing after you leave EchoTalks",
                onClick = { onSelectCategory("chats") }
            )
        }

        // 6. Storage
        item(key = "settings_group_storage") {
            SettingsCategoryGroupHeader(title = "Storage")
        }

        item(key = "settings_item_drive_storage") {
            SettingsIngredientCard(
                icon = Icons.Default.Storage,
                iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                title = "Storage",
                subtitle = "Google Drive story files, free up space and disconnect",
                onClick = { onSelectCategory("manage_storage") }
            )
        }

        item(key = "settings_item_local_storage") {
            SettingsIngredientCard(
                icon = Icons.Default.Folder,
                iconContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                iconTint = MaterialTheme.colorScheme.onSurface,
                title = "Local Storage & Cache",
                subtitle = "Local chat cache, offline queue and media storage",
                onClick = { onSelectCategory("storage") }
            )
        }

        // 7. Languages
        item(key = "settings_group_languages") {
            SettingsCategoryGroupHeader(title = "Languages")
        }

        item(key = "settings_item_languages") {
            SettingsIngredientCard(
                icon = Icons.Default.Translate,
                iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                title = "Languages",
                subtitle = "Choose languages you speak and languages you are learning",
                onClick = onOpenLanguages
            )
        }

        // 8. Appearance
        item(key = "settings_group_appearance") {
            SettingsCategoryGroupHeader(title = "Appearance")
        }

        item(key = "settings_item_appearance") {
            SettingsIngredientCard(
                icon = Icons.Default.Palette,
                iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                title = "Appearance & Themes",
                subtitle = "Themes, readable colors, fonts and chat styles",
                badge = activeThemeName,
                showAikoArtwork = true,
                onClick = { onSelectCategory("appearance") }
            )
        }

        item(key = "settings_item_performance") {
            SettingsIngredientCard(
                icon = Icons.Default.Speed,
                iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                title = "Performance & Motion",
                subtitle = "Rendering profiles, UI sounds, haptics and reduce motion",
                onClick = { onSelectCategory("performance") }
            )
        }

        item(key = "settings_item_chess") {
            SettingsIngredientCard(
                icon = Icons.Default.Extension,
                iconContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                iconTint = MaterialTheme.colorScheme.onSurface,
                title = "Chess & Arcade",
                subtitle = "Board material, piece sets, animation speed and haptics",
                onClick = { onSelectCategory("chess") }
            )
        }

        // 9. Help and about
        item(key = "settings_group_help") {
            SettingsCategoryGroupHeader(title = "Help and about")
        }

        item(key = "settings_item_help") {
            SettingsIngredientCard(
                icon = Icons.AutoMirrored.Filled.HelpOutline,
                iconContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                iconTint = MaterialTheme.colorScheme.onSurface,
                title = "Help and about",
                subtitle = "User guide, FAQ, bug reports, privacy policy and app version",
                onClick = { onSelectCategory("help") }
            )
        }

        if (AdminSectionRules.shouldBuildAdminSection(currentUser.role)) {
            item(key = "admin_section_header") {
                SettingsCategoryGroupHeader(title = "Administration")
            }

            item(key = "admin_discover_switch_card") {
                AdminDiscoverSwitchCard(
                    checked = discoverForEveryone,
                    isUpdating = isUpdatingDiscoverSetting,
                    onToggle = onToggleDiscoverForEveryone
                )
            }
        }

        if (isOwner) {
            item(key = "owner_command_card") {
                SettingsIngredientCard(
                    icon = Icons.Default.AdminPanelSettings,
                    iconContainerColor = MaterialTheme.colorScheme.errorContainer,
                    iconTint = MaterialTheme.colorScheme.onErrorContainer,
                    title = "Owner Command Center",
                    subtitle = "Quarantine vault, member verification badges and pipeline",
                    badge = "VIP",
                    onClick = { onSelectCategory("owner") }
                )
            }
        }

        // Last: Destructive actions (Sign out & Delete account)
        item(key = "settings_destructive_actions") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                EDestructiveButton(
                    text = "Sign out",
                    onClick = onSignOut,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_main_sign_out_button")
                )
                EDestructiveButton(
                    text = "Delete account",
                    onClick = onDeleteAccount,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_main_delete_account_button")
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

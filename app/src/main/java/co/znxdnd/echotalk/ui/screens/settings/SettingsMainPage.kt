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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.DeleteForever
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
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import co.znxdnd.echotalk.ui.components.viewportFadeIn
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.activeSpecialTextPrimary
import co.znxdnd.echotalk.ui.theme.activeSpecialTextSecondary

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
    val primaryInk = activeSpecialTextPrimary()
    val secondaryInk = activeSpecialTextSecondary()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_main_list"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = floatingBottomClearance + 20.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "settings_search_sheet") {
            SettingsSearchSheet(onSelectEntry = onSelectSearchEntry)
        }

        // 1. Account & Profile
        item(key = "settings_profile_summary_card") {
            SettingsGroupCard(
                modifier = Modifier
                    .viewportFadeIn(staggerIndex = 0, key = "settings_profile_summary")
                    .clip(SettingsCardShape),
                tint = AuroraGlassTint.BLUE
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 72.dp)
                        .clickable { onSelectCategory("account") }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                            .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.85f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = currentUser.name.take(1).uppercase(),
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = currentUser.name,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = primaryInk
                            )
                            if (currentUser.isVerified) {
                                BlueTickBadge(size = 14.dp)
                            }
                        }
                        val cleanHandle = currentUser.handle.removePrefix("@").ifBlank { "echotalker" }
                        Text(
                            text = "@$cleanHandle • ${if (isGoogleSignedIn) "Google Account" else "Password Account"}",
                            fontSize = 12.5.sp,
                            color = secondaryInk
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = secondaryInk.copy(alpha = 0.65f)
                    )
                }
            }
        }

        item(key = "settings_group_account_card") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SettingsSectionTitle(title = "Account")
                SettingsGroupCard(tint = AuroraGlassTint.CYAN) {
                    SettingsGroupedNavRow(
                        icon = Icons.Default.Star,
                        iconTint = MaterialTheme.colorScheme.primary,
                        title = "Premium",
                        subtitle = "Live translation, higher limits and custom app icons",
                        onClick = { onSelectCategory("premium") }
                    )
                    SettingsRowDivider()
                    SettingsGroupedNavRow(
                        icon = Icons.Default.Tune,
                        iconTint = MaterialTheme.colorScheme.primary,
                        title = "Customization",
                        subtitle = "Navigation bar, weather effects and more",
                        rowTestTag = "settings_customization_row",
                        onClick = { onSelectCategory("customization") }
                    )
                    SettingsRowDivider()
                    SettingsGroupedNavRow(
                        icon = Icons.Default.Translate,
                        title = "Languages",
                        subtitle = "Choose languages you speak and languages you are learning",
                        onClick = onOpenLanguages
                    )
                }
            }
        }

        // 2. Privacy, Notifications & Chats
        item(key = "settings_group_communication_card") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SettingsSectionTitle(title = "Communication & Safety")
                SettingsGroupCard(tint = AuroraGlassTint.CYAN) {
                    SettingsGroupedNavRow(
                        icon = Icons.Default.Security,
                        title = "Privacy and safety",
                        subtitle = "Ghost mode, discovery visibility, blocked users and reports",
                        onClick = { onSelectCategory("privacy") }
                    )
                    SettingsRowDivider()
                    SettingsGroupedNavRow(
                        icon = Icons.Default.Notifications,
                        title = "Notifications",
                        subtitle = "Direct messages, room invitations, missed calls and push alerts",
                        onClick = { onSelectCategory("notifications") }
                    )
                    SettingsRowDivider()
                    SettingsGroupedNavRow(
                        icon = Icons.AutoMirrored.Filled.Chat,
                        title = "Chats",
                        subtitle = "Enter key sends, timestamps, media auto-download and local cache",
                        onClick = { onSelectCategory("chats") }
                    )
                }
            }
        }

        // 3. Music, Audio & Storage
        item(key = "settings_group_media_storage_card") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SettingsSectionTitle(title = "Media & Storage")
                SettingsGroupCard(tint = AuroraGlassTint.BLUE) {
                    SettingsGroupedNavRow(
                        icon = Icons.Default.Phone,
                        title = "Rooms and voice calls",
                        subtitle = "Stage invites, incoming calls, spatial audio and mic permission",
                        onClick = { onSelectCategory("rooms") }
                    )
                    SettingsRowDivider()
                    SettingsGroupedNavRow(
                        icon = Icons.Default.MusicNote,
                        title = "Music and background playback",
                        subtitle = "Control whether music keeps playing after you leave EchoTalks",
                        onClick = { onSelectCategory("chats") }
                    )
                    SettingsRowDivider()
                    SettingsGroupedNavRow(
                        icon = Icons.Default.Storage,
                        title = "Storage",
                        subtitle = "Google Drive story files, free up space and disconnect",
                        onClick = { onSelectCategory("manage_storage") }
                    )
                    SettingsRowDivider()
                    SettingsGroupedNavRow(
                        icon = Icons.Default.Folder,
                        title = "Local Storage & Cache",
                        subtitle = "Local chat cache, offline queue and media storage",
                        onClick = { onSelectCategory("storage") }
                    )
                }
            }
        }

        // 4. Appearance, Performance & Arcade
        item(key = "settings_group_appearance_card") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SettingsSectionTitle(title = "Appearance & Experience")
                SettingsGroupCard(tint = AuroraGlassTint.VIOLET) {
                    SettingsGroupedNavRow(
                        icon = Icons.Default.Palette,
                        title = "Appearance & Themes",
                        subtitle = "Themes, readable colors, fonts and chat styles",
                        badge = activeThemeName,
                        onClick = { onSelectCategory("appearance") }
                    )
                    SettingsRowDivider()
                    SettingsGroupedNavRow(
                        icon = Icons.Default.Speed,
                        title = "Performance & Motion",
                        subtitle = "Rendering profiles, UI sounds, haptics and reduce motion",
                        onClick = { onSelectCategory("performance") }
                    )
                    SettingsRowDivider()
                    SettingsGroupedNavRow(
                        icon = Icons.Default.Extension,
                        title = "Chess & Arcade",
                        subtitle = "Board material, piece sets, animation speed and haptics",
                        onClick = { onSelectCategory("chess") }
                    )
                }
            }
        }

        // 5. Help and about
        item(key = "settings_group_help_card") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SettingsSectionTitle(title = "Support")
                SettingsGroupCard(tint = AuroraGlassTint.CYAN) {
                    SettingsGroupedNavRow(
                        icon = Icons.AutoMirrored.Filled.HelpOutline,
                        title = "Help and about",
                        subtitle = "User guide, FAQ, bug reports, privacy policy and app version",
                        onClick = { onSelectCategory("help") }
                    )
                }
            }
        }

        if (AdminSectionRules.shouldBuildAdminSection(currentUser.role)) {
            item(key = "admin_section_card") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SettingsSectionTitle(title = "Administration")
                    AdminDiscoverSwitchCard(
                        checked = discoverForEveryone,
                        isUpdating = isUpdatingDiscoverSetting,
                        onToggle = onToggleDiscoverForEveryone
                    )
                }
            }
        }

        if (isOwner) {
            item(key = "owner_command_card") {
                SettingsGroupCard(tint = AuroraGlassTint.PINK) {
                    SettingsGroupedNavRow(
                        icon = Icons.Default.AdminPanelSettings,
                        iconTint = MaterialTheme.colorScheme.error,
                        title = "Owner Command Center",
                        subtitle = "Quarantine vault, member verification badges and pipeline",
                        badge = "VIP",
                        onClick = { onSelectCategory("owner") }
                    )
                }
            }
        }

        // 6. Session & Account Removal
        item(key = "settings_destructive_actions") {
            SettingsGroupCard(
                modifier = Modifier.padding(top = 4.dp),
                tint = AuroraGlassTint.CYAN
            ) {
                SettingsGroupedNavRow(
                    icon = Icons.AutoMirrored.Filled.Logout,
                    title = "Sign out",
                    isDestructive = true,
                    showChevron = false,
                    rowTestTag = "settings_main_sign_out_button",
                    onClick = onSignOut
                )
                SettingsRowDivider()
                SettingsGroupedNavRow(
                    icon = Icons.Default.DeleteForever,
                    title = "Delete account",
                    isDestructive = true,
                    showChevron = false,
                    rowTestTag = "settings_main_delete_account_button",
                    onClick = onDeleteAccount
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

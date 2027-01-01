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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
    onDeleteAccount: () -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    searchQuery: String? = null,
    onSearchQueryChange: ((String) -> Unit)? = null,
    onSelectRegistryEntry: ((SettingsRegistryEntry) -> Unit)? = null
) {
    val floatingBottomClearance = LocalFloatingBottomBarClearance.current
    val primaryInk = activeSpecialTextPrimary()
    val secondaryInk = activeSpecialTextSecondary()
    val isAdmin = AdminSectionRules.shouldBuildAdminSection(currentUser.role) || isOwner
    val sections = remember(isAdmin) { SettingsRegistry.entriesBySection(isAdmin = isAdmin) }

    LazyColumn(
        state = listState,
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
            SettingsSearchSheet(
                onSelectEntry = onSelectSearchEntry,
                queryOverride = searchQuery,
                onQueryOverrideChange = onSearchQueryChange,
                isAdmin = isAdmin,
                onSelectRegistryEntry = onSelectRegistryEntry
            )
        }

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
                        .defaultMinSize(minHeight = 68.dp)
                        .clickable { onSelectCategory("account") }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                            .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.85f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = currentUser.name.take(1).uppercase(),
                            fontSize = 18.sp,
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
                                color = primaryInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (currentUser.isVerified) {
                                BlueTickBadge(size = 14.dp)
                            }
                        }
                        val cleanHandle = currentUser.handle.removePrefix("@").trim()
                        val accountLabel = if (isGoogleSignedIn) "Google Account" else "Password Account"
                        Text(
                            text = if (cleanHandle.isNotBlank()) "@$cleanHandle • $accountLabel" else accountLabel,
                            fontSize = 12.5.sp,
                            color = secondaryInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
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

        items(
            items = sections,
            key = { (section, _) -> "settings_section_${section.name}" }
        ) { (section, entries) ->
            val sectionTint = when (section) {
                SettingsSection.ACCOUNT_AND_PROFILE -> AuroraGlassTint.BLUE
                SettingsSection.APPEARANCE_AND_THEMES,
                SettingsSection.CUSTOMIZATION -> AuroraGlassTint.VIOLET
                SettingsSection.ADMINISTRATION -> AuroraGlassTint.PINK
                else -> AuroraGlassTint.CYAN
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SettingsSectionTitle(title = section.title)
                if (section == SettingsSection.ADMINISTRATION && AdminSectionRules.shouldBuildAdminSection(currentUser.role)) {
                    AdminDiscoverSwitchCard(
                        checked = discoverForEveryone,
                        isUpdating = isUpdatingDiscoverSetting,
                        onToggle = onToggleDiscoverForEveryone
                    )
                }
                val rowEntries = entries.filterNot { it.route == "admin:discover" }
                if (rowEntries.isNotEmpty()) {
                    SettingsGroupCard(tint = sectionTint) {
                        rowEntries.forEachIndexed { index, entry ->
                            val badge = if (entry.id == "appearance") activeThemeName else null
                            SettingsRegistryRow(
                                entry = entry,
                                badge = badge,
                                primaryInk = primaryInk,
                                secondaryInk = secondaryInk,
                                onClick = {
                                    if (onSelectRegistryEntry != null) {
                                        onSelectRegistryEntry(entry)
                                    } else {
                                        when (entry.route) {
                                            "action:languages" -> onOpenLanguages()
                                            else -> onSelectCategory(entry.route)
                                        }
                                    }
                                }
                            )
                            if (index < rowEntries.lastIndex) {
                                SettingsRowDivider(hasLeadingIcon = true)
                            }
                        }
                    }
                }
            }
        }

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

@Composable
private fun SettingsRegistryRow(
    entry: SettingsRegistryEntry,
    badge: String?,
    primaryInk: androidx.compose.ui.graphics.Color,
    secondaryInk: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .then(if (entry.testTag != null) Modifier.testTag(entry.testTag) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = entry.icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(18.dp)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = entry.title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = primaryInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = entry.description,
                fontSize = 12.sp,
                color = secondaryInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (!badge.isNullOrBlank()) {
            Text(
                text = badge,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                color = secondaryInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = secondaryInk.copy(alpha = 0.65f),
            modifier = Modifier.size(20.dp)
        )
    }
}

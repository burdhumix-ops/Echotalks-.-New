package co.znxdnd.echotalk.ui.screens.settings

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Drafts
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PauseCircleOutline
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.presence.PresenceRules
import co.znxdnd.echotalk.data.presence.PresenceState
import co.znxdnd.echotalk.ui.components.LocalFloatingBottomBarClearance
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.SemanticColorTokens
import co.znxdnd.echotalk.ui.theme.activeSpecialTextPrimary
import co.znxdnd.echotalk.ui.theme.activeSpecialTextSecondary

internal tailrec fun Context.settingsFindActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.settingsFindActivity()
    else -> null
}

@Composable
internal fun SettingsAccountPage(
    currentUser: User,
    isGoogleSignedIn: Boolean,
    myPresence: PresenceState,
    semanticTokens: SemanticColorTokens,
    onOpenStatus: () -> Unit,
    onOpenSaved: () -> Unit,
    onOpenLanguages: () -> Unit,
    onOpenDrafts: () -> Unit,
    onOpenEditProfile: () -> Unit,
    onOpenBlueTickVerification: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenLittleThings: () -> Unit = {},
    onOpenDevices: () -> Unit = {},
    onChangeEmail: () -> Unit = {},
    onChangePassword: () -> Unit,
    onSignOut: () -> Unit,
    onDeactivateAccount: () -> Unit,
    onDeleteAccount: () -> Unit,
    currentEmail: String = ""
) {
    val cleanHandle = currentUser.handle.removePrefix("@").ifBlank { "echotalker" }
    val statusLabel = remember(myPresence) {
        val statusText = PresenceRules.statusLabel(myPresence.status, myPresence.online)
        val note = myPresence.text.trim()
        if (note.isNotEmpty()) "$statusText • $note" else statusText
    }
    val floatingBottomClearance = LocalFloatingBottomBarClearance.current
    val primaryInk = activeSpecialTextPrimary()
    val secondaryInk = activeSpecialTextSecondary()

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = floatingBottomClearance + 20.dp
        ),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            SettingsGroupCard(tint = AuroraGlassTint.BLUE) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Connected Account",
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = primaryInk
                            )
                            Text(
                                text = "@$cleanHandle • ${if (isGoogleSignedIn) "Google Account" else "Password Account"}",
                                fontSize = 12.sp,
                                color = secondaryInk
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(semanticTokens.info.copy(alpha = 0.16f))
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (isGoogleSignedIn) "Google ID" else "Signed In",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = semanticTokens.info
                        )
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SettingsSectionTitle(title = "Profile & Presence")
                SettingsGroupCard(tint = AuroraGlassTint.CYAN) {
                    SettingsGroupedNavRow(
                        icon = Icons.Default.RadioButtonChecked,
                        title = "Status",
                        subtitle = "$statusLabel • Choose availability and who sees it",
                        trailingValue = "Change",
                        rowTestTag = "settings_status_button",
                        onClick = onOpenStatus
                    )
                    SettingsRowDivider()
                    SettingsGroupedNavRow(
                        icon = Icons.Default.Edit,
                        title = "Edit Profile",
                        subtitle = "Change name, avatar, bio, and audio preview title",
                        trailingValue = "Edit",
                        onClick = onOpenEditProfile
                    )
                    SettingsRowDivider()
                    SettingsGroupedNavRow(
                        icon = Icons.Default.Verified,
                        title = "Get the blue tick",
                        subtitle = "Verify with a quick camera picture",
                        trailingValue = "Open",
                        rowTestTag = "settings_get_blue_tick_button",
                        onClick = onOpenBlueTickVerification
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SettingsSectionTitle(title = "Collections & Preferences")
                SettingsGroupCard(tint = AuroraGlassTint.CYAN) {
                    SettingsGroupedNavRow(
                        icon = Icons.Default.BookmarkBorder,
                        title = "Saved",
                        subtitle = "Browse your private collections and bookmarks",
                        trailingValue = "Open",
                        rowTestTag = "settings_saved_collections_button",
                        onClick = onOpenSaved
                    )
                    SettingsRowDivider()
                    SettingsGroupedNavRow(
                        icon = Icons.Default.Translate,
                        title = "Languages",
                        subtitle = "Choose languages you speak and languages you are learning",
                        trailingValue = "Manage",
                        rowTestTag = "settings_languages_button",
                        onClick = onOpenLanguages
                    )
                    SettingsRowDivider()
                    SettingsGroupedNavRow(
                        icon = Icons.Default.Drafts,
                        title = "Drafts",
                        subtitle = "Review and clean up unsent message and discussion drafts",
                        trailingValue = "Open",
                        rowTestTag = "settings_drafts_button",
                        onClick = onOpenDrafts
                    )
                    SettingsRowDivider()
                    SettingsGroupedNavRow(
                        icon = Icons.Default.Notifications,
                        title = "Notifications",
                        subtitle = "Categories, quiet hours, focus mode, and sounds",
                        trailingValue = "Manage",
                        rowTestTag = "settings_account_notifications_button",
                        onClick = onOpenNotificationSettings
                    )
                    SettingsRowDivider()
                    SettingsGroupedNavRow(
                        icon = Icons.Default.AutoAwesome,
                        title = "Little things",
                        subtitle = "Optional calm features you can turn on or off",
                        trailingValue = "Open",
                        rowTestTag = "settings_little_things_button",
                        onClick = onOpenLittleThings
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SettingsSectionTitle(title = "Security & Access")
                SettingsGroupCard(tint = AuroraGlassTint.BLUE) {
                    SettingsGroupedNavRow(
                        icon = Icons.Default.Devices,
                        title = "Devices",
                        subtitle = "Review active sessions and sign out other devices",
                        trailingValue = "View",
                        rowTestTag = "settings_devices_button",
                        onClick = onOpenDevices
                    )
                    SettingsRowDivider()
                    SettingsGroupedNavRow(
                        icon = Icons.Default.Email,
                        title = "Email",
                        subtitle = if (currentEmail.isNotBlank()) {
                            "Current email: $currentEmail"
                        } else {
                            "Update the email address linked to your account"
                        },
                        trailingValue = "Change email",
                        rowTestTag = "settings_change_email_button",
                        onClick = onChangeEmail
                    )
                    SettingsRowDivider()
                    SettingsGroupedNavRow(
                        icon = Icons.Default.LockReset,
                        title = if (isGoogleSignedIn) "Set a Password" else "Change Password",
                        subtitle = if (isGoogleSignedIn) {
                            "Create an app password so you can also sign in with email"
                        } else {
                            "Update authentication password securely"
                        },
                        trailingValue = if (isGoogleSignedIn) "Set" else "Update",
                        rowTestTag = "settings_change_password_button",
                        onClick = onChangePassword
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SettingsSectionTitle(title = "Session")
                SettingsGroupCard(tint = AuroraGlassTint.CYAN) {
                    SettingsGroupedNavRow(
                        icon = Icons.AutoMirrored.Filled.Logout,
                        title = "Log out",
                        subtitle = "Disconnect this device and return to sign in",
                        trailingValue = "Log out",
                        rowTestTag = "settings_account_sign_out_button",
                        onClick = onSignOut
                    )
                    SettingsRowDivider()
                    SettingsGroupedNavRow(
                        icon = Icons.Default.PauseCircleOutline,
                        title = "Deactivate Account",
                        subtitle = "Hide your profile from others; keep your data",
                        trailingValue = "Deactivate",
                        onClick = onDeactivateAccount
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Danger zone",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = semanticTokens.error,
                    modifier = Modifier.padding(start = 16.dp, top = 4.dp)
                )
                SettingsGroupCard(tint = AuroraGlassTint.PINK) {
                    SettingsGroupedNavRow(
                        icon = Icons.Default.DeleteForever,
                        title = "Delete Account",
                        subtitle = "Permanently delete your account, messages, and device data",
                        trailingValue = "Delete",
                        trailingValueColor = MaterialTheme.colorScheme.error,
                        isDestructive = true,
                        onClick = onDeleteAccount
                    )
                }
            }
        }
    }
}

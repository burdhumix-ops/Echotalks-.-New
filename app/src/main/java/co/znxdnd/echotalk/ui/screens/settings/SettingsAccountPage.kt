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
import androidx.compose.material3.Surface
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
import co.znxdnd.echotalk.ui.theme.SemanticColorTokens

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
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = floatingBottomClearance + 16.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            SettingsFullPageActionRow(
                icon = Icons.Default.RadioButtonChecked,
                title = "Status",
                subtitle = "$statusLabel • Choose availability and who sees it",
                actionLabel = "Change",
                buttonTestTag = "settings_status_button",
                onClick = onOpenStatus
            )
        }
        item {
            SettingsFullPageActionRow(
                icon = Icons.Default.Edit,
                title = "Edit Profile",
                subtitle = "Change name, avatar, bio, and audio preview title",
                actionLabel = "Edit",
                onClick = onOpenEditProfile
            )
        }
        item {
            SettingsFullPageActionRow(
                icon = Icons.Default.BookmarkBorder,
                title = "Saved",
                subtitle = "Browse your private collections and bookmarks",
                actionLabel = "Open",
                buttonTestTag = "settings_saved_collections_button",
                onClick = onOpenSaved
            )
        }
        item {
            SettingsFullPageActionRow(
                icon = Icons.Default.Translate,
                title = "Languages",
                subtitle = "Choose languages you speak and languages you are learning",
                actionLabel = "Manage",
                buttonTestTag = "settings_languages_button",
                onClick = onOpenLanguages
            )
        }
        item {
            SettingsFullPageActionRow(
                icon = Icons.Default.Drafts,
                title = "Drafts",
                subtitle = "Review and clean up unsent message and discussion drafts",
                actionLabel = "Open",
                buttonTestTag = "settings_drafts_button",
                onClick = onOpenDrafts
            )
        }
        item {
            SettingsFullPageActionRow(
                icon = Icons.Default.Verified,
                title = "Get the blue tick",
                subtitle = "Verify with a quick camera picture",
                actionLabel = "Open",
                buttonTestTag = "settings_get_blue_tick_button",
                onClick = onOpenBlueTickVerification
            )
        }
        item {
            SettingsFullPageActionRow(
                icon = Icons.Default.Notifications,
                title = "Notifications",
                subtitle = "Categories, quiet hours, focus mode, and sounds",
                actionLabel = "Manage",
                buttonTestTag = "settings_account_notifications_button",
                onClick = onOpenNotificationSettings
            )
        }
        item {
            SettingsFullPageActionRow(
                icon = Icons.Default.AutoAwesome,
                title = "Little things",
                subtitle = "Optional calm features you can turn on or off",
                actionLabel = "Open",
                buttonTestTag = "settings_little_things_button",
                onClick = onOpenLittleThings
            )
        }
        item {
            SettingsFullPageActionRow(
                icon = Icons.Default.Devices,
                title = "Devices",
                subtitle = "Review active sessions and sign out other devices",
                actionLabel = "View",
                buttonTestTag = "settings_devices_button",
                onClick = onOpenDevices
            )
        }
        item {
            SettingsFullPageActionRow(
                icon = Icons.Default.Email,
                title = "Email",
                subtitle = if (currentEmail.isNotBlank()) {
                    "Current email: $currentEmail"
                } else {
                    "Update the email address linked to your account"
                },
                actionLabel = "Change email",
                buttonTestTag = "settings_change_email_button",
                onClick = onChangeEmail
            )
        }
        item {
            SettingsFullPageActionRow(
                icon = Icons.Default.LockReset,
                title = if (isGoogleSignedIn) "Set a Password" else "Change Password",
                subtitle = if (isGoogleSignedIn) {
                    "Create an app password so you can also sign in with email"
                } else {
                    "Update authentication password securely"
                },
                actionLabel = if (isGoogleSignedIn) "Set" else "Update",
                buttonTestTag = "settings_change_password_button",
                onClick = onChangePassword
            )
        }
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.AccountCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Column {
                            Text("Connected Account", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text(
                                text = "@$cleanHandle • ${if (isGoogleSignedIn) "Google Account" else "Password Account"}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(semanticTokens.info.copy(alpha = 0.2f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = if (isGoogleSignedIn) "Google ID" else "Signed In",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = semanticTokens.info
                        )
                    }
                }
            }
        }
        item {
            SettingsFullPageActionRow(
                icon = Icons.AutoMirrored.Filled.Logout,
                title = "Log out",
                subtitle = "Disconnect this device and return to sign in",
                actionLabel = "Log out",
                buttonTestTag = "settings_account_sign_out_button",
                onClick = onSignOut
            )
        }
        item {
            SettingsFullPageActionRow(
                icon = Icons.Default.PauseCircleOutline,
                title = "Deactivate Account",
                subtitle = "Hide your profile from others; keep your data",
                actionLabel = "Deactivate",
                onClick = onDeactivateAccount
            )
        }
        item {
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.32f)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Danger zone",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = semanticTokens.error
                    )
                    SettingsFullPageActionRow(
                        icon = Icons.Default.DeleteForever,
                        title = "Delete Account",
                        subtitle = "Permanently delete your account, messages, and device data",
                        actionLabel = "Delete",
                        isDestructive = true,
                        onClick = onDeleteAccount
                    )
                }
            }
        }
    }
}

package co.znxdnd.echotalk.ui.screens.settings

import android.view.HapticFeedbackConstants
import co.znxdnd.echotalk.utils.EchoHapticManager
import co.znxdnd.echotalk.utils.EchoHaptics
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.data.local.EchoSettings
import co.znxdnd.echotalk.data.milestones.MilestonePreferences
import co.znxdnd.echotalk.data.milestones.MilestonesRepository
import co.znxdnd.echotalk.premium.PremiumBadgeRepository
import co.znxdnd.echotalk.ui.components.LocalFloatingBottomBarClearance
import co.znxdnd.echotalk.ui.theme.SemanticInteractionColors
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch

@Composable
internal fun SettingsPrivacyPage(
    settings: EchoSettings,
    personalizationEnabled: Boolean,
    isPinLockEnabled: Boolean,
    isBiometricLockEnabled: Boolean = false,
    lockOnBackground: Boolean,
    semanticColors: SemanticInteractionColors,
    onUpdateGhostMode: (Boolean) -> Unit,
    onUpdateProfileVisibility: (Boolean) -> Unit,
    onUpdateOnlineStatus: (Boolean) -> Unit,
    onUpdateReadReceipts: (Boolean) -> Unit,
    onUpdateTypingIndicators: (Boolean) -> Unit,
    onUpdateDmPermissions: (String) -> Unit,
    onUpdateAskBeforeFriendRequest: (Boolean) -> Unit = {},
    onTogglePersonalization: (Boolean) -> Unit,
    onClearPersonalizationData: () -> Unit,
    onOpenPinSetup: () -> Unit,
    onToggleBiometricLock: (Boolean) -> Unit = {},
    onToggleLockOnBackground: (Boolean) -> Unit,
    onLockNow: () -> Unit,
    onOpenBlockedUsers: () -> Unit,
    onOpenReportUser: () -> Unit,
    onOpenSafetyCenter: () -> Unit,
    onOpenPrivacyData: () -> Unit,
    showMeInDiscover: Boolean = true,
    onUpdateShowMeInDiscover: (Boolean) -> Unit = {},
    onOpenHiddenFromDiscover: () -> Unit = {},
    privacySyncError: String? = null,
    onDismissPrivacySyncError: () -> Unit = {},
    currentUserId: String = "",
    initialPremiumBadgeVisible: Boolean = true,
    onUpdatePremiumBadgeVisible: ((Boolean) -> Unit)? = null
) {
    val view = LocalView.current
    val compContext = LocalContext.current
    val floatingBottomClearance = LocalFloatingBottomBarClearance.current
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = floatingBottomClearance + 16.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        if (!privacySyncError.isNullOrBlank()) {
            item(key = "privacy_sync_error_banner") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_privacy_sync_error")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = privacySyncError,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        TextButton(
                            onClick = onDismissPrivacySyncError,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Dismiss")
                        }
                    }
                }
            }
        }
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_privacy_pin_card"),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (isPinLockEnabled) Icons.Default.Lock else Icons.Default.LockOpen,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text("Privacy App Lock (PIN)", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    text = if (isPinLockEnabled) {
                                        "Enabled locally with salted SHA-256 PIN"
                                    } else {
                                        "Require a 4-6 digit PIN to open EchoTalks"
                                    },
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Button(
                            onClick = {
                                EchoHaptics.tick(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                                onOpenPinSetup()
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("settings_pin_setup_btn")
                        ) {
                            Text(if (isPinLockEnabled) "Manage" else "Set PIN", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Phone biometrics / device lock",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Unlock with fingerprint, face unlock, or phone PIN",
                                fontSize = 10.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isBiometricLockEnabled,
                            onCheckedChange = { enabled ->
                                EchoHaptics.tick(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                                onToggleBiometricLock(enabled)
                            },
                            modifier = Modifier.testTag("settings_biometric_lock_switch")
                        )
                    }

                    if (isPinLockEnabled || isBiometricLockEnabled) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Auto-lock after 1 minute in background",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = lockOnBackground,
                                onCheckedChange = onToggleLockOnBackground,
                                modifier = Modifier.testTag("settings_pin_autolock_switch")
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                EchoHaptics.tick(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                                onLockNow()
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("settings_pin_lock_now_btn")
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Lock App Now", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
        item {
            SettingsFullPageSwitchCard(
                title = "Ghost Mode (Incognito)",
                subtitle = "Hide profile and live presence from Crew discovery",
                checked = settings.ghostMode,
                onCheckedChange = {
                    EchoHaptics.tick(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                    onUpdateGhostMode(it)
                }
            )
        }
        item {
            SettingsFullPageSwitchCard(
                title = "Profile Visibility",
                subtitle = "Show profile card in Crew search and discovery",
                checked = settings.profileVisibility,
                onCheckedChange = {
                    EchoHaptics.tick(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                    onUpdateProfileVisibility(it)
                }
            )
        }
        item {
            SettingsFullPageSwitchCard(
                title = "Show me in Discover",
                subtitle = "When this is off, people won't see you in Discover. You can still message and be messaged.",
                checked = showMeInDiscover,
                onCheckedChange = {
                    EchoHaptics.tick(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                    onUpdateShowMeInDiscover(it)
                }
            )
        }
        item {
            SettingsFullPageActionRow(
                icon = Icons.Default.VisibilityOff,
                title = "Hidden from Discover",
                subtitle = "View and unhide people you hid from the daily deck",
                actionLabel = "View",
                buttonTestTag = "settings_hidden_discover_button",
                onClick = onOpenHiddenFromDiscover
            )
        }
        item {
            SettingsFullPageSwitchCard(
                title = "Online Status",
                subtitle = "Share active green presence indicator with other users",
                checked = settings.onlineStatus,
                onCheckedChange = {
                    EchoHaptics.tick(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                    onUpdateOnlineStatus(it)
                }
            )
        }
        item {
            SettingsFullPageSwitchCard(
                title = "Read Receipts",
                subtitle = "Share 'seen' status when you read incoming messages",
                checked = settings.readReceipts,
                onCheckedChange = {
                    EchoHaptics.tick(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                    onUpdateReadReceipts(it)
                }
            )
        }
        item {
            SettingsFullPageSwitchCard(
                title = "Typing Indicators",
                subtitle = "Broadcast real-time typing status when composing messages",
                checked = settings.typingIndicators,
                onCheckedChange = {
                    EchoHaptics.tick(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                    onUpdateTypingIndicators(it)
                }
            )
        }
        item {
            SettingsFullPageSwitchCard(
                title = "Stop receiving messages",
                subtitle = "Block all new incoming message requests from non-friends",
                checked = settings.dmPermissions.equals("Nobody", ignoreCase = true),
                switchTestTag = "settings_stop_receiving_messages_switch",
                onCheckedChange = { stop ->
                    EchoHaptics.tick(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                    onUpdateDmPermissions(if (stop) "Nobody" else "Everyone")
                }
            )
        }
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Direct Message Permissions", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Control who can initiate message requests with you:",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            Triple("Everyone", "Everyone", "settings_dm_perm_everyone"),
                            Triple("Approved Connections", "Friends", "settings_dm_perm_friends"),
                            Triple("Nobody", "Nobody", "settings_dm_perm_nobody")
                        ).forEach { (option, label, tag) ->
                            val isSelected = settings.dmPermissions.equals(option, ignoreCase = true)
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        EchoHaptics.tick(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                                        onUpdateDmPermissions(option)
                                    }
                                    .testTag(tag),
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) semanticColors.blueConfirm.copy(alpha = 0.22f)
                                else MaterialTheme.colorScheme.surfaceContainerHighest
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) semanticColors.blueConfirm else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        item {
            SettingsFullPageSwitchCard(
                title = "Ask before sending a friend request",
                subtitle = "Confirm before sending a friend request from profiles and Discover",
                checked = settings.askBeforeFriendRequest,
                switchTestTag = "settings_ask_before_friend_request_switch",
                onCheckedChange = {
                    EchoHaptics.tick(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                    onUpdateAskBeforeFriendRequest(it)
                }
            )
        }
        item {
            SettingsFullPageSwitchCard(
                title = "Local Personalization",
                subtitle = "Remember theme, room order, recent searches, filters & drafts locally on device",
                checked = personalizationEnabled,
                onCheckedChange = {
                    EchoHaptics.tick(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                    onTogglePersonalization(it)
                }
            )
        }
        item {
            SettingsFullPageActionRow(
                icon = Icons.Default.RestartAlt,
                title = "Clear Personalization Data",
                subtitle = "Reset locally stored room visits, recent conversations, searches & drafts",
                actionLabel = "Clear Data",
                isDestructive = true,
                onClick = onClearPersonalizationData
            )
        }
        item {
            SettingsFullPageActionRow(
                icon = Icons.Default.Shield,
                title = "Safety center",
                subtitle = "View your reports, blocked accounts, and account status",
                actionLabel = "Open",
                buttonTestTag = "settings_safety_center_button",
                onClick = onOpenSafetyCenter
            )
        }
        item {
            SettingsFullPageActionRow(
                icon = Icons.Default.PrivacyTip,
                title = "Privacy and data control",
                subtitle = "Download your data, see what others see, or delete account",
                actionLabel = "Open",
                buttonTestTag = "settings_privacy_data_button",
                onClick = onOpenPrivacyData
            )
        }
        item {
            SettingsFullPageActionRow(
                icon = Icons.Default.Block,
                title = "Blocked Users (${settings.blockedUsers.size})",
                subtitle = "View and unblock restricted contacts",
                actionLabel = "Manage",
                onClick = onOpenBlockedUsers
            )
        }
        item {
            SettingsFullPageActionRow(
                icon = Icons.Default.Flag,
                title = "Report User",
                subtitle = "Submit community guideline violation or safety report",
                actionLabel = "Report",
                isDestructive = true,
                onClick = onOpenReportUser
            )
        }
        item {
            val milestoneRepo = remember(compContext) {
                MilestonesRepository.getInstance(compContext)
            }
            val milestonePrefs by milestoneRepo.preferencesFlow.collectAsState(
                initial = MilestonePreferences()
            )
            val milestoneScope = rememberCoroutineScope()
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_friendship_milestones_card"),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Friendship milestones",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Celebrate friend anniversaries and save shared memory notes on friend profiles.",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Show milestone cards", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "Display friendship duration and next milestone on friend profiles",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = milestonePrefs.showMilestoneCards,
                            onCheckedChange = { enabled ->
                                EchoHaptics.tick(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                                milestoneScope.launch {
                                    milestoneRepo.setShowMilestoneCards(enabled)
                                }
                            },
                            modifier = Modifier.testTag("settings_milestones_show_cards_switch")
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Milestone reminders", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "Receive quiet notifications on friendship anniversaries",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = milestonePrefs.notifyFriendshipMilestones,
                            onCheckedChange = { enabled ->
                                EchoHaptics.tick(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                                milestoneScope.launch {
                                    milestoneRepo.setNotifyFriendshipMilestones(enabled)
                                }
                            },
                            modifier = Modifier.testTag("settings_milestones_notify_switch")
                        )
                    }
                }
            }
        }

        item(key = "settings_premium_badge_card") {
            val badgeScope = rememberCoroutineScope()
            var badgeVisible by remember(initialPremiumBadgeVisible) {
                mutableStateOf(initialPremiumBadgeVisible)
            }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_premium_badge_card"),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Premium badge", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "Show the Premium star next to your name for others",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = badgeVisible,
                        onCheckedChange = { enabled ->
                            EchoHaptics.tick(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                            badgeVisible = enabled
                            if (onUpdatePremiumBadgeVisible != null) {
                                onUpdatePremiumBadgeVisible(enabled)
                            } else if (currentUserId.isNotBlank()) {
                                badgeScope.launch {
                                    PremiumBadgeRepository.updateOwnBadgeVisibility(currentUserId, enabled)
                                }
                            }
                        },
                        modifier = Modifier.testTag("settings_premium_badge_switch")
                    )
                }
            }
        }
    }
}

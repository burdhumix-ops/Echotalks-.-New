package co.znxdnd.echotalk.ui.screens.settings

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.BuildConfig
import co.znxdnd.echotalk.audio.ChessHaptics
import co.znxdnd.echotalk.audio.ChessSoundManager
import co.znxdnd.echotalk.data.local.EchoSettings
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.fcm.FcmNotificationManager
import co.znxdnd.echotalk.fcm.NotificationPreferenceRepository
import co.znxdnd.echotalk.ui.components.LocalFloatingBottomBarClearance
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.SemanticColorTokens
import co.znxdnd.echotalk.ui.theme.SemanticInteractionColors
import co.znxdnd.echotalk.ui.theme.activeSpecialTextPrimary
import co.znxdnd.echotalk.ui.theme.activeSpecialTextSecondary
import co.znxdnd.echotalk.utils.EchoHapticManager
import co.znxdnd.echotalk.utils.EchoHaptics

@Composable
internal fun SettingsNotificationsPage(
    settings: EchoSettings,
    onUpdateNotification: (String, Boolean) -> Unit,
    onUpdateQuickReactionEmoji: (String) -> Unit = {},
    onUpdateReactionNotificationScope: (String) -> Unit = {},
    onUpdateHideReactionPreview: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val view = LocalView.current
    val notifPrefRepo = remember(context) {
        NotificationPreferenceRepository.getInstance(context)
    }
    val quietHours by notifPrefRepo.quietHours.collectAsState()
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
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SettingsSectionTitle(title = "Alerts")
                SettingsGroupCard(tint = AuroraGlassTint.CYAN) {
                    SettingsGroupedSwitchRow(
                        title = "Direct Messages",
                        subtitle = "Alert on private 1v1 incoming messages",
                        checked = settings.notifyDirectMessages,
                        onCheckedChange = { onUpdateNotification("dm", it) }
                    )
                    SettingsRowDivider(hasLeadingIcon = false)
                    SettingsGroupedSwitchRow(
                        title = "Room Invitations",
                        subtitle = "Notify when invited to live audio lounges or private rooms",
                        checked = settings.notifyRoomInvitations,
                        onCheckedChange = { onUpdateNotification("room_invite", it) }
                    )
                    SettingsRowDivider(hasLeadingIcon = false)
                    SettingsGroupedSwitchRow(
                        title = "Missed Voice Calls",
                        subtitle = "Alert on missed calls from connections",
                        checked = settings.notifyMissedCalls,
                        onCheckedChange = { onUpdateNotification("missed_call", it) }
                    )
                    SettingsRowDivider(hasLeadingIcon = false)
                    SettingsGroupedSwitchRow(
                        title = "System Notifications",
                        subtitle = "Important security announcements and maintenance updates",
                        checked = settings.notifySystem,
                        onCheckedChange = { onUpdateNotification("system", it) }
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SettingsSectionTitle(title = "Reactions")
                SettingsGroupCard(tint = AuroraGlassTint.PINK) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Double-tap quick reaction",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = primaryInk
                        )
                        Text(
                            text = "Current: ${settings.quickReactionEmoji}",
                            fontSize = 12.sp,
                            color = secondaryInk
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            listOf("❤️", "👍", "😂", "🔥", "😮", "😢").forEach { emoji ->
                                val selected = settings.quickReactionEmoji == emoji
                                FilterChip(
                                    selected = selected,
                                    onClick = { onUpdateQuickReactionEmoji(emoji) },
                                    label = { Text(emoji, fontSize = 16.sp) },
                                    modifier = Modifier.testTag("settings_quick_reaction_$emoji")
                                )
                            }
                        }
                    }
                    SettingsRowDivider(hasLeadingIcon = false)
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Reaction notifications",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = primaryInk
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            listOf("Everyone", "Contacts only", "Off").forEach { scope ->
                                FilterChip(
                                    selected = settings.reactionNotificationScope == scope,
                                    onClick = { onUpdateReactionNotificationScope(scope) },
                                    label = { Text(scope, fontSize = 11.5.sp) },
                                    modifier = Modifier.testTag("settings_reaction_scope_${scope.lowercase().replace(' ', '_')}")
                                )
                            }
                        }
                    }
                    SettingsRowDivider(hasLeadingIcon = false)
                    SettingsGroupedSwitchRow(
                        title = "Hide reaction preview",
                        subtitle = "Don't show which emoji was added in notifications",
                        checked = settings.hideReactionPreview,
                        onCheckedChange = onUpdateHideReactionPreview
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SettingsSectionTitle(title = "Quiet & Focus")
                SettingsGroupCard(tint = AuroraGlassTint.BLUE) {
                    SettingsGroupedSwitchRow(
                        title = "Quiet Hours (23:00 – 07:00)",
                        subtitle = "Silence non-urgent alerts overnight while keeping calls active",
                        checked = quietHours.enabled,
                        onCheckedChange = { enabled ->
                            EchoHaptics.tick(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                            notifPrefRepo.setQuietHoursEnabled(enabled)
                        }
                    )
                    SettingsRowDivider(hasLeadingIcon = false)
                    SettingsGroupedSwitchRow(
                        title = "Quiet in Active Conversation",
                        subtitle = "Avoid duplicate alerts for the chat or room you currently have open",
                        checked = quietHours.activeConversationSuppression,
                        onCheckedChange = { enabled ->
                            EchoHaptics.tick(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                            notifPrefRepo.setActiveConversationSuppression(enabled)
                        }
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SettingsSectionTitle(title = "Sound & Haptics")
                SettingsGroupCard(tint = AuroraGlassTint.VIOLET) {
                    SettingsGroupedSwitchRow(
                        title = "Notification Sound",
                        subtitle = "Synthesize pleasant chime tone on incoming alerts",
                        checked = settings.notificationSound,
                        onCheckedChange = { onUpdateNotification("sound", it) }
                    )
                    SettingsRowDivider(hasLeadingIcon = false)
                    SettingsGroupedSwitchRow(
                        title = "Tactile Haptics (Google Pixel Style)",
                        subtitle = "Micro-vibrations for DMs, games, emoji reactions & photo editor",
                        checked = settings.notificationVibration,
                        onCheckedChange = { enabled ->
                            onUpdateNotification("vibration", enabled)
                            EchoHapticManager.getInstance(context).isVibrationEnabled = enabled
                            if (enabled) {
                                EchoHapticManager.getInstance(context).performPixelClick(view)
                            }
                        }
                    )
                    SettingsRowDivider(hasLeadingIcon = false)
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Test Tactile Haptics",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = primaryInk
                        )
                        Text(
                            text = if (settings.notificationVibration) {
                                "Tap buttons to feel subtle haptic waveforms"
                            } else {
                                "Vibration is currently muted in settings"
                            },
                            fontSize = 12.sp,
                            color = secondaryInk
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    EchoHapticManager.getInstance(context).performPixelClick(view)
                                    Toast.makeText(context, "Pixel Click", Toast.LENGTH_SHORT).show()
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                ),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                enabled = settings.notificationVibration
                            ) {
                                Text("Pixel", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                            }
                            Button(
                                onClick = {
                                    EchoHapticManager.getInstance(context).performTelegramMessageSent(view)
                                    Toast.makeText(context, "Telegram Sent", Toast.LENGTH_SHORT).show()
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f)
                                ),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                enabled = settings.notificationVibration
                            ) {
                                Text("Telegram", fontSize = 12.sp, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.SemiBold)
                            }
                            Button(
                                onClick = {
                                    EchoHapticManager.getInstance(context).performMessengerEmojiBurst(view)
                                    Toast.makeText(context, "Messenger Burst", Toast.LENGTH_SHORT).show()
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.14f)
                                ),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                enabled = settings.notificationVibration
                            ) {
                                Text("Messenger", fontSize = 12.sp, color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }

        item {
            SettingsGroupedActionCard(
                label = "Send Test Push Notification",
                icon = Icons.Default.NotificationsActive,
                onClick = {
                    EchoHaptics.confirm(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                    FcmNotificationManager.simulateIncomingPush(
                        context = context,
                        senderName = "EchoTalk",
                        message = "This is a local test notification."
                    )
                },
                tint = AuroraGlassTint.CYAN
            )
        }
    }
}

@Composable
internal fun SettingsRoomsPage(
    settings: EchoSettings,
    micPermissionGranted: Boolean,
    semanticTokens: SemanticColorTokens,
    onUpdateInvitations: (Boolean) -> Unit,
    onUpdateCalls: (Boolean) -> Unit,
    onUpdateMuteRooms: (Boolean) -> Unit,
    onRequestMicPermission: () -> Unit
) {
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
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SettingsSectionTitle(title = "Rooms & Calls")
                SettingsGroupCard(tint = AuroraGlassTint.CYAN) {
                    SettingsGroupedSwitchRow(
                        title = "Allow Room Invitations",
                        subtitle = "Permit friends to invite you into live voice stages and group rooms",
                        checked = settings.allowRoomInvitations,
                        onCheckedChange = onUpdateInvitations
                    )
                    SettingsRowDivider(hasLeadingIcon = false)
                    SettingsGroupedSwitchRow(
                        title = "Allow Incoming Calls",
                        subtitle = "Receive 1v1 audio and video calls from accepted connections",
                        checked = settings.allowIncomingCalls,
                        onCheckedChange = onUpdateCalls
                    )
                    SettingsRowDivider(hasLeadingIcon = false)
                    SettingsGroupedSwitchRow(
                        title = "Mute Room Notifications",
                        subtitle = "Silence background notifications while participating in voice stages",
                        checked = settings.muteRoomNotifications,
                        onCheckedChange = onUpdateMuteRooms
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SettingsSectionTitle(title = "Permissions")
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
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        ) {
                            Icon(
                                imageVector = if (micPermissionGranted) Icons.Default.Mic else Icons.Default.MicOff,
                                contentDescription = if (micPermissionGranted) "Microphone active" else "Microphone permission required",
                                tint = if (micPermissionGranted) semanticTokens.success else semanticTokens.error,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Microphone Permission",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = primaryInk
                                )
                                Text(
                                    text = if (micPermissionGranted) {
                                        "Hardware access granted for voice notes and calls"
                                    } else {
                                        "Permission required for voice notes and audio calls"
                                    },
                                    fontSize = 12.sp,
                                    color = secondaryInk
                                )
                            }
                        }
                        if (!micPermissionGranted) {
                            Button(
                                onClick = onRequestMicPermission,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text("Grant", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(semanticTokens.success.copy(alpha = 0.16f))
                                    .padding(horizontal = 9.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "Active",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = semanticTokens.success
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SettingsHelpPage(
    onOpenSupport: () -> Unit,
    onOpenUserGuide: () -> Unit,
    onReplayOnboarding: () -> Unit,
    onShareApp: () -> Unit,
    onOpenFaq: () -> Unit,
    onReportProblem: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenTerms: () -> Unit,
    semanticColors: SemanticInteractionColors
) {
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
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SettingsSectionTitle(title = "Support & Resources")
                SettingsGroupCard(tint = AuroraGlassTint.CYAN) {
                    SettingsGroupedNavRow(
                        icon = Icons.Default.SupportAgent,
                        title = "Help and support",
                        subtitle = "Report a problem, suggest an idea, and track updates",
                        trailingValue = "Open",
                        rowTestTag = "settings_help_support_button",
                        onClick = onOpenSupport
                    )
                    SettingsRowDivider()
                    SettingsGroupedNavRow(
                        icon = Icons.AutoMirrored.Filled.MenuBook,
                        title = "User Guide & Pro Tips",
                        subtitle = "Zero-cloud private DMs, spatial audio, and arcade cheatsheet",
                        trailingValue = "Open Guide",
                        onClick = onOpenUserGuide
                    )
                    SettingsRowDivider()
                    SettingsGroupedNavRow(
                        icon = Icons.Default.Share,
                        title = "Share EchoTalks App",
                        subtitle = "Invite friends with your handle via Android Share Sheet",
                        trailingValue = "Share",
                        onClick = onShareApp
                    )
                    SettingsRowDivider()
                    SettingsGroupedNavRow(
                        icon = Icons.Default.PlayCircleOutline,
                        title = "Replay Onboarding Flow",
                        subtitle = "Walk through the 7-step welcome experience again",
                        trailingValue = "Replay",
                        onClick = onReplayOnboarding
                    )
                    SettingsRowDivider()
                    SettingsGroupedNavRow(
                        icon = Icons.AutoMirrored.Filled.HelpOutline,
                        title = "Help & FAQ",
                        subtitle = "Answers to common questions about spatial audio, games, and privacy",
                        trailingValue = "View",
                        onClick = onOpenFaq
                    )
                    SettingsRowDivider()
                    SettingsGroupedNavRow(
                        icon = Icons.Default.BugReport,
                        title = "Report a Problem",
                        subtitle = "Send crash reports, audio glitch logs, or general feedback",
                        trailingValue = "Submit",
                        onClick = onReportProblem
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SettingsSectionTitle(title = "Legal")
                SettingsGroupCard(tint = AuroraGlassTint.BLUE) {
                    SettingsGroupedNavRow(
                        icon = Icons.Default.Policy,
                        title = "Privacy Policy",
                        subtitle = "Read our zero cross-syncing and ephemeral chat commitments",
                        trailingValue = "Read",
                        onClick = onOpenPrivacy
                    )
                    SettingsRowDivider()
                    SettingsGroupedNavRow(
                        icon = Icons.Default.Description,
                        title = "Terms of Service",
                        subtitle = "Community standards, safety rules, and service terms",
                        trailingValue = "Read",
                        onClick = onOpenTerms
                    )
                }
            }
        }

        item {
            SettingsGroupCard(tint = AuroraGlassTint.BLUE) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "EchoTalks for Android",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = primaryInk
                        )
                        Text(
                            text = "Version ${BuildConfig.VERSION_NAME} • Build ${BuildConfig.VERSION_CODE}",
                            fontSize = 12.sp,
                            color = secondaryInk
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(semanticColors.blueConfirm.copy(alpha = 0.16f))
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "Latest",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = semanticColors.blueConfirm
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun SettingsChessPage(
    settings: EchoSettings,
    repository: EchoTalkRepository
) {
    val context = LocalContext.current
    val chessHaptics = remember(context) { ChessHaptics.getInstance(context) }
    val floatingBottomClearance = LocalFloatingBottomBarClearance.current
    val primaryInk = activeSpecialTextPrimary()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = floatingBottomClearance + 20.dp
        )
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SettingsSectionTitle(title = "Board & Pieces")
                SettingsGroupCard(tint = AuroraGlassTint.CYAN) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Board Material", fontSize = 14.5.sp, fontWeight = FontWeight.Medium, color = primaryInk)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("slate" to "Slate", "wood" to "Wood", "marble" to "Marble", "glass" to "Glass").forEach { (id, label) ->
                                val selected = settings.chessBoardMaterial == id
                                FilterChip(
                                    selected = selected,
                                    onClick = { repository.updateChessBoardMaterial(id) },
                                    label = { Text(label, fontSize = 11.sp) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    SettingsRowDivider(hasLeadingIcon = false)
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Piece Set", fontSize = 14.5.sp, fontWeight = FontWeight.Medium, color = primaryInk)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("staunton" to "Staunton", "neo" to "Neo", "classic" to "Classic", "minimal" to "Minimal").forEach { (id, label) ->
                                val selected = settings.chessPieceSet == id
                                FilterChip(
                                    selected = selected,
                                    onClick = { repository.updateChessPieceSet(id) },
                                    label = { Text(label, fontSize = 11.sp) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SettingsSectionTitle(title = "Motion, Sound & Haptics")
                SettingsGroupCard(tint = AuroraGlassTint.CYAN) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Animation Speed", fontSize = 14.5.sp, fontWeight = FontWeight.Medium, color = primaryInk)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("instant" to "Instant", "fast" to "Fast", "normal" to "Normal").forEach { (id, label) ->
                                FilterChip(
                                    selected = settings.chessAnimationSpeed == id,
                                    onClick = { repository.updateChessAnimationSpeed(id) },
                                    label = { Text(label, fontSize = 11.sp) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    SettingsRowDivider(hasLeadingIcon = false)
                    SettingsGroupedSwitchRow(
                        title = "Chess Sound Effects",
                        subtitle = "Soft wooden piece clicks and game cues (off by default)",
                        checked = settings.chessSoundsEnabled,
                        onCheckedChange = { enabled ->
                            repository.updateChessSoundsEnabled(enabled)
                            ChessSoundManager.getInstance(context).setMuted(!enabled)
                            if (enabled) ChessSoundManager.playMove(context)
                        }
                    )
                    SettingsRowDivider(hasLeadingIcon = false)
                    SettingsGroupedSwitchRow(
                        title = "Chess Haptics",
                        subtitle = "Tactile feedback for piece select, capture, check & win (paused in Lite & battery saver)",
                        checked = settings.chessHapticsEnabled,
                        onCheckedChange = { enabled ->
                            repository.updateChessHapticsEnabled(enabled)
                            chessHaptics.enabled = enabled
                            if (enabled) chessHaptics.play(ChessHaptics.Event.SELECT)
                        }
                    )
                    SettingsRowDivider(hasLeadingIcon = false)
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Chess Haptics Intensity", fontSize = 14.5.sp, fontWeight = FontWeight.Medium, color = primaryInk)
                            Text(
                                text = "${(settings.chessHapticsIntensity * 100).toInt()}%",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = settings.chessHapticsIntensity,
                            onValueChange = {
                                repository.updateChessHapticsIntensity(it)
                                chessHaptics.intensity = it
                            },
                            valueRange = 0.2f..1.5f,
                            enabled = settings.chessHapticsEnabled
                        )
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SettingsSectionTitle(title = "Gameplay & Wellbeing")
                SettingsGroupCard(tint = AuroraGlassTint.BLUE) {
                    SettingsGroupedSwitchRow(
                        title = "Enable Premoves",
                        subtitle = "Queue your next move while waiting for your opponent",
                        checked = settings.chessPremoveEnabled,
                        onCheckedChange = { repository.updateChessPremoveEnabled(it) }
                    )
                    SettingsRowDivider(hasLeadingIcon = false)
                    SettingsGroupedSwitchRow(
                        title = "Chess960 Default",
                        subtitle = "Start offline AI / Pass & Play games with Fischer Random setup",
                        checked = settings.chess960Enabled,
                        onCheckedChange = { repository.updateChess960Enabled(it) }
                    )
                    SettingsRowDivider(hasLeadingIcon = false)
                    SettingsGroupedSwitchRow(
                        title = "Gentle Break Reminders",
                        subtitle = "Suggest a short pause after 45 minutes of continuous play (off by default)",
                        checked = settings.chessBreakRemindersEnabled,
                        onCheckedChange = { repository.updateChessBreakRemindersEnabled(it) }
                    )
                }
            }
        }
    }
}

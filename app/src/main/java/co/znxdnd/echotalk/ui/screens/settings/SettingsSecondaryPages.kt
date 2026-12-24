package co.znxdnd.echotalk.ui.screens.settings

import android.view.HapticFeedbackConstants
import co.znxdnd.echotalk.utils.EchoHaptics
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.Surface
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
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.ui.theme.auroraGlassBorder
import co.znxdnd.echotalk.ui.theme.echoAdaptiveSurfaceColor
import co.znxdnd.echotalk.utils.EchoHapticManager

@Composable
internal fun SettingsNotificationsPage(
    settings: EchoSettings,
    onUpdateNotification: (String, Boolean) -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val notifPrefRepo = remember(context) {
        NotificationPreferenceRepository.getInstance(context)
    }
    val quietHours by notifPrefRepo.quietHours.collectAsState()
    val floatingBottomClearance = LocalFloatingBottomBarClearance.current
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = floatingBottomClearance + 16.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            SettingsFullPageSwitchCard(
                title = "Direct Messages",
                subtitle = "Alert on private 1v1 incoming messages",
                checked = settings.notifyDirectMessages,
                onCheckedChange = { onUpdateNotification("dm", it) }
            )
        }
        item {
            SettingsFullPageSwitchCard(
                title = "Quiet Hours (23:00 – 07:00)",
                subtitle = "Silence non-urgent alerts overnight while keeping calls active",
                checked = quietHours.enabled,
                onCheckedChange = { enabled ->
                    EchoHaptics.tick(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                    notifPrefRepo.setQuietHoursEnabled(enabled)
                }
            )
        }
        item {
            SettingsFullPageSwitchCard(
                title = "Quiet in Active Conversation",
                subtitle = "Avoid duplicate alerts for the chat or room you currently have open",
                checked = quietHours.activeConversationSuppression,
                onCheckedChange = { enabled ->
                    EchoHaptics.tick(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                    notifPrefRepo.setActiveConversationSuppression(enabled)
                }
            )
        }
        item {
            SettingsFullPageSwitchCard(
                title = "Room Invitations",
                subtitle = "Notify when invited to live audio lounges or private rooms",
                checked = settings.notifyRoomInvitations,
                onCheckedChange = { onUpdateNotification("room_invite", it) }
            )
        }
        item {
            SettingsFullPageSwitchCard(
                title = "Missed Voice Calls",
                subtitle = "Alert on missed calls from connections",
                checked = settings.notifyMissedCalls,
                onCheckedChange = { onUpdateNotification("missed_call", it) }
            )
        }
        item {
            SettingsFullPageSwitchCard(
                title = "System Notifications",
                subtitle = "Important security announcements and maintenance updates",
                checked = settings.notifySystem,
                onCheckedChange = { onUpdateNotification("system", it) }
            )
        }
        item {
            SettingsFullPageSwitchCard(
                title = "Notification Sound",
                subtitle = "Synthesize pleasant chime tone on incoming alerts",
                checked = settings.notificationSound,
                onCheckedChange = { onUpdateNotification("sound", it) }
            )
        }
        item {
            SettingsFullPageSwitchCard(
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
        }
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Test Tactile Haptics", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(
                        text = if (settings.notificationVibration) {
                            "Tap buttons to feel subtle haptic waveforms"
                        } else {
                            "Vibration is currently muted in settings"
                        },
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = {
                                EchoHapticManager.getInstance(context).performPixelClick(view)
                                Toast.makeText(context, "Pixel Click", Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = echoAdaptiveSurfaceColor(AuroraGlassTint.CYAN, MaterialTheme.colorScheme.surface)
                            ),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            enabled = settings.notificationVibration
                        ) {
                            Text("Pixel", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = {
                                EchoHapticManager.getInstance(context).performTelegramMessageSent(view)
                                Toast.makeText(context, "Telegram Sent", Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = echoAdaptiveSurfaceColor(AuroraGlassTint.CYAN, MaterialTheme.colorScheme.surface)
                            ),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            enabled = settings.notificationVibration
                        ) {
                            Text("Telegram", fontSize = 11.sp, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = {
                                EchoHapticManager.getInstance(context).performMessengerEmojiBurst(view)
                                Toast.makeText(context, "Messenger Burst", Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = echoAdaptiveSurfaceColor(AuroraGlassTint.CYAN, MaterialTheme.colorScheme.surface)
                            ),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            enabled = settings.notificationVibration
                        ) {
                            Text("Messenger", fontSize = 11.sp, color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
        item {
            Button(
                onClick = {
                    EchoHaptics.confirm(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                    FcmNotificationManager.simulateIncomingPush(
                        context = context,
                        senderName = "EchoTalk",
                        message = "This is a local test notification."
                    )
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Icon(
                    Icons.Default.NotificationsActive,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    "Send Test Push Notification",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.Bold
                )
            }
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
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = floatingBottomClearance + 16.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            SettingsFullPageSwitchCard(
                title = "Allow Room Invitations",
                subtitle = "Permit friends to invite you into live voice stages and group rooms",
                checked = settings.allowRoomInvitations,
                onCheckedChange = onUpdateInvitations
            )
        }
        item {
            SettingsFullPageSwitchCard(
                title = "Allow Incoming Calls",
                subtitle = "Receive 1v1 audio and video calls from accepted connections",
                checked = settings.allowIncomingCalls,
                onCheckedChange = onUpdateCalls
            )
        }
        item {
            SettingsFullPageSwitchCard(
                title = "Mute Room Notifications",
                subtitle = "Silence background notifications while participating in voice stages",
                checked = settings.muteRoomNotifications,
                onCheckedChange = onUpdateMuteRooms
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
                        Icon(
                            if (micPermissionGranted) Icons.Default.Mic else Icons.Default.MicOff,
                            contentDescription = if (micPermissionGranted) "Microphone active" else "Microphone permission required",
                            tint = if (micPermissionGranted) semanticTokens.success else semanticTokens.error
                        )
                        Column {
                            Text("Microphone Permission", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text(
                                text = if (micPermissionGranted) {
                                    "Hardware access granted for live voice stages"
                                } else {
                                    "Permission required for voice rooms and audio calls"
                                },
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (!micPermissionGranted) {
                        Button(
                            onClick = onRequestMicPermission,
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Grant", fontSize = 11.sp)
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(semanticTokens.success.copy(alpha = 0.2f))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text("Active", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = semanticTokens.success)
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
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = floatingBottomClearance + 16.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            SettingsFullPageActionRow(
                icon = Icons.Default.SupportAgent,
                title = "Help and support",
                subtitle = "Report a problem, suggest an idea, and track updates",
                actionLabel = "Open",
                buttonTestTag = "settings_help_support_button",
                onClick = onOpenSupport
            )
        }
        item {
            SettingsFullPageActionRow(
                icon = Icons.AutoMirrored.Filled.MenuBook,
                title = "User Guide & Pro Tips",
                subtitle = "Zero-cloud private DMs, spatial audio, and arcade cheatsheet",
                actionLabel = "Open Guide",
                onClick = onOpenUserGuide
            )
        }
        item {
            SettingsFullPageActionRow(
                icon = Icons.Default.Share,
                title = "Share EchoTalks App",
                subtitle = "Invite friends with your handle via Android Share Sheet",
                actionLabel = "Share",
                onClick = onShareApp
            )
        }
        item {
            SettingsFullPageActionRow(
                icon = Icons.Default.PlayCircleOutline,
                title = "Replay Onboarding Flow",
                subtitle = "Walk through the 7-step welcome experience again",
                actionLabel = "Replay",
                onClick = onReplayOnboarding
            )
        }
        item {
            SettingsFullPageActionRow(
                icon = Icons.AutoMirrored.Filled.HelpOutline,
                title = "Help & FAQ",
                subtitle = "Answers to common questions about spatial audio, games, and privacy",
                actionLabel = "View",
                onClick = onOpenFaq
            )
        }
        item {
            SettingsFullPageActionRow(
                icon = Icons.Default.BugReport,
                title = "Report a Problem",
                subtitle = "Send crash reports, audio glitch logs, or general feedback",
                actionLabel = "Submit",
                onClick = onReportProblem
            )
        }
        item {
            SettingsFullPageActionRow(
                icon = Icons.Default.Policy,
                title = "Privacy Policy",
                subtitle = "Read our zero cross-syncing and ephemeral chat commitments",
                actionLabel = "Read",
                onClick = onOpenPrivacy
            )
        }
        item {
            SettingsFullPageActionRow(
                icon = Icons.Default.Description,
                title = "Terms of Service",
                subtitle = "Community standards, safety rules, and service terms",
                actionLabel = "Read",
                onClick = onOpenTerms
            )
        }
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = echoAdaptiveSurfaceColor(AuroraGlassTint.BLUE, MaterialTheme.colorScheme.surfaceVariant),
                border = if (ThemeManager.colors.isAuroraPulse) auroraGlassBorder(1f, AuroraGlassTint.BLUE) else null
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("EchoTalks for Android", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "Version ${BuildConfig.VERSION_NAME} • Build ${BuildConfig.VERSION_CODE}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(semanticColors.blueConfirm.copy(alpha = 0.2f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text("Latest", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = semanticColors.blueConfirm)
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
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = floatingBottomClearance + 24.dp)
    ) {
        item {
            SettingsCategoryGroupHeader(title = "BOARD & PIECES")
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = echoAdaptiveSurfaceColor(AuroraGlassTint.CYAN, MaterialTheme.colorScheme.surfaceVariant),
                border = if (ThemeManager.colors.isAuroraPulse) auroraGlassBorder(0.8f, AuroraGlassTint.CYAN) else null
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Board Material", fontSize = 13.sp, fontWeight = FontWeight.Bold)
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
                    Text("Piece Set", fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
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

        item {
            SettingsCategoryGroupHeader(title = "MOTION, SOUND & HAPTICS")
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = echoAdaptiveSurfaceColor(AuroraGlassTint.CYAN, MaterialTheme.colorScheme.surfaceVariant),
                border = if (ThemeManager.colors.isAuroraPulse) auroraGlassBorder(0.8f, AuroraGlassTint.CYAN) else null
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Animation Speed", fontSize = 13.sp, fontWeight = FontWeight.Bold)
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
            }
        }

        item {
            SettingsFullPageSwitchCard(
                title = "Chess Sound Effects",
                subtitle = "Soft wooden piece clicks and game cues (off by default)",
                checked = settings.chessSoundsEnabled,
                onCheckedChange = { enabled ->
                    repository.updateChessSoundsEnabled(enabled)
                    ChessSoundManager.getInstance(context).setMuted(!enabled)
                    if (enabled) ChessSoundManager.playMove(context)
                }
            )
        }

        item {
            SettingsFullPageSwitchCard(
                title = "Chess Haptics",
                subtitle = "Tactile feedback for piece select, capture, check & win (paused in Lite & battery saver)",
                checked = settings.chessHapticsEnabled,
                onCheckedChange = { enabled ->
                    repository.updateChessHapticsEnabled(enabled)
                    chessHaptics.enabled = enabled
                    if (enabled) chessHaptics.play(ChessHaptics.Event.SELECT)
                }
            )
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = echoAdaptiveSurfaceColor(AuroraGlassTint.CYAN, MaterialTheme.colorScheme.surfaceVariant),
                border = if (ThemeManager.colors.isAuroraPulse) auroraGlassBorder(0.8f, AuroraGlassTint.CYAN) else null
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Chess Haptics Intensity", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text("${(settings.chessHapticsIntensity * 100).toInt()}%", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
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

        item {
            SettingsCategoryGroupHeader(title = "GAMEPLAY & WELLBEING")
        }

        item {
            SettingsFullPageSwitchCard(
                title = "Enable Premoves",
                subtitle = "Queue your next move while waiting for your opponent",
                checked = settings.chessPremoveEnabled,
                onCheckedChange = { repository.updateChessPremoveEnabled(it) }
            )
        }

        item {
            SettingsFullPageSwitchCard(
                title = "Chess960 Default",
                subtitle = "Start offline AI / Pass & Play games with Fischer Random setup",
                checked = settings.chess960Enabled,
                onCheckedChange = { repository.updateChess960Enabled(it) }
            )
        }

        item {
            SettingsFullPageSwitchCard(
                title = "Gentle Break Reminders",
                subtitle = "Suggest a short pause after 45 minutes of continuous play (off by default)",
                checked = settings.chessBreakRemindersEnabled,
                onCheckedChange = { repository.updateChessBreakRemindersEnabled(it) }
            )
        }
    }
}

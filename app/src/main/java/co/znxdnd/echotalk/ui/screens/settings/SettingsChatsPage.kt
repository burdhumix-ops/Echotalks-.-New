package co.znxdnd.echotalk.ui.screens.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import co.znxdnd.echotalk.data.local.EchoSettings
import co.znxdnd.echotalk.ui.components.LocalFloatingBottomBarClearance
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.SemanticColorTokens
import co.znxdnd.echotalk.ui.theme.activeSpecialTextSecondary

@Composable
internal fun SettingsChatsPage(
    settings: EchoSettings,
    semanticTokens: SemanticColorTokens,
    onUpdateReadReceipts: (Boolean) -> Unit,
    onUpdateTypingIndicators: (Boolean) -> Unit,
    onUpdateEnterKey: (Boolean) -> Unit,
    onUpdateTimestamps: (Boolean) -> Unit,
    onUpdateAutoDownloadImages: (Boolean) -> Unit,
    onUpdateAutoDownloadAudio: (Boolean) -> Unit,
    onUpdateKeepMusicInBackground: (Boolean) -> Unit,
    onUpdateOpenSettingsOnLaunch: (Boolean) -> Unit,
    onClearLocalCache: () -> Unit
) {
    val floatingBottomClearance = LocalFloatingBottomBarClearance.current
    val ctx = LocalContext.current
    val notifHidden = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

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
                SettingsSectionTitle(title = "Messaging")
                SettingsGroupCard(tint = AuroraGlassTint.CYAN) {
                    SettingsGroupedSwitchRow(
                        title = "Read Receipts",
                        subtitle = "Let friends see when you have read their messages",
                        checked = settings.readReceipts,
                        onCheckedChange = onUpdateReadReceipts,
                        switchTestTag = "settings_chats_read_receipts_switch"
                    )
                    SettingsRowDivider(hasLeadingIcon = false)
                    SettingsGroupedSwitchRow(
                        title = "Typing Indicators",
                        subtitle = "Show when you are typing and see when friends are typing",
                        checked = settings.typingIndicators,
                        onCheckedChange = onUpdateTypingIndicators,
                        switchTestTag = "settings_chats_typing_indicators_switch"
                    )
                    SettingsRowDivider(hasLeadingIcon = false)
                    SettingsGroupedSwitchRow(
                        title = "Enter Key Sends",
                        subtitle = "Pressing enter on the software keyboard immediately sends message",
                        checked = settings.enterKeySends,
                        onCheckedChange = onUpdateEnterKey
                    )
                    SettingsRowDivider(hasLeadingIcon = false)
                    SettingsGroupedSwitchRow(
                        title = "Show Timestamps",
                        subtitle = "Display send and receive timestamps next to message bubbles",
                        checked = settings.showTimestamps,
                        onCheckedChange = onUpdateTimestamps
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SettingsSectionTitle(title = "Media & Playback")
                SettingsGroupCard(tint = AuroraGlassTint.BLUE) {
                    SettingsGroupedSwitchRow(
                        title = "Auto-download Images",
                        subtitle = "Automatically load photo attachments over Wi-Fi and mobile data",
                        checked = settings.autoDownloadImages,
                        onCheckedChange = onUpdateAutoDownloadImages
                    )
                    SettingsRowDivider(hasLeadingIcon = false)
                    SettingsGroupedSwitchRow(
                        title = "Auto-download Audio",
                        subtitle = "Preload voice note waveforms and audio clips for instant playback",
                        checked = settings.autoDownloadAudio,
                        onCheckedChange = onUpdateAutoDownloadAudio
                    )
                    SettingsRowDivider(hasLeadingIcon = false)
                    SettingsGroupedSwitchRow(
                        title = "Keep music playing in the background",
                        subtitle = "On by default. Keeps music playing with lock-screen controls after you leave EchoTalk.",
                        checked = settings.keepMusicPlayingInBackground,
                        onCheckedChange = onUpdateKeepMusicInBackground,
                        switchTestTag = "settings_keep_music_background_switch"
                    )
                }
                if (notifHidden && settings.keepMusicPlayingInBackground) {
                    SettingsSectionCaption(
                        text = "Music still plays, but lock-screen controls are hidden because notifications are turned off.",
                        modifier = Modifier.testTag("settings_music_controls_hidden_notice")
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SettingsSectionTitle(title = "Startup")
                SettingsGroupCard(tint = AuroraGlassTint.CYAN) {
                    SettingsGroupedSwitchRow(
                        title = "Open Settings when I open the app",
                        subtitle = "Start directly on the Settings tab instead of Discover",
                        checked = settings.openSettingsOnLaunch,
                        onCheckedChange = onUpdateOpenSettingsOnLaunch,
                        switchTestTag = "settings_open_on_launch_switch"
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SettingsSectionTitle(title = "Retention & Cache")
                SettingsGroupCard(
                    tint = AuroraGlassTint.BLUE,
                    containerColor = semanticTokens.info.copy(alpha = 0.12f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.HourglassBottom,
                            contentDescription = null,
                            tint = semanticTokens.info,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "24-Hour DM Retention Active",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = semanticTokens.info
                            )
                            Text(
                                text = "Direct messages expire server-side and clear from local cache 24 hours after creation (separate from view-once opening). Standard rooms purge at 24h and VIP rooms at 48h.",
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                color = activeSpecialTextSecondary()
                            )
                        }
                    }
                }
                SettingsGroupedActionCard(
                    label = "Clear Local Chat Cache",
                    icon = Icons.Default.CleaningServices,
                    isDestructive = true,
                    onClick = onClearLocalCache
                )
            }
        }
    }
}

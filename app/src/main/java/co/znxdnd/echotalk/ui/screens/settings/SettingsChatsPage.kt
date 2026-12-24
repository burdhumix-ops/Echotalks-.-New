package co.znxdnd.echotalk.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.data.local.EchoSettings
import co.znxdnd.echotalk.ui.components.LocalFloatingBottomBarClearance
import co.znxdnd.echotalk.ui.theme.SemanticColorTokens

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
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = floatingBottomClearance + 16.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            SettingsFullPageSwitchCard(
                title = "Read Receipts",
                subtitle = "Let friends see when you have read their messages",
                checked = settings.readReceipts,
                onCheckedChange = onUpdateReadReceipts,
                modifier = Modifier.testTag("settings_chats_read_receipts_switch")
            )
        }
        item {
            SettingsFullPageSwitchCard(
                title = "Typing Indicators",
                subtitle = "Show when you are typing and see when friends are typing",
                checked = settings.typingIndicators,
                onCheckedChange = onUpdateTypingIndicators,
                modifier = Modifier.testTag("settings_chats_typing_indicators_switch")
            )
        }
        item {
            SettingsFullPageSwitchCard(
                title = "Enter Key Sends",
                subtitle = "Pressing enter on the software keyboard immediately sends message",
                checked = settings.enterKeySends,
                onCheckedChange = onUpdateEnterKey
            )
        }
        item {
            SettingsFullPageSwitchCard(
                title = "Show Timestamps",
                subtitle = "Display send and receive timestamps next to message bubbles",
                checked = settings.showTimestamps,
                onCheckedChange = onUpdateTimestamps
            )
        }
        item {
            SettingsFullPageSwitchCard(
                title = "Auto-download Images",
                subtitle = "Automatically load photo attachments over Wi-Fi and mobile data",
                checked = settings.autoDownloadImages,
                onCheckedChange = onUpdateAutoDownloadImages
            )
        }
        item {
            SettingsFullPageSwitchCard(
                title = "Auto-download Audio",
                subtitle = "Preload voice note waveforms and audio clips for instant playback",
                checked = settings.autoDownloadAudio,
                onCheckedChange = onUpdateAutoDownloadAudio
            )
        }
        item {
            SettingsFullPageSwitchCard(
                title = "Keep music playing in the background",
                subtitle = "Off by default. Turn on to keep music playing with lock-screen controls after you leave EchoTalk",
                checked = settings.keepMusicPlayingInBackground,
                onCheckedChange = onUpdateKeepMusicInBackground,
                modifier = Modifier.testTag("settings_keep_music_background_switch")
            )
        }
        item {
            SettingsFullPageSwitchCard(
                title = "Open Settings when I open the app",
                subtitle = "Start directly on the Settings tab instead of Discover",
                checked = settings.openSettingsOnLaunch,
                onCheckedChange = onUpdateOpenSettingsOnLaunch,
                modifier = Modifier.testTag("settings_open_on_launch_switch")
            )
        }
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = semanticTokens.info.copy(alpha = 0.14f)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Default.HourglassBottom,
                        contentDescription = null,
                        tint = semanticTokens.info,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            "24-Hour DM Retention Active",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = semanticTokens.info
                        )
                        Text(
                            "Direct messages expire server-side and clear from local cache 24 hours after creation (separate from view-once opening). Standard rooms purge at 24h and VIP rooms at 48h.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        item {
            SettingsFullPageActionRow(
                icon = Icons.Default.CleaningServices,
                title = "Clear Local Chat Cache",
                subtitle = "Purge local message cache from Room SQLite database",
                actionLabel = "Clear Cache",
                isDestructive = true,
                onClick = onClearLocalCache
            )
        }
    }
}

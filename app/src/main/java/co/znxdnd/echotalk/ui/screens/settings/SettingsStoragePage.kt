package co.znxdnd.echotalk.ui.screens.settings

import android.text.format.Formatter
import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.data.local.OfflineQueueManager
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.data.repository.StoriesRepository
import co.znxdnd.echotalk.data.storage.DriveManager
import co.znxdnd.echotalk.data.stories.DriveService
import co.znxdnd.echotalk.media.MusicCacheManager
import co.znxdnd.echotalk.ui.components.LocalFloatingBottomBarClearance
import co.znxdnd.echotalk.ui.screens.storage.DriveConnectionStatusCard
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.SemanticColorTokens
import co.znxdnd.echotalk.ui.theme.echoAdaptiveSurfaceColor
import co.znxdnd.echotalk.utils.EchoHapticManager
import co.znxdnd.echotalk.utils.EchoHaptics
import kotlinx.coroutines.launch

@Composable
internal fun SettingsStoragePage(
    repository: EchoTalkRepository,
    roomTasksCount: Int,
    googleEmail: String?,
    semanticTokens: SemanticColorTokens,
    onOpenManageStorage: () -> Unit = {},
    onChangeEmail: () -> Unit = {}
) {
    val context = LocalContext.current
    val view = LocalView.current
    val coroutineScope = rememberCoroutineScope()
    val storiesRepository = remember(context) { StoriesRepository.getInstance(context) }
    val pendingStoryCleanups by storiesRepository.pendingCleanupCount.collectAsState()
    val driveManager = remember(context) { DriveManager.getInstance(context) }
    val driveBackupStatus by driveManager.lastBackupStatus.collectAsState()
    val backupDriveEmail by driveManager.connectedAccountEmail.collectAsState()
    val isDriveConnected = DriveService.isConnected(context) || driveManager.isConfigured()
    val resolvedDriveEmail = DriveService.getConnectedEmail(context) ?: backupDriveEmail

    val floatingBottomClearance = LocalFloatingBottomBarClearance.current
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = floatingBottomClearance + 16.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            DriveConnectionStatusCard(
                isConnected = isDriveConnected,
                driveEmail = resolvedDriveEmail,
                signedInGoogleEmail = googleEmail,
                backupStatus = driveBackupStatus,
                onManageOrConnect = onOpenManageStorage,
                onDisconnect = {
                    DriveService.setConnected(context, false)
                    driveManager.clearSessionToken()
                    Toast.makeText(context, "Google Drive disconnected", Toast.LENGTH_SHORT).show()
                },
                onChangeEmail = onChangeEmail
            )
        }
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Storage, contentDescription = null, tint = semanticTokens.info, modifier = Modifier.size(18.dp))
                        Text("Local History Only", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = "Chat history stays in your account-scoped local Room database and is cleared on sign-out or account delete.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        item {
            var breakdown by remember {
                mutableStateOf(co.znxdnd.echotalk.core.storage.StorageCleanupHelper.measure(context))
            }
            val totalFormatted = remember(breakdown, roomTasksCount) {
                Formatter.formatShortFileSize(context, breakdown.cacheBytes + breakdown.databaseBytes)
            }
            val cacheFormatted = remember(breakdown) {
                Formatter.formatShortFileSize(context, breakdown.cacheBytes)
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Local Storage Usage", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "$totalFormatted SQLite & Cache",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = "Temporary cache: $cacheFormatted • Databases & user files preserved automatically.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            EchoHaptics.confirm(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                            val res = co.znxdnd.echotalk.core.storage.StorageCleanupHelper.clearTemporaryCache(context)
                            breakdown = co.znxdnd.echotalk.core.storage.StorageCleanupHelper.measure(context)
                            val freedFormatted = Formatter.formatShortFileSize(context, res.freedBytes)
                            Toast.makeText(
                                context,
                                context.getString(co.znxdnd.echotalk.R.string.storage_cache_cleared, freedFormatted),
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = echoAdaptiveSurfaceColor(AuroraGlassTint.CYAN, MaterialTheme.colorScheme.surface)
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("settings_clear_cache_button")
                    ) {
                        Text(
                            androidx.compose.ui.res.stringResource(co.znxdnd.echotalk.R.string.storage_clear_cache_action),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
        item {
            val musicCacheManager = remember(context) { MusicCacheManager.getInstance(context) }
            val musicCacheStats by musicCacheManager.stats.collectAsState()
            val musicSizeLabel = Formatter.formatShortFileSize(context, musicCacheStats.usedBytes)
            val musicCapLabel = Formatter.formatShortFileSize(context, musicCacheStats.maxBytes)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_music_cache_card"),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Cached Music", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = "$musicSizeLabel / $musicCapLabel",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("settings_music_cache_size")
                        )
                    }
                    Text(
                        text = "${musicCacheStats.trackCount} licensed or uploaded tracks cached offline. YouTube tracks are online only and never cached.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            EchoHaptics.confirm(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                            val freed = musicCacheManager.clearAll()
                            val freedFormatted = Formatter.formatShortFileSize(context, freed)
                            Toast.makeText(context, "Cleared $freedFormatted of cached music", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = echoAdaptiveSurfaceColor(AuroraGlassTint.CYAN, MaterialTheme.colorScheme.surface)
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("settings_clear_music_cache_button")
                    ) {
                        Text(
                            "Clear Cached Music",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Pending Offline Messages", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(semanticTokens.warning.copy(alpha = 0.2f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text("$roomTasksCount in queue", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = semanticTokens.warning)
                        }
                    }
                    Text(
                        text = "Messages sent during offline mode are queued locally in SQLite and flushed automatically when online.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            EchoHaptics.confirm(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                            coroutineScope.launch {
                                OfflineQueueManager.getInstance(context).flushQueue()
                                repository.flushPendingQueue()
                                Toast.makeText(context, "Flushed offline queue", Toast.LENGTH_SHORT).show()
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Flush Offline Messages Now", fontSize = 12.sp)
                    }
                }
            }
        }

        if (pendingStoryCleanups > 0) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Expired Stories Cleanup", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text(
                                text = "$pendingStoryCleanups pending",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = semanticTokens.warning
                            )
                        }
                        Text(
                            text = "Some expired stories are waiting for Google Drive or network availability to complete 3-step cleanup.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = {
                                coroutineScope.launch {
                                    storiesRepository.sweepExpiredStories()
                                    Toast.makeText(context, "Retried expired stories cleanup", Toast.LENGTH_SHORT).show()
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Retry Story Cleanup", fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

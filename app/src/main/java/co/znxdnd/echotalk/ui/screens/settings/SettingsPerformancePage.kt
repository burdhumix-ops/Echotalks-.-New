package co.znxdnd.echotalk.ui.screens.settings

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.audio.UiSoundManager
import co.znxdnd.echotalk.companion.controller.LivingCompanionController
import co.znxdnd.echotalk.companion.model.CharacterDisplayMode
import co.znxdnd.echotalk.data.local.SyncManager
import co.znxdnd.echotalk.data.personalization.AnimationLevel
import co.znxdnd.echotalk.ui.components.LocalFloatingBottomBarClearance
import co.znxdnd.echotalk.ui.theme.SemanticInteractionColors
import co.znxdnd.echotalk.utils.EchoHapticManager
import co.znxdnd.echotalk.utils.EchoHaptics
import co.znxdnd.echotalk.utils.PerformanceManager
import co.znxdnd.echotalk.utils.PerformanceMetrics
import co.znxdnd.echotalk.utils.PerformanceProfile
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun SettingsPerformancePage(
    perfManager: PerformanceManager,
    activePerfProfile: PerformanceProfile,
    perfMetrics: PerformanceMetrics,
    soundManager: UiSoundManager,
    isUiSoundMuted: Boolean,
    uiSoundVolume: Float,
    reduceMotion: Boolean,
    animationLevel: AnimationLevel,
    syncManager: SyncManager,
    syncState: String,
    lastSyncTimestamp: Long,
    pendingSyncCount: Int,
    semanticColors: SemanticInteractionColors,
    onToggleSoundEffects: (Boolean) -> Unit,
    onSelectAnimationLevel: (AnimationLevel) -> Unit,
    onToggleReduceMotion: (Boolean) -> Unit
) {
    val view = LocalView.current
    val companionCtrl = remember { LivingCompanionController.getInstance() }
    val companionState by companionCtrl.uiState.collectAsState()
    val floatingBottomClearance = LocalFloatingBottomBarClearance.current
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = floatingBottomClearance + 16.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Rendering Profile", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(activePerfProfile.description, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PerformanceProfile.entries.forEach { p ->
                            val isSelected = activePerfProfile == p
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    EchoHaptics.tick(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                                    perfManager.setProfile(p)
                                },
                                label = { Text(p.name, fontSize = 11.sp) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            )
                        }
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
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Heap Memory Telemetry", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "Used: ${perfMetrics.memoryUsageMb} MB / Max: ${perfMetrics.maxHeapMb} MB",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        color = if (perfMetrics.isLowMemory) semanticColors.redDestructive.copy(alpha = 0.2f)
                        else semanticColors.greenSuccess.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = if (perfMetrics.isLowMemory) "Low RAM" else "Optimal",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (perfMetrics.isLowMemory) semanticColors.redDestructive else semanticColors.greenSuccess,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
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
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("UI Sound Effects", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text(
                                "Chimes on message send, receive, and arcade taps",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = !isUiSoundMuted,
                            onCheckedChange = onToggleSoundEffects
                        )
                    }
                    if (!isUiSoundMuted) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            "Audio Volume: ${(uiSoundVolume * 100).toInt()}%",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = uiSoundVolume,
                            onValueChange = { soundManager.setVolume(it) },
                            valueRange = 0f..1f,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { soundManager.playMessageSent() },
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text("Test Send", fontSize = 11.sp)
                            }
                            OutlinedButton(
                                onClick = { soundManager.playMessageReceived() },
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text("Test Receive", fontSize = 11.sp)
                            }
                        }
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
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("UI Animations", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(animationLevel.displayName, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AnimationLevel.entries.forEach { level ->
                            val isSelected = animationLevel == level
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    EchoHaptics.tick(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                                    onSelectAnimationLevel(level)
                                },
                                label = { Text(level.displayName.substringBefore(" "), fontSize = 11.sp) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            )
                        }
                    }
                }
            }
        }
        item {
            SettingsFullPageSwitchCard(
                title = "Reduce Motion",
                subtitle = "Disable spring physics bouncing and scale transitions",
                checked = reduceMotion,
                onCheckedChange = onToggleReduceMotion
            )
        }
        item(key = "settings_companion_power_card", contentType = "switch_card") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("Echo Living Companion", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(
                                text = if (companionState.isCompanionEnabled) {
                                    "Active in 3D (${companionState.displayMode.label}) • Hair & cloth physics on"
                                } else {
                                    "Turned off • Hidden & stopped in background"
                                },
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = companionState.isCompanionEnabled,
                            onCheckedChange = { enabled ->
                                EchoHaptics.tick(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                                companionCtrl.setCompanionEnabled(enabled)
                            },
                            modifier = Modifier.testTag("settings_companion_power_switch")
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CharacterDisplayMode.entries.forEach { mode ->
                            FilterChip(
                                selected = companionState.displayMode == mode,
                                onClick = {
                                    EchoHaptics.tick(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                                    companionCtrl.setDisplayMode(mode)
                                },
                                label = { Text(mode.label, fontSize = 11.sp) },
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("settings_companion_mode_${mode.name.lowercase()}")
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Companion Sound Effects", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                        Switch(
                            checked = companionState.soundEnabled,
                            onCheckedChange = { companionCtrl.setSoundEnabled(it) }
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
                    Text("Offline Queue & Sync Engine", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Status: $syncState • Pending Queue: $pendingSyncCount items",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (lastSyncTimestamp > 0) {
                        val formattedTime = remember(lastSyncTimestamp) {
                            SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(lastSyncTimestamp))
                        }
                        Text(
                            "Last Sync: $formattedTime",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Button(
                        onClick = {
                            EchoHaptics.confirm(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                            syncManager.triggerSyncNow()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sync With Cloud Now", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

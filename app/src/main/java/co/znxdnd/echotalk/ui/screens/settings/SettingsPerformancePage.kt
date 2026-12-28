package co.znxdnd.echotalk.ui.screens.settings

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
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.SemanticInteractionColors
import co.znxdnd.echotalk.ui.theme.activeSpecialTextPrimary
import co.znxdnd.echotalk.ui.theme.activeSpecialTextSecondary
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
                SettingsSectionTitle(title = "Rendering & Memory")
                SettingsGroupCard(tint = AuroraGlassTint.CYAN) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        Text("Rendering Profile", fontWeight = FontWeight.Medium, fontSize = 15.sp, color = primaryInk)
                        Text(activePerfProfile.description, fontSize = 12.sp, color = secondaryInk)
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PerformanceProfile.entries.forEach { p ->
                                val isSelected = activePerfProfile == p
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        EchoHaptics.tick(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                                        perfManager.setProfile(p)
                                    },
                                    label = { Text(p.name, fontSize = 11.5.sp) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                            }
                        }
                    }

                    SettingsRowDivider(hasLeadingIcon = false)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Heap Memory Telemetry", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = primaryInk)
                            Text(
                                text = "Used: ${perfMetrics.memoryUsageMb} MB / Max: ${perfMetrics.maxHeapMb} MB",
                                fontSize = 12.sp,
                                color = secondaryInk
                            )
                        }
                        Surface(
                            color = if (perfMetrics.isLowMemory) semanticColors.redDestructive.copy(alpha = 0.16f)
                            else semanticColors.greenSuccess.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (perfMetrics.isLowMemory) "Low RAM" else "Optimal",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (perfMetrics.isLowMemory) semanticColors.redDestructive else semanticColors.greenSuccess,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SettingsSectionTitle(title = "Audio & Motion")
                SettingsGroupCard(tint = AuroraGlassTint.VIOLET) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text("UI Sound Effects", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = primaryInk)
                                Text(
                                    text = "Chimes on message send, receive, and arcade taps",
                                    fontSize = 12.sp,
                                    color = secondaryInk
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
                                text = "Audio Volume: ${(uiSoundVolume * 100).toInt()}%",
                                fontSize = 12.sp,
                                color = secondaryInk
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
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Text("Test Send", fontSize = 12.sp)
                                }
                                OutlinedButton(
                                    onClick = { soundManager.playMessageReceived() },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Text("Test Receive", fontSize = 12.sp)
                                }
                            }
                        }
                    }

                    SettingsRowDivider(hasLeadingIcon = false)

                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        Text("UI Animations", fontWeight = FontWeight.Medium, fontSize = 15.sp, color = primaryInk)
                        Text(animationLevel.displayName, fontSize = 12.sp, color = secondaryInk)
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AnimationLevel.entries.forEach { level ->
                                val isSelected = animationLevel == level
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        EchoHaptics.tick(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                                        onSelectAnimationLevel(level)
                                    },
                                    label = { Text(level.displayName.substringBefore(" "), fontSize = 11.5.sp) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                            }
                        }
                    }

                    SettingsRowDivider(hasLeadingIcon = false)

                    SettingsGroupedSwitchRow(
                        title = "Reduce Motion",
                        subtitle = "Disable spring physics bouncing and scale transitions",
                        checked = reduceMotion,
                        onCheckedChange = onToggleReduceMotion
                    )
                }
            }
        }

        item(key = "settings_companion_power_card", contentType = "switch_card") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SettingsSectionTitle(title = "Companion")
                SettingsGroupCard(tint = AuroraGlassTint.PINK) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text("Echo Living Companion", fontWeight = FontWeight.Medium, fontSize = 15.sp, color = primaryInk)
                                Text(
                                    text = if (companionState.isCompanionEnabled) {
                                        "Active in 3D (${companionState.displayMode.label}) • Hair & cloth physics on"
                                    } else {
                                        "Turned off • Hidden & stopped in background"
                                    },
                                    fontSize = 12.sp,
                                    color = secondaryInk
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
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CharacterDisplayMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = companionState.displayMode == mode,
                                    onClick = {
                                        EchoHaptics.tick(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                                        companionCtrl.setDisplayMode(mode)
                                    },
                                    label = { Text(mode.label, fontSize = 11.5.sp) },
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("settings_companion_mode_${mode.name.lowercase()}")
                                )
                            }
                        }
                    }

                    SettingsRowDivider(hasLeadingIcon = false)

                    SettingsGroupedSwitchRow(
                        title = "Companion Sound Effects",
                        checked = companionState.soundEnabled,
                        onCheckedChange = { companionCtrl.setSoundEnabled(it) }
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SettingsSectionTitle(title = "Sync")
                SettingsGroupCard(tint = AuroraGlassTint.BLUE) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Offline Queue & Sync Engine", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = primaryInk)
                        Text(
                            text = "Status: $syncState • Pending Queue: $pendingSyncCount items",
                            fontSize = 12.sp,
                            color = secondaryInk
                        )
                        if (lastSyncTimestamp > 0) {
                            val formattedTime = remember(lastSyncTimestamp) {
                                SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(lastSyncTimestamp))
                            }
                            Text(
                                text = "Last Sync: $formattedTime",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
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
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sync With Cloud Now", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

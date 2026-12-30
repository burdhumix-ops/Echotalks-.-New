package co.znxdnd.echotalk.companion.ruby

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.collectAsState
import co.znxdnd.echotalk.media.MusicPlaybackManager
import co.znxdnd.echotalk.ui.motion.isBatterySaverOn
import co.znxdnd.echotalk.ui.motion.rememberReduceMotion

/**
 * Rule 13.4: Ruby and Aiden never appear together on screen.
 * Visit widget shows only when the user enables "Ruby visits chats" AND Aiden is hidden.
 */
fun shouldShowRubyVisitWidget(rubyVisitsEnabled: Boolean, aidenOverlayVisible: Boolean): Boolean =
    rubyVisitsEnabled && !aidenOverlayVisible

/**
 * Dedicated 48dp Companion row placed beside Letters inside the inbox list.
 * Never added to users, acceptedPartners, people search, mutual friends, or friend counts.
 */
@Composable
fun RubyFriendsListRow(
    onOpenRubyChat: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val batterySaver = isBatterySaverOn(context)
    val systemReduceMotion = rememberReduceMotion()
    val state = remember { RubyPrefsStore.load(context) }

    Surface(
        onClick = onOpenRubyChat,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.48f),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = RubySpec.FRIENDS_ROW_MIN_DP.dp)
            .testTag("dms_ruby_companion_row")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val musicState by MusicPlaybackManager.getInstance().playbackState.collectAsState()
            Box(
                modifier = Modifier
                    .size(width = 44.dp, height = 40.dp)
            ) {
                Ruby3DView(
                    surface = RubyRenderSurface.FRIENDS_LIST,
                    batterySaver = batterySaver,
                    reducedMotion = state.settings.reduceMotionFollowsSystem && systemReduceMotion,
                    isMusicPlaying = musicState.isPlaying,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = RubySpec.NAME,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = RubySpec.LABEL,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                }
                Text(
                    text = "Echo Hill · local only",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** Safe-area 72dp bottom-right Ruby visit widget when enabled and Aiden is hidden. */
@Composable
fun RubyVisitSafeAreaWidget(
    rubyVisitsEnabled: Boolean,
    aidenOverlayVisible: Boolean,
    onOpenRubyChat: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!shouldShowRubyVisitWidget(rubyVisitsEnabled, aidenOverlayVisible)) return
    val context = LocalContext.current
    val batterySaver = isBatterySaverOn(context)
    val systemReduceMotion = rememberReduceMotion()
    val state = remember { RubyPrefsStore.load(context) }

    val musicState by MusicPlaybackManager.getInstance().playbackState.collectAsState()
    Surface(
        onClick = onOpenRubyChat,
        shape = CircleShape,
        tonalElevation = 4.dp,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        modifier = modifier
            .navigationBarsPadding()
            .padding(end = 16.dp, bottom = 84.dp)
            .size(RubySpec.VISIT_WIDGET_DP.dp)
            .testTag("ruby_visit_widget")
    ) {
        Ruby3DView(
            surface = RubyRenderSurface.FRIENDS_LIST,
            batterySaver = batterySaver,
            reducedMotion = state.settings.reduceMotionFollowsSystem && systemReduceMotion,
            isMusicPlaying = musicState.isPlaying,
            modifier = Modifier.fillMaxSize().padding(6.dp)
        )
    }
}

/** Section 14 settings screen for Ruby Companion with confirmed local-only reset. */
@Composable
fun RubyCompanionSettingsPage(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var state by remember { mutableStateOf(RubyPrefsStore.load(context)) }
    var showResetDialog by remember { mutableStateOf(false) }

    fun updateSettings(transform: (RubySettings) -> RubySettings) {
        val next = state.copy(settings = transform(state.settings))
        state = next
        RubyPrefsStore.save(context, next)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("ruby_settings_page"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "ruby_header") {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(modifier = Modifier.size(64.dp)) {
                        Ruby3DView(
                            surface = RubyRenderSurface.FRIENDS_LIST,
                            reducedMotion = state.settings.reduceMotionFollowsSystem && rememberReduceMotion(),
                            batterySaver = isBatterySaverOn(context),
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Column {
                        Text("${RubySpec.NAME} · ${RubySpec.LABEL}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Age ${RubySpec.AGE_YEARS} story character · ${state.points}/${RubyPointsEngine.MAX_POINTS} pts saved locally.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        item(key = "ruby_switches") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                RubySettingSwitch(
                    title = "Ruby visits chats",
                    description = "Show a small 72dp Ruby button in DMs when Aiden is hidden.",
                    checked = state.settings.rubyVisitsChats,
                    testTag = "ruby_toggle_visits",
                    onCheckedChange = { v -> updateSettings { it.copy(rubyVisitsChats = v) } }
                )
                RubySettingSwitch(
                    title = "Daily hello notification",
                    description = "At most one morning hello per day with no chat text.",
                    checked = state.settings.dailyHelloNotification,
                    testTag = "ruby_toggle_hello",
                    onCheckedChange = { v -> updateSettings { it.copy(dailyHelloNotification = v) } }
                )
                RubySettingSwitch(
                    title = "Weather notes",
                    description = "React softly when you share weather emojis.",
                    checked = state.settings.weatherNotes,
                    testTag = "ruby_toggle_weather",
                    onCheckedChange = { v -> updateSettings { it.copy(weatherNotes = v) } }
                )
                RubySettingSwitch(
                    title = "Music dances",
                    description = "Play Ruby's porch dance step for song reactions.",
                    checked = state.settings.musicDances,
                    testTag = "ruby_toggle_music",
                    onCheckedChange = { v -> updateSettings { it.copy(musicDances = v) } }
                )
                RubySettingSwitch(
                    title = "Reduce motion follows system",
                    description = "Keep calm still poses when device reduce motion is on.",
                    checked = state.settings.reduceMotionFollowsSystem,
                    testTag = "ruby_toggle_reduce_motion",
                    onCheckedChange = { v -> updateSettings { it.copy(reduceMotionFollowsSystem = v) } }
                )
                RubySettingSwitch(
                    title = "Quiet hours (23:00–07:00)",
                    description = "Block daily hello notifications overnight.",
                    checked = state.settings.quietHoursEnabled,
                    testTag = "ruby_toggle_quiet_hours",
                    onCheckedChange = { v -> updateSettings { it.copy(quietHoursEnabled = v) } }
                )
            }
        }
        item(key = "ruby_reset") {
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedButton(
                onClick = { showResetDialog = true },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ruby_reset_button")
            ) { Text("Reset Ruby") }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Reset Ruby progress?") },
            text = { Text("Clears only Ruby's local points, notebook scenes, and chat history on this device. Aiden and your EchoTalk account stay untouched.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        state = RubyPrefsStore.resetRubyOnly(context)
                        showResetDialog = false
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("ruby_reset_confirm")
                ) { Text("Reset Ruby") }
            },
            dismissButton = {
                TextButton(
                    onClick = { showResetDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun RubySettingSwitch(
    title: String,
    description: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.testTag(testTag)
            )
        }
    }
}

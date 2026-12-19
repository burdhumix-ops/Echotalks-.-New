package co.znxdnd.echotalk.ui.screens.experience

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.data.experience.ExperienceFeatureRules
import co.znxdnd.echotalk.data.experience.ExperienceFeaturesRepository
import co.znxdnd.echotalk.data.experience.ExperienceSettingsRepository
import co.znxdnd.echotalk.data.experience.ExperienceToggleKeys
import co.znxdnd.echotalk.data.experience.QuietRoomSession
import co.znxdnd.echotalk.data.remote.SupabaseMappers
import co.znxdnd.echotalk.ui.theme.activeSpecialPalette
import co.znxdnd.echotalk.ui.theme.activeSpecialTextPrimary
import co.znxdnd.echotalk.ui.theme.activeSpecialTextSecondary
import co.znxdnd.echotalk.ui.theme.specialCardTint
import co.znxdnd.echotalk.ui.theme.specialScreenBackground
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Calm Quiet Room screen with no message box, no streak, and no counts.
 * Shows countdown from ends_at, optional "Play our playlist" button, and "End early".
 */
@Composable
fun QuietRoomScreen(
    session: QuietRoomSession,
    onClose: () -> Unit,
    onPlayPlaylist: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val repo = remember { ExperienceFeaturesRepository.getInstance() }
    val settingsRepo = remember(context) { ExperienceSettingsRepository.getInstance(context) }
    val toggles by settingsRepo.toggles.collectAsState()
    val playlistOn = ExperienceFeatureRules.isEnabled(toggles, ExperienceToggleKeys.ROOM_PLAYLISTS)

    val scope = rememberCoroutineScope()
    val endsAtMs = remember(session.endsAt, session.minutes) {
        SupabaseMappers.parseIsoMillis(session.endsAt)
            ?: (System.currentTimeMillis() + session.minutes * 60_000L)
    }
    var remainingMs by remember(endsAtMs) {
        mutableLongStateOf((endsAtMs - System.currentTimeMillis()).coerceAtLeast(0L))
    }
    var finished by remember { mutableStateOf(remainingMs <= 0L) }
    var visible by remember { mutableStateOf(false) }

    LaunchedEffect(endsAtMs) {
        visible = true
        while (remainingMs > 0L && !finished) {
            delay(1000L)
            remainingMs = (endsAtMs - System.currentTimeMillis()).coerceAtLeast(0L)
            if (remainingMs <= 0L) {
                finished = true
            }
        }
    }

    val totalSeconds = (remainingMs / 1000L).toInt().coerceAtLeast(0)
    val mins = totalSeconds / 60
    val secs = totalSeconds % 60
    val timerText = "%02d:%02d".format(mins, secs)

    val screenBg = specialScreenBackground(MaterialTheme.colorScheme.background)
    val isSpecial = activeSpecialPalette() != null
    val cardColor = if (isSpecial) specialCardTint() else MaterialTheme.colorScheme.surfaceVariant
    val primaryText = activeSpecialTextPrimary()
    val secondaryText = activeSpecialTextSecondary()

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("quiet_room_screen"),
        containerColor = screenBg
    ) { padding ->
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(180)) + slideInVertically(tween(180)) { it / 10 }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = cardColor,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.SelfImprovement,
                            contentDescription = "Quiet room",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp)
                        )

                        if (finished) {
                            Text(
                                text = "Thanks for sitting together.",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = primaryText,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.testTag("quiet_room_finished_text")
                            )
                            Button(
                                onClick = onClose,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("quiet_room_close_btn")
                            ) {
                                Text("Close")
                            }
                        } else {
                            Text(
                                text = session.otherName.ifBlank { "Together" },
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = primaryText
                            )
                            Text(
                                text = timerText,
                                style = MaterialTheme.typography.displayLarge,
                                fontWeight = FontWeight.Bold,
                                color = primaryText,
                                modifier = Modifier.testTag("quiet_room_timer")
                            )
                            Text(
                                text = "You're sitting together. No messages needed.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = secondaryText,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            if (playlistOn && onPlayPlaylist != null) {
                                OutlinedButton(
                                    onClick = onPlayPlaylist,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("quiet_room_play_playlist_btn")
                                ) {
                                    Icon(Icons.Default.MusicNote, contentDescription = null)
                                    Spacer(Modifier.size(8.dp))
                                    Text("Play our playlist")
                                }
                            }
                            Button(
                                onClick = {
                                    scope.launch {
                                        repo.endQuietRoom(session.id)
                                        finished = true
                                    }
                                },
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("quiet_room_end_btn")
                            ) {
                                Text("End early")
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuietRoomInviteSheet(
    friendName: String,
    onSelectMinutes: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Sit together with ${friendName.ifBlank { "a friend" }}",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Choose how long to sit quietly together.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            ExperienceFeatureRules.QUIET_ROOM_PRESET_MINUTES.forEach { minutes ->
                OutlinedButton(
                    onClick = { onSelectMinutes(minutes) },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("quiet_invite_minutes_$minutes")
                ) {
                    Text("$minutes minutes")
                }
            }
        }
    }
}

/**
 * Calm card shown for an incoming quiet room invitation with Accept and Not now.
 */
@Composable
fun QuietRoomInvitationCard(
    session: QuietRoomSession,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isSpecial = activeSpecialPalette() != null
    val cardColor = if (isSpecial) specialCardTint() else MaterialTheme.colorScheme.surfaceVariant
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cardColor,
        tonalElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("quiet_room_invite_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "${session.otherName.ifBlank { "A friend" }} invited you to sit together (${session.minutes} min)",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = activeSpecialTextPrimary()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDecline,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("quiet_invite_decline_btn")
                ) {
                    Text("Not now")
                }
                Button(
                    onClick = onAccept,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("quiet_invite_accept_btn")
                ) {
                    Text("Accept")
                }
            }
        }
    }
}

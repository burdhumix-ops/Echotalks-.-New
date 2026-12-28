package co.znxdnd.echotalk.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import co.znxdnd.echotalk.data.model.MusicTrackCodec
import co.znxdnd.echotalk.data.model.sourcePillLabel
import co.znxdnd.echotalk.media.MusicPlaybackManager

/**
 * Full-screen music player page with 280dp artwork, tabular timecodes,
 * 72dp Play/Pause, Previous/Next, optional Shuffle/Repeat when queued,
 * and Listen Together controls.
 */
@Composable
fun FullMusicPlayerPage(
    onDismiss: () -> Unit,
    onOpenConversation: (String?) -> Unit,
    playbackManager: MusicPlaybackManager = remember { MusicPlaybackManager.getInstance() }
) {
    val playbackState by playbackManager.playbackState.collectAsState()
    val listenTogetherState by playbackManager.listenTogetherState.collectAsState()
    val track = playbackState.activeTrack ?: run {
        onDismiss()
        return
    }

    val totalSec = playbackState.durationSeconds.takeIf { it > 0 } ?: track.durationSeconds.coerceAtLeast(1)
    val posSec = playbackState.currentPositionSeconds.toInt().coerceIn(0, totalSec)
    val actualFraction = (posSec.toFloat() / totalSec.toFloat()).coerceIn(0f, 1f)

    var isScrubbing by remember(track.videoId) { mutableStateOf(false) }
    var scrubFraction by remember(track.videoId) { mutableFloatStateOf(0f) }
    var barWidthPx by remember { mutableFloatStateOf(1f) }
    var shuffleEnabled by remember { mutableStateOf(false) }
    var repeatEnabled by remember { mutableStateOf(false) }

    val displayFraction = if (isScrubbing) scrubFraction else actualFraction
    val displayPosSec = if (isScrubbing) (scrubFraction * totalSec).toInt().coerceIn(0, totalSec) else posSec
    val hasQueue = listenTogetherState.sharedQueue.isNotEmpty()
    val canListenTogether = !playbackState.conversationId.isNullOrBlank()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("full_music_player_page"),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("full_player_dismiss_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Close player",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    SourcePill(label = track.sourcePillLabel(), isOnlineOnly = track.isOnlineOnly)
                    Spacer(modifier = Modifier.size(48.dp))
                }

                // 280dp Artwork
                Surface(
                    modifier = Modifier.size(280.dp),
                    shape = RoundedCornerShape(20.dp),
                    shadowElevation = 8.dp,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest
                ) {
                    if (track.thumbnailUrl.isNotBlank()) {
                        AsyncImage(
                            model = track.thumbnailUrl,
                            contentDescription = "Artwork for ${track.title}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.primaryContainer,
                                            MaterialTheme.colorScheme.secondaryContainer
                                        )
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(72.dp)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    EchoSingleLineTitle(
                        text = track.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        dialogTitle = "Song title"
                    )
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }

                // Scrub track with touch-only thumb + tabular timecodes
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 28.dp)
                            .onSizeChanged { barWidthPx = it.width.coerceAtLeast(1).toFloat() }
                            .pointerInput(totalSec) {
                                detectTapGestures { offset ->
                                    val frac = (offset.x / barWidthPx).coerceIn(0f, 1f)
                                    playbackManager.seekTo(frac * totalSec)
                                }
                            }
                            .pointerInput(totalSec) {
                                detectHorizontalDragGestures(
                                    onDragStart = { offset ->
                                        isScrubbing = true
                                        scrubFraction = (offset.x / barWidthPx).coerceIn(0f, 1f)
                                    },
                                    onHorizontalDrag = { change, _ ->
                                        change.consume()
                                        scrubFraction = (change.position.x / barWidthPx).coerceIn(0f, 1f)
                                    },
                                    onDragEnd = {
                                        isScrubbing = false
                                        playbackManager.seekTo(scrubFraction * totalSec)
                                    },
                                    onDragCancel = { isScrubbing = false }
                                )
                            },
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(displayFraction)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }
                        if (isScrubbing) {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                if (displayFraction > 0f) {
                                    Spacer(modifier = Modifier.weight(displayFraction.coerceAtLeast(0.001f)))
                                }
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                                if (displayFraction < 1f) {
                                    Spacer(modifier = Modifier.weight((1f - displayFraction).coerceAtLeast(0.001f)))
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = MusicTrackCodec.formatSeconds(displayPosSec),
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = MusicTrackCodec.formatSeconds(totalSec),
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Primary transport row: optional Shuffle, Previous, 72dp Play/Pause, Next, optional Repeat
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (hasQueue) {
                        IconButton(
                            onClick = { shuffleEnabled = !shuffleEnabled },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = "Shuffle",
                                tint = if (shuffleEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = { playbackManager.seekTo(0f) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = "Restart song",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    FilledIconButton(
                        onClick = {
                            playbackManager.toggleTrackPlayback(
                                track = track,
                                messageId = playbackState.activeMessageId,
                                conversationId = playbackState.conversationId,
                                isPreviewMode = false
                            )
                        },
                        shape = CircleShape,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .size(72.dp)
                            .testTag("full_player_play_pause")
                    ) {
                        when {
                            playbackState.isBuffering -> CircularProgressIndicator(
                                modifier = Modifier.size(28.dp),
                                strokeWidth = 3.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            playbackState.isPlaying -> Icon(
                                imageVector = Icons.Rounded.Pause,
                                contentDescription = "Pause",
                                modifier = Modifier.size(36.dp)
                            )
                            else -> Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Play",
                                modifier = Modifier.size(38.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = { playbackManager.advanceSharedQueue() },
                        enabled = hasQueue,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Next song",
                            tint = if (hasQueue) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    if (hasQueue) {
                        IconButton(
                            onClick = { repeatEnabled = !repeatEnabled },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Repeat,
                                contentDescription = "Repeat",
                                tint = if (repeatEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (canListenTogether) {
                    val synced = listenTogetherState.isActive && listenTogetherState.conversationId == playbackState.conversationId
                    OutlinedButton(
                        onClick = {
                            if (synced) {
                                playbackManager.leaveListenTogether()
                            } else {
                                playbackManager.startOrJoinListenTogether(
                                    conversationId = playbackState.conversationId.orEmpty(),
                                    partnerId = listenTogetherState.partnerId.orEmpty(),
                                    partnerName = listenTogetherState.partnerName ?: "Partner",
                                    track = track,
                                    messageId = playbackState.activeMessageId
                                )
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(imageVector = Icons.Rounded.Group, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(if (synced) "Leave Listen together" else "Listen together")
                    }
                }

                if (track.isOnlineOnly) {
                    Text(
                        text = "Plays while EchoTalk is open.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                TextButton(
                    onClick = {
                        onDismiss()
                        onOpenConversation(playbackState.conversationId)
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Open conversation")
                }
            }
        }
    }
}

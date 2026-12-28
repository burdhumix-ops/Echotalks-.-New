package co.znxdnd.echotalk.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.HeadsetOff
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import co.znxdnd.echotalk.data.model.MusicTrackCodec

data class MusicMessageUi(
    val trackRef: String,
    val title: String,
    val artist: String,
    val artworkUrl: String,
    val sourceLabel: String,
    val durationSeconds: Int,
    val isOnlineOnly: Boolean,
    val isOfflineAvailable: Boolean
)

data class PlaybackUi(
    val isActive: Boolean,
    val isPlaying: Boolean,
    val isBuffering: Boolean,
    val positionSeconds: Int,
    val durationSeconds: Int,
    val hasQueue: Boolean = false,
    val canListenTogether: Boolean = false,
    val isSyncedHere: Boolean = false,
    val errorMessage: String? = null,
    val canOpenExternalLink: Boolean = false,
    val keepPlayingInBackground: Boolean = true
)

sealed interface MusicAction {
    data object TogglePlay : MusicAction
    data class SeekTo(val seconds: Int) : MusicAction
    data object Next : MusicAction
    data object ToggleListenTogether : MusicAction
    data object ToggleBackgroundPlayback : MusicAction
    data object More : MusicAction
    data object Retry : MusicAction
    data object OpenExternalLink : MusicAction
}

@Composable
fun SourcePill(
    label: String,
    isOnlineOnly: Boolean,
    modifier: Modifier = Modifier
) {
    val container = if (isOnlineOnly) {
        MaterialTheme.colorScheme.tertiaryContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }
    val content = if (isOnlineOnly) {
        MaterialTheme.colorScheme.onTertiaryContainer
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }
    EchoPill(
        label = label,
        containerColor = container,
        contentColor = content,
        style = MaterialTheme.typography.labelSmall,
        modifier = modifier.testTag("music_source_pill")
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MusicMessageCard(
    music: MusicMessageUi,
    playback: PlaybackUi,
    onAction: (MusicAction) -> Unit,
    modifier: Modifier = Modifier,
    onLongPress: (() -> Unit)? = null
) {
    val totalSec = if (playback.isActive && playback.durationSeconds > 0) {
        playback.durationSeconds
    } else {
        music.durationSeconds.coerceAtLeast(1)
    }
    val actualPosSec = if (playback.isActive) playback.positionSeconds.coerceIn(0, totalSec) else 0
    val actualFraction = (actualPosSec.toFloat() / totalSec.toFloat()).coerceIn(0f, 1f)

    var isScrubbing by remember(music.trackRef) { mutableStateOf(false) }
    var scrubFraction by remember(music.trackRef) { mutableFloatStateOf(0f) }
    var trackWidthPx by remember { mutableFloatStateOf(1f) }

    val displayFraction = if (isScrubbing) scrubFraction else actualFraction
    val displayPosSec = if (isScrubbing) (scrubFraction * totalSec).toInt().coerceIn(0, totalSec) else actualPosSec

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(min = 220.dp)
            .clip(RoundedCornerShape(20.dp))
            .combinedClickable(
                onClick = { onAction(MusicAction.TogglePlay) },
                onLongClick = { onLongPress?.invoke() }
            )
            .testTag("music_message_card_${music.trackRef}"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = null,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top row: 64dp artwork + title/artist/source + download state icon
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    shadowElevation = 4.dp,
                    tonalElevation = 0.dp,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier.size(64.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        if (music.artworkUrl.isNotBlank()) {
                            AsyncImage(
                                model = music.artworkUrl,
                                contentDescription = "Artwork for ${music.title}",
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
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        EchoSingleLineTitle(
                            text = music.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                            dialogTitle = "Song title",
                            onLongPressOverride = onLongPress,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = if (music.isOfflineAvailable) Icons.Rounded.CloudDone else Icons.Rounded.CloudQueue,
                            contentDescription = if (music.isOfflineAvailable) "Available offline" else "Online stream",
                            tint = if (music.isOfflineAvailable) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Text(
                        text = music.artist,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(1.dp))
                    SourcePill(label = music.sourceLabel, isOnlineOnly = music.isOnlineOnly)
                }
            }

            // 4dp progress track; 12dp thumb appears only while touched
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 24.dp)
                        .onSizeChanged { trackWidthPx = it.width.coerceAtLeast(1).toFloat() }
                        .pointerInput(totalSec) {
                            detectTapGestures { offset ->
                                val target = (offset.x / trackWidthPx).coerceIn(0f, 1f)
                                onAction(MusicAction.SeekTo((target * totalSec).toInt()))
                            }
                        }
                        .pointerInput(totalSec) {
                            detectHorizontalDragGestures(
                                onDragStart = { offset ->
                                    isScrubbing = true
                                    scrubFraction = (offset.x / trackWidthPx).coerceIn(0f, 1f)
                                },
                                onHorizontalDrag = { change, _ ->
                                    change.consume()
                                    scrubFraction = (change.position.x / trackWidthPx).coerceIn(0f, 1f)
                                },
                                onDragEnd = {
                                    isScrubbing = false
                                    onAction(MusicAction.SeekTo((scrubFraction * totalSec).toInt()))
                                },
                                onDragCancel = { isScrubbing = false }
                            )
                        }
                        .testTag("music_progress_track_${music.trackRef}"),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f))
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

            // Controls row: 52dp Play/Pause, 48dp Next (when queue), 48dp Listen Together, 48dp More
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledIconButton(
                        onClick = { onAction(MusicAction.TogglePlay) },
                        shape = CircleShape,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .size(52.dp)
                            .testTag("music_play_button_${music.trackRef}")
                            .semantics {
                                contentDescription = if (playback.isPlaying) "Pause ${music.title}" else "Play ${music.title}"
                            }
                    ) {
                        when {
                            playback.isBuffering -> CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            playback.isPlaying -> Icon(
                                imageVector = Icons.Rounded.Pause,
                                contentDescription = null,
                                modifier = Modifier.size(26.dp)
                            )
                            else -> Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    if (playback.hasQueue) {
                        IconButton(
                            onClick = { onAction(MusicAction.Next) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("music_next_button_${music.trackRef}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = "Next track",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (playback.canListenTogether) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (playback.isSyncedHere) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .combinedClickable(
                                    onClick = { onAction(MusicAction.ToggleListenTogether) }
                                )
                                .testTag("music_listen_together_${music.trackRef}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Group,
                                    contentDescription = null,
                                    tint = if (playback.isSyncedHere) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (playback.isSyncedHere) "Listening together" else "Listen together",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (playback.isSyncedHere) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                    }

                    if (!music.isOnlineOnly) {
                        IconButton(
                            onClick = { onAction(MusicAction.ToggleBackgroundPlayback) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("music_bg_toggle_${music.trackRef}")
                                .semantics {
                                    contentDescription = if (playback.keepPlayingInBackground) {
                                        "Disable background playback"
                                    } else {
                                        "Enable background playback"
                                    }
                                }
                        ) {
                            Icon(
                                imageVector = if (playback.keepPlayingInBackground) {
                                    Icons.Rounded.Headphones
                                } else {
                                    Icons.Rounded.HeadsetOff
                                },
                                contentDescription = null,
                                tint = if (playback.keepPlayingInBackground) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = { onAction(MusicAction.More) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("music_more_button_${music.trackRef}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "More song options",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (music.isOnlineOnly) {
                Text(
                    text = "Plays while EchoTalk is open.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (playback.isActive && !playback.errorMessage.isNullOrBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = playback.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = { onAction(MusicAction.Retry) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Retry")
                    }
                    if (playback.canOpenExternalLink) {
                        TextButton(
                            onClick = { onAction(MusicAction.OpenExternalLink) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Open link")
                        }
                    }
                }
            }
        }
    }
}

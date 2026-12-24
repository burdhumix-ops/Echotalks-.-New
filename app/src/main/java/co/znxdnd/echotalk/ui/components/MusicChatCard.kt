package co.znxdnd.echotalk.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import co.znxdnd.echotalk.data.model.MusicTrack
import co.znxdnd.echotalk.data.model.MusicTrackCodec
import co.znxdnd.echotalk.media.MusicPlaybackManager
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.AuroraPulseInkPrimary
import co.znxdnd.echotalk.ui.theme.AuroraPulseInkSecondary
import co.znxdnd.echotalk.ui.theme.EchoMetrics
import co.znxdnd.echotalk.ui.theme.EchoRadius
import co.znxdnd.echotalk.ui.theme.EchoTypeScale
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.ui.theme.echoAdaptiveSurfaceColor
import co.znxdnd.echotalk.utils.EchoHapticManager

/**
 * Rich in-chat YouTube Music card with an attached compact Floating Audio Bar
 * (48dp Play/Pause, interactive seekbar, numeric progress, and Listen Together sync toggle).
 * Backed by the single global MusicPlaybackManager so audio plays inline without leaving EchoTalk.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun MusicChatCard(
    track: MusicTrack,
    modifier: Modifier = Modifier,
    messageId: String? = null,
    conversationId: String? = null,
    partnerId: String? = null,
    partnerName: String? = null,
    isMe: Boolean = false,
    onListenTogetherToggle: ((MusicTrack) -> Unit)? = null,
    onLongPress: (() -> Unit)? = null,
    playbackManager: MusicPlaybackManager = remember { MusicPlaybackManager.getInstance() }
) {
    val context = LocalContext.current
    val view = LocalView.current
    val hapticManager = remember(context) { EchoHapticManager.getInstance(context) }
    val reduceMotion = EchoAnimations.isMotionReduced()
    val isAuroraPulse = ThemeManager.colors.isAuroraPulse
    val inkPrimary = if (isAuroraPulse) AuroraPulseInkPrimary else MaterialTheme.colorScheme.onSurface
    val inkSecondary = if (isAuroraPulse) AuroraPulseInkSecondary else MaterialTheme.colorScheme.onSurfaceVariant

    val playbackState by playbackManager.playbackState.collectAsState()
    val listenTogetherState by playbackManager.listenTogetherState.collectAsState()

    val isThisCardActive = remember(playbackState.activeTrack?.videoId, playbackState.activeMessageId, playbackState.isPreviewMode, track.videoId, messageId) {
        val active = playbackState.activeTrack ?: return@remember false
        if (playbackState.isPreviewMode) return@remember false
        if (!messageId.isNullOrBlank() && !playbackState.activeMessageId.isNullOrBlank()) {
            playbackState.activeMessageId == messageId && active.videoId == track.videoId
        } else {
            active.videoId == track.videoId
        }
    }

    val isPlaying = isThisCardActive && playbackState.isPlaying
    val isBuffering = isThisCardActive && playbackState.isBuffering
    val totalDurationSec = if (isThisCardActive && playbackState.durationSeconds > 0) {
        playbackState.durationSeconds
    } else {
        track.durationSeconds.coerceAtLeast(1)
    }

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPositionSec by remember { mutableFloatStateOf(0f) }

    val displayedSeconds = when {
        isScrubbing -> scrubPositionSec
        isThisCardActive -> playbackState.currentPositionSeconds
        else -> 0f
    }.coerceIn(0f, totalDurationSec.toFloat())

    val isSyncedHere = listenTogetherState.isActive &&
        !conversationId.isNullOrBlank() &&
        listenTogetherState.conversationId == conversationId
    val partnerHasJoinableSync = !isSyncedHere &&
        !conversationId.isNullOrBlank() &&
        listenTogetherState.conversationId == conversationId &&
        listenTogetherState.partnerTrack != null &&
        listenTogetherState.partnerIsPlaying

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .combinedClickable(
                onClick = {},
                onLongClick = {
                    if (onLongPress != null) {
                        hapticManager.performTelegramDmContextMenu(view)
                        onLongPress()
                    }
                }
            )
            .testTag("music_chat_card_${track.videoId}"),
        shape = RoundedCornerShape(22.dp),
        border = null,
        color = echoAdaptiveSurfaceColor(
            AuroraGlassTint.BLUE,
            if (isMe) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
            else MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Artwork + Metadata Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(EchoMetrics.musicArtworkSize)
                        .clip(RoundedCornerShape(EchoRadius.r12))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                ) {
                    AsyncImage(
                        model = rememberBoundedImageRequest(
                            data = track.thumbnailUrl,
                            width = EchoMetrics.musicArtworkSize
                        ),
                        contentDescription = "${track.title} album art",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (isPlaying) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.42f)),
                            contentAlignment = Alignment.Center
                        ) {
                            AnimatedEqualizerBars(animate = !reduceMotion)
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(3.dp)
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.65f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(11.dp)
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track.artist,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(EchoRadius.r8),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f),
                            border = null
                        ) {
                            Text(
                                text = track.sourceBadgeLabel,
                                fontSize = EchoTypeScale.minFontSize,
                                fontWeight = FontWeight.SemiBold,
                                color = if (track.isOnlineOnly) inkSecondary else MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                    .testTag("music_source_badge_${track.videoId}")
                            )
                        }
                        if (isSyncedHere) {
                            Surface(
                                shape = RoundedCornerShape(EchoRadius.r8),
                                color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f),
                                border = null
                            ) {
                                Text(
                                    text = "LIVE SYNC",
                                    fontSize = EchoTypeScale.minFontSize,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
                Icon(
                    imageVector = if (track.isOnlineOnly) Icons.Rounded.CloudQueue else Icons.Rounded.CloudDone,
                    contentDescription = if (track.isOnlineOnly) "Online only stream" else "Licensed track available",
                    tint = if (track.isOnlineOnly) inkSecondary else MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(20.dp)
                        .testTag("music_download_state_${track.videoId}")
                )
                if (onLongPress != null) {
                    IconButton(
                        onClick = {
                            hapticManager.performTelegramDmContextMenu(view)
                            onLongPress()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("music_card_options_${track.videoId}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Track options",
                            tint = inkSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Seamless Borderless Audio Controls Bar
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("music_floating_audio_bar_${track.videoId}"),
                shape = RoundedCornerShape(16.dp),
                color = Color.Transparent,
                tonalElevation = 0.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilledIconButton(
                            onClick = {
                                hapticManager.performPixelClick(view)
                                playbackManager.toggleTrackPlayback(
                                    track = track,
                                    messageId = messageId,
                                    conversationId = conversationId,
                                    isPreviewMode = false
                                )
                            },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("music_play_pause_button")
                        ) {
                            if (isBuffering) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause ${track.title}" else "Play ${track.title}",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Slider(
                                value = displayedSeconds,
                                onValueChange = { nextSec ->
                                    isScrubbing = true
                                    scrubPositionSec = nextSec
                                },
                                onValueChangeFinished = {
                                    val target = scrubPositionSec
                                    isScrubbing = false
                                    if (isThisCardActive) {
                                        playbackManager.seekTo(target)
                                    } else {
                                        playbackManager.playTrack(
                                            track = track,
                                            messageId = messageId,
                                            conversationId = conversationId,
                                            isPreviewMode = false,
                                            startPositionSeconds = target
                                        )
                                    }
                                },
                                valueRange = 0f..totalDurationSec.toFloat(),
                                colors = SliderDefaults.colors(
                                    thumbColor = MaterialTheme.colorScheme.primary,
                                    activeTrackColor = MaterialTheme.colorScheme.primary,
                                    inactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
                                ),
                                thumb = {
                                    Box(
                                        modifier = Modifier
                                            .size(EchoMetrics.musicSliderThumbSize)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(24.dp)
                                    .testTag("music_seek_slider_${track.videoId}")
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = MusicTrackCodec.formatSeconds(displayedSeconds.toInt()),
                                    fontSize = EchoTypeScale.minFontSize,
                                    color = inkSecondary
                                )
                                Text(
                                    text = MusicTrackCodec.formatSeconds(totalDurationSec),
                                    fontSize = EchoTypeScale.minFontSize,
                                    color = inkSecondary
                                )
                            }
                        }
                    }

                    // Listen Together Sync Action Pill
                    if (onListenTogetherToggle != null || (!conversationId.isNullOrBlank() && !partnerId.isNullOrBlank())) {
                        val syncLabel = when {
                            isSyncedHere -> "Synced with ${partnerName ?: "Partner"} • Tap to leave"
                            partnerHasJoinableSync -> "Join ${partnerName ?: "Partner"} • Listen Together"
                            else -> "Listen Together"
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(start = 6.dp, top = 4.dp, bottom = 4.dp)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .clickable {
                                        hapticManager.performPixelClick(view)
                                        if (onListenTogetherToggle != null) {
                                            onListenTogetherToggle(track)
                                        } else if (!conversationId.isNullOrBlank() && !partnerId.isNullOrBlank()) {
                                            if (isSyncedHere) {
                                                playbackManager.leaveListenTogether()
                                            } else {
                                                playbackManager.startOrJoinListenTogether(
                                                    conversationId = conversationId,
                                                    partnerId = partnerId,
                                                    partnerName = partnerName ?: "Partner",
                                                    track = track,
                                                    messageId = messageId
                                                )
                                            }
                                        }
                                    }
                                    .testTag("music_listen_together_button_${track.videoId}"),
                                shape = RoundedCornerShape(20.dp),
                                border = null,
                                color = when {
                                    isSyncedHere -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                    partnerHasJoinableSync -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.18f)
                                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Group,
                                        contentDescription = syncLabel,
                                        tint = if (isSyncedHere) MaterialTheme.colorScheme.primary else inkSecondary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = syncLabel,
                                        fontSize = EchoTypeScale.minFontSize,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isSyncedHere) MaterialTheme.colorScheme.primary else inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (isSyncedHere || !conversationId.isNullOrBlank()) {
                                IconButton(
                                    onClick = {
                                        hapticManager.performPixelClick(view)
                                        playbackManager.enqueueSharedTrack(
                                            track = track,
                                            messageId = messageId,
                                            conversationId = conversationId
                                        )
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("music_enqueue_shared_${track.videoId}")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                        contentDescription = "Add ${track.title} to shared queue",
                                        tint = inkPrimary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (isThisCardActive && !playbackState.errorMessage.isNullOrBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                                .testTag("music_card_error_row_${track.videoId}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = playbackState.errorMessage!!,
                                fontSize = EchoTypeScale.minFontSize,
                                color = MaterialTheme.colorScheme.error,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    hapticManager.performPixelClick(view)
                                    playbackManager.playTrack(
                                        track = track,
                                        messageId = messageId,
                                        conversationId = conversationId,
                                        isPreviewMode = false
                                    )
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("music_card_retry_${track.videoId}")
                            ) {
                                Text("Retry", fontSize = EchoTypeScale.minFontSize, fontWeight = FontWeight.Bold)
                            }
                            if (playbackState.canOpenExternalFallback) {
                                TextButton(
                                    onClick = {
                                        hapticManager.performPixelClick(view)
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse(track.youtubeWatchUrl()))
                                            )
                                        }
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("music_card_open_youtube_${track.videoId}")
                                ) {
                                    Text("YouTube", fontSize = EchoTypeScale.minFontSize, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnimatedEqualizerBars(animate: Boolean) {
    val heights = if (animate && EchoAnimations.isAmbientAnimationAllowed()) {
        val transition = rememberInfiniteTransition(label = "MusicEq")
        val h1 by transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
            label = "eq1"
        )
        val h2 by transition.animateFloat(
            initialValue = 0.9f,
            targetValue = 0.3f,
            animationSpec = infiniteRepeatable(tween(520, easing = LinearEasing), RepeatMode.Reverse),
            label = "eq2"
        )
        val h3 by transition.animateFloat(
            initialValue = 0.45f,
            targetValue = 0.95f,
            animationSpec = infiniteRepeatable(tween(380, easing = LinearEasing), RepeatMode.Reverse),
            label = "eq3"
        )
        listOf(h1, h2, h3)
    } else {
        listOf(0.55f, 0.95f, 0.65f)
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier.height(16.dp)
    ) {
        heights.forEach { frac ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height((16f * frac).dp)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(Color.White)
            )
        }
    }
}

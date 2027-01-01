package co.znxdnd.echotalk.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import co.znxdnd.echotalk.data.model.MusicTrackCodec
import co.znxdnd.echotalk.media.MusicPlaybackManager
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.AuroraPulseInkPrimary
import co.znxdnd.echotalk.ui.theme.AuroraPulseInkSecondary
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.ui.theme.auroraGlassBorder
import co.znxdnd.echotalk.ui.theme.echoAdaptiveSurfaceColor
import co.znxdnd.echotalk.utils.EchoHapticManager

/**
 * Persistent floating mini-player pill visible while browsing chats/tabs whenever a
 * chat music track is loaded (not in picker preview mode).
 */
@Composable
fun FloatingMusicMiniPlayer(
    visible: Boolean,
    onOpenConversation: (String?) -> Unit,
    modifier: Modifier = Modifier,
    onOpenFullPlayer: (() -> Unit)? = null,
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
    val track = playbackState.activeTrack

    val shouldShow = visible && track != null && !playbackState.isPreviewMode

    AnimatedVisibility(
        visible = shouldShow,
        enter = if (reduceMotion) fadeIn() else fadeIn() + slideInVertically { it / 2 },
        exit = if (reduceMotion) fadeOut() else fadeOut() + slideOutVertically { it / 2 },
        modifier = modifier
    ) {
        if (track != null) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 540.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .clickable {
                        hapticManager.performPixelClick(view)
                        if (onOpenFullPlayer != null) {
                            onOpenFullPlayer()
                        } else {
                            onOpenConversation(playbackState.conversationId)
                        }
                    }
                    .testTag("floating_music_mini_player"),
                shape = RoundedCornerShape(20.dp),
                color = echoAdaptiveSurfaceColor(
                    AuroraGlassTint.DIALOG,
                    MaterialTheme.colorScheme.surfaceContainerHigh
                ),
                tonalElevation = 4.dp,
                shadowElevation = 6.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            AsyncImage(
                                model = rememberBoundedImageRequest(
                                    data = track.thumbnailUrl,
                                    width = 38.dp
                                ),
                                contentDescription = track.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            if (playbackState.isPlaying) {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.55f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MusicNote,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(10.dp)
                                    )
                                }
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                if (listenTogetherState.isActive) {
                                    Icon(
                                        imageVector = Icons.Rounded.Group,
                                        contentDescription = "Synced",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                                val timeText = MusicTrackCodec.formatSeconds(playbackState.currentPositionSeconds.toInt())
                                val errMsg = playbackState.errorMessage
                                val subtitle = when {
                                    !errMsg.isNullOrBlank() -> errMsg
                                    playbackState.isBuffering -> "Loading audio • ${track.artist}"
                                    listenTogetherState.isActive ->
                                        "Synced with ${listenTogetherState.partnerName ?: "Partner"} • $timeText"
                                    else -> "${track.artist} • $timeText"
                                }
                                Text(
                                    text = subtitle,
                                    fontSize = 11.sp,
                                    color = when {
                                        !playbackState.errorMessage.isNullOrBlank() -> MaterialTheme.colorScheme.error
                                        listenTogetherState.isActive -> MaterialTheme.colorScheme.primary
                                        else -> inkSecondary
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                hapticManager.performPixelClick(view)
                                if (playbackState.isPlaying || playbackState.isBuffering) playbackManager.pause()
                                else playbackManager.resume()
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("mini_player_play_pause")
                        ) {
                            if (playbackState.isBuffering) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                Icon(
                                    imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (playbackState.isPlaying) "Pause music" else "Resume music",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                hapticManager.performPixelClick(view)
                                if (listenTogetherState.isActive) {
                                    playbackManager.leaveListenTogether()
                                }
                                playbackManager.stop(clearTrack = true)
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("mini_player_dismiss")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss mini-player",
                                tint = inkSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { playbackState.progressFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                    )
                }
            }
        }
    }
}

/**
 * Compact conversation banner for Real-Time Listen Together sessions in DM & Private Chats.
 */
@Composable
fun ListenTogetherBanner(
    conversationId: String,
    partnerId: String,
    partnerName: String,
    modifier: Modifier = Modifier,
    playbackManager: MusicPlaybackManager = remember { MusicPlaybackManager.getInstance() }
) {
    val context = LocalContext.current
    val view = LocalView.current
    val hapticManager = remember(context) { EchoHapticManager.getInstance(context) }
    val playbackState by playbackManager.playbackState.collectAsState()
    val listenState by playbackManager.listenTogetherState.collectAsState()

    val isSameConversation = listenState.conversationId == conversationId
    val joinablePartnerTrack = if (
        isSameConversation &&
        !listenState.isActive &&
        listenState.partnerTrack != null &&
        listenState.partnerIsPlaying
    ) listenState.partnerTrack else null

    val shouldShow = isSameConversation && (listenState.isActive || joinablePartnerTrack != null)

    val reduceMotion = EchoAnimations.isMotionReduced()
    var showQueueSheet by remember { mutableStateOf(false) }

    AnimatedVisibility(
        visible = shouldShow,
        enter = if (reduceMotion) fadeIn() else fadeIn() + slideInVertically { -it / 2 },
        exit = if (reduceMotion) fadeOut() else fadeOut() + slideOutVertically { -it / 2 },
        modifier = modifier
    ) {
        val activeTrack = if (listenState.isActive) {
            playbackState.activeTrack ?: listenState.partnerTrack
        } else {
            joinablePartnerTrack
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp)
                .testTag("listen_together_banner"),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.56f)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Group,
                    contentDescription = "Listen Together",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (listenState.isActive) {
                            "Listening Together with $partnerName"
                        } else {
                            "$partnerName is listening • Join Sync"
                        },
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (activeTrack != null) {
                        Text(
                            text = "${activeTrack.title} — ${activeTrack.artist}",
                            fontSize = 10.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (listenState.isActive && listenState.sharedQueue.isNotEmpty()) {
                    androidx.compose.material3.TextButton(
                        onClick = {
                            hapticManager.performPixelClick(view)
                            showQueueSheet = true
                        },
                        modifier = Modifier.testTag("listen_together_open_queue_button")
                    ) {
                        Text(
                            text = "Queue (${listenState.sharedQueue.size})",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    androidx.compose.material3.TextButton(
                        onClick = {
                            hapticManager.performPixelClick(view)
                            playbackManager.advanceSharedQueue()
                        },
                        modifier = Modifier.testTag("listen_together_next_queue_button")
                    ) {
                        Text(
                            text = "Next",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                androidx.compose.material3.TextButton(
                    onClick = {
                        hapticManager.performPixelClick(view)
                        if (listenState.isActive) {
                            playbackManager.leaveListenTogether()
                        } else if (activeTrack != null) {
                            playbackManager.startOrJoinListenTogether(
                                conversationId = conversationId,
                                partnerId = partnerId,
                                partnerName = partnerName,
                                track = activeTrack,
                                messageId = listenState.partnerMessageId
                            )
                        }
                    },
                    modifier = Modifier.testTag("listen_together_banner_action")
                ) {
                    Text(
                        text = if (listenState.isActive) "Leave" else "Join",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    if (showQueueSheet && listenState.isActive) {
        SharedMusicQueueSheet(
            queue = listenState.sharedQueue,
            onReorder = { from, to -> playbackManager.reorderSharedQueue(from, to) },
            onRemove = { id -> playbackManager.removeSharedQueueTrack(id) },
            onPlayNext = { playbackManager.advanceSharedQueue() },
            onDismiss = { showQueueSheet = false }
        )
    }
}


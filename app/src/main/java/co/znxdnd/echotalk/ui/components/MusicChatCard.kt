package co.znxdnd.echotalk.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import co.znxdnd.echotalk.data.local.SettingsDataStore
import co.znxdnd.echotalk.data.model.MusicTrack
import co.znxdnd.echotalk.data.model.sourcePillLabel
import co.znxdnd.echotalk.media.MusicCacheManager
import co.znxdnd.echotalk.media.MusicPlaybackManager
import co.znxdnd.echotalk.utils.EchoHapticManager
import kotlinx.coroutines.launch

/**
 * Adapter that connects [MusicPlaybackManager] state and Listen Together controls
 * to the borderless tonal [MusicMessageCard].
 */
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
    val coroutineScope = rememberCoroutineScope()

    val playbackState by playbackManager.playbackState.collectAsState()
    val listenTogetherState by playbackManager.listenTogetherState.collectAsState()
    val keepPlayingInBackground by playbackManager.keepPlayingInBackground.collectAsState()

    val isThisCardActive = remember(
        playbackState.activeTrack?.videoId,
        playbackState.activeMessageId,
        playbackState.isPreviewMode,
        track.videoId,
        messageId
    ) {
        val active = playbackState.activeTrack ?: return@remember false
        if (playbackState.isPreviewMode) return@remember false
        if (!messageId.isNullOrBlank() && !playbackState.activeMessageId.isNullOrBlank()) {
            playbackState.activeMessageId == messageId && active.videoId == track.videoId
        } else {
            active.videoId == track.videoId
        }
    }

    val isOfflineCached = remember(track.videoId, track.sourcePlatform) {
        if (!track.supportsOfflineCache) {
            false
        } else {
            runCatching {
                MusicCacheManager.getInstance(context).getCachedFile(track) != null
            }.getOrDefault(false)
        }
    }

    val isSyncedHere = listenTogetherState.isActive &&
        !conversationId.isNullOrBlank() &&
        listenTogetherState.conversationId == conversationId
    val canListenTogether = onListenTogetherToggle != null ||
        (!conversationId.isNullOrBlank() && !partnerId.isNullOrBlank())
    val totalDurationSec = if (isThisCardActive && playbackState.durationSeconds > 0) {
        playbackState.durationSeconds
    } else {
        track.durationSeconds.coerceAtLeast(1)
    }

    val musicUi = MusicMessageUi(
        trackRef = track.videoId,
        title = track.title,
        artist = track.artist,
        artworkUrl = track.thumbnailUrl,
        sourceLabel = track.sourcePillLabel(),
        durationSeconds = totalDurationSec,
        isOnlineOnly = track.isOnlineOnly,
        isOfflineAvailable = isOfflineCached
    )

    val playbackUi = PlaybackUi(
        isActive = isThisCardActive,
        isPlaying = isThisCardActive && playbackState.isPlaying,
        isBuffering = isThisCardActive && playbackState.isBuffering,
        positionSeconds = if (isThisCardActive) playbackState.currentPositionSeconds.toInt() else 0,
        durationSeconds = totalDurationSec,
        hasQueue = listenTogetherState.sharedQueue.isNotEmpty(),
        canListenTogether = canListenTogether,
        isSyncedHere = isSyncedHere,
        errorMessage = if (isThisCardActive) playbackState.errorMessage else null,
        canOpenExternalLink = isThisCardActive && playbackState.canOpenExternalFallback,
        keepPlayingInBackground = keepPlayingInBackground
    )

    MusicMessageCard(
        music = musicUi,
        playback = playbackUi,
        modifier = modifier,
        onLongPress = onLongPress,
        onAction = { action ->
            hapticManager.performPixelClick(view)
            when (action) {
                MusicAction.TogglePlay -> {
                    playbackManager.toggleTrackPlayback(
                        track = track,
                        messageId = messageId,
                        conversationId = conversationId,
                        isPreviewMode = false
                    )
                }
                is MusicAction.SeekTo -> {
                    if (isThisCardActive) {
                        playbackManager.seekTo(action.seconds.toFloat())
                    } else {
                        playbackManager.playTrack(
                            track = track,
                            messageId = messageId,
                            conversationId = conversationId,
                            isPreviewMode = false,
                            startPositionSeconds = action.seconds.toFloat()
                        )
                    }
                }
                MusicAction.Next -> {
                    playbackManager.advanceSharedQueue()
                }
                MusicAction.ToggleListenTogether -> {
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
                MusicAction.ToggleBackgroundPlayback -> {
                    val next = !keepPlayingInBackground
                    playbackManager.setKeepPlayingInBackground(next)
                    coroutineScope.launch {
                        runCatching {
                            SettingsDataStore.getInstance(context).updateKeepMusicPlayingInBackground(next)
                        }
                    }
                }
                MusicAction.More -> {
                    hapticManager.performTelegramDmContextMenu(view)
                    onLongPress?.invoke()
                }
                MusicAction.Retry -> {
                    playbackManager.playTrack(
                        track = track,
                        messageId = messageId,
                        conversationId = conversationId,
                        isPreviewMode = false
                    )
                }
                MusicAction.OpenExternalLink -> {
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse(track.youtubeWatchUrl()))
                        )
                    }
                }
            }
        }
    )
}

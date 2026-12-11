package co.znxdnd.echotalk.media

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.util.Log
import co.znxdnd.echotalk.data.model.MusicTrack
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

data class MusicPlaybackState(
    val activeTrack: MusicTrack? = null,
    val activeMessageId: String? = null,
    val conversationId: String? = null,
    val isPreviewMode: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isPlayerReady: Boolean = false,
    val currentPositionSeconds: Float = 0f,
    val durationSeconds: Int = 0,
    val errorMessage: String? = null,
    val seekRequestNonce: Long = 0L
) {
    val progressFraction: Float
        get() {
            val total = durationSeconds.coerceAtLeast(activeTrack?.durationSeconds ?: 1).coerceAtLeast(1)
            return (currentPositionSeconds / total.toFloat()).coerceIn(0f, 1f)
        }
}

data class ListenTogetherState(
    val isActive: Boolean = false,
    val conversationId: String? = null,
    val partnerId: String? = null,
    val partnerName: String? = null,
    val isHost: Boolean = false,
    val isFollowingPartner: Boolean = false,
    val partnerTrack: MusicTrack? = null,
    val partnerMessageId: String? = null,
    val partnerIsPlaying: Boolean = false,
    val partnerPositionSeconds: Float = 0f,
    val lastUpdatedMs: Long = 0L
)

@Serializable
data class MusicSyncEvent(
    val senderId: String,
    val senderName: String,
    val conversationId: String,
    val action: String, // "play", "pause", "seek", "switch", "join", "leave"
    val track: MusicTrack? = null,
    val messageId: String? = null,
    val positionSeconds: Float = 0f,
    val timestampMs: Long = System.currentTimeMillis()
)

sealed class PlayerHostCommand {
    data class LoadAndPlay(val videoId: String, val startSeconds: Float = 0f) : PlayerHostCommand()
    data object Play : PlayerHostCommand()
    data object Pause : PlayerHostCommand()
    data class SeekTo(val seconds: Float) : PlayerHostCommand()
    data object Stop : PlayerHostCommand()
}

/**
 * Global singleton orchestrator for inline YouTube Music playback, audio focus,
 * picker previews, persistent mini-player state, and real-time Listen Together sync.
 */
class MusicPlaybackManager private constructor() {

    companion object {
        private const val TAG = "MusicPlaybackManager"
        const val SYNC_DRIFT_TOLERANCE_SECONDS = 1.5f

        @Volatile
        private var instance: MusicPlaybackManager? = null

        fun getInstance(): MusicPlaybackManager {
            return instance ?: synchronized(this) {
                instance ?: MusicPlaybackManager().also { instance = it }
            }
        }

        /**
         * Pure helper for drift-correction math used by Listen Together sync.
         * Returns a target seek position if drift exceeds [toleranceSeconds], or null if within tolerance.
         */
        fun computeTargetSeekOnSync(
            localPositionSeconds: Float,
            remotePositionSeconds: Float,
            elapsedSinceEventMs: Long,
            isRemotePlaying: Boolean,
            toleranceSeconds: Float = SYNC_DRIFT_TOLERANCE_SECONDS
        ): Float? {
            val latencyCompensation = if (isRemotePlaying) {
                (elapsedSinceEventMs.coerceIn(0L, 10_000L) / 1000f)
            } else {
                0f
            }
            val expectedRemotePosition = (remotePositionSeconds + latencyCompensation).coerceAtLeast(0f)
            return if (abs(expectedRemotePosition - localPositionSeconds) > toleranceSeconds) {
                expectedRemotePosition
            } else {
                null
            }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _playbackState = MutableStateFlow(MusicPlaybackState())
    val playbackState: StateFlow<MusicPlaybackState> = _playbackState.asStateFlow()

    private val _listenTogetherState = MutableStateFlow(ListenTogetherState())
    val listenTogetherState: StateFlow<ListenTogetherState> = _listenTogetherState.asStateFlow()

    private val _playerCommands = MutableSharedFlow<PlayerHostCommand>(
        replay = 1,
        extraBufferCapacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val playerCommands: SharedFlow<PlayerHostCommand> = _playerCommands.asSharedFlow()

    private val _outgoingSyncRequests = MutableSharedFlow<MusicSyncEvent>(
        extraBufferCapacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val outgoingSyncRequests: SharedFlow<MusicSyncEvent> = _outgoingSyncRequests.asSharedFlow()

    private var appContext: Context? = null
    private var audioManager: AudioManager? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var tickerJob: Job? = null
    private var pendingCommandAfterReady: PlayerHostCommand? = null
    private var hostRetryCount = 0
    private var hostAliveForCurrentTrack = false
    private var watchdogJob: Job? = null
    private var localUserIdProvider: () -> String = { "" }
    private var localUserNameProvider: () -> String = { "You" }
    private var externalSyncBroadcaster: ((MusicSyncEvent) -> Unit)? = null

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                if (_playbackState.value.isPlaying) {
                    pause(fromSync = false)
                }
            }
        }
    }

    fun attachContext(
        context: Context,
        currentUserIdProvider: () -> String,
        currentUserNameProvider: () -> String,
        syncBroadcaster: ((MusicSyncEvent) -> Unit)? = null
    ) {
        if (appContext == null) {
            appContext = context.applicationContext
            audioManager = appContext?.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        }
        localUserIdProvider = currentUserIdProvider
        localUserNameProvider = currentUserNameProvider
        if (syncBroadcaster != null) {
            externalSyncBroadcaster = syncBroadcaster
        }
    }

    fun isTrackActive(videoId: String, messageId: String? = null, previewOnly: Boolean = false): Boolean {
        val s = _playbackState.value
        val active = s.activeTrack ?: return false
        if (previewOnly != s.isPreviewMode) return false
        return if (!messageId.isNullOrBlank() && !s.activeMessageId.isNullOrBlank()) {
            s.activeMessageId == messageId && active.videoId == videoId
        } else {
            active.videoId == videoId
        }
    }

    fun toggleTrackPlayback(
        track: MusicTrack,
        messageId: String? = null,
        conversationId: String? = null,
        isPreviewMode: Boolean = false
    ) {
        val current = _playbackState.value
        val sameSource = isTrackActive(track.videoId, messageId, previewOnly = isPreviewMode)
        if (sameSource && current.errorMessage == null) {
            if (current.isPlaying) {
                pause()
            } else {
                resume()
            }
        } else {
            playTrack(
                track = track,
                messageId = messageId,
                conversationId = conversationId,
                isPreviewMode = isPreviewMode,
                startPositionSeconds = 0f
            )
        }
    }

    fun playTrack(
        track: MusicTrack,
        messageId: String? = null,
        conversationId: String? = null,
        isPreviewMode: Boolean = false,
        startPositionSeconds: Float = 0f,
        fromSync: Boolean = false
    ) {
        hostRetryCount = 0
        requestAudioFocus()
        val prevState = _playbackState.value
        val sameVideo = prevState.activeTrack?.videoId == track.videoId
        val targetStart = startPositionSeconds.coerceAtLeast(0f)

        _playbackState.update {
            it.copy(
                activeTrack = track,
                activeMessageId = messageId,
                conversationId = conversationId ?: it.conversationId,
                isPreviewMode = isPreviewMode,
                isPlaying = true,
                isBuffering = !it.isPlayerReady || !sameVideo,
                currentPositionSeconds = targetStart,
                durationSeconds = track.durationSeconds.coerceAtLeast(1),
                errorMessage = null
            )
        }

        val cmd = if (sameVideo && prevState.isPlayerReady && targetStart <= 0.1f) {
            PlayerHostCommand.Play
        } else {
            PlayerHostCommand.LoadAndPlay(track.videoId, targetStart)
        }
        dispatchHostCommand(cmd)
        ensureFallbackTickerRunning()

        if (!fromSync && !isPreviewMode) {
            broadcastSyncIfJoined(action = "switch", track = track, messageId = messageId, positionSeconds = targetStart)
        }
    }

    fun pause(fromSync: Boolean = false) {
        val state = _playbackState.value
        if (state.activeTrack == null) return
        _playbackState.update {
            it.copy(isPlaying = false, isBuffering = false)
        }
        dispatchHostCommand(PlayerHostCommand.Pause)
        if (!fromSync && !state.isPreviewMode) {
            broadcastSyncIfJoined(
                action = "pause",
                track = state.activeTrack,
                messageId = state.activeMessageId,
                positionSeconds = state.currentPositionSeconds
            )
        }
    }

    fun resume(fromSync: Boolean = false) {
        val state = _playbackState.value
        val track = state.activeTrack ?: return
        requestAudioFocus()
        _playbackState.update {
            it.copy(isPlaying = true, errorMessage = null)
        }
        dispatchHostCommand(PlayerHostCommand.Play)
        ensureFallbackTickerRunning()
        if (!fromSync && !state.isPreviewMode) {
            broadcastSyncIfJoined(
                action = "play",
                track = track,
                messageId = state.activeMessageId,
                positionSeconds = state.currentPositionSeconds
            )
        }
    }

    fun seekTo(seconds: Float, fromSync: Boolean = false) {
        val state = _playbackState.value
        val track = state.activeTrack ?: return
        val maxDur = state.durationSeconds.coerceAtLeast(track.durationSeconds).coerceAtLeast(1).toFloat()
        val clamped = seconds.coerceIn(0f, maxDur)
        _playbackState.update {
            it.copy(
                currentPositionSeconds = clamped,
                seekRequestNonce = it.seekRequestNonce + 1L
            )
        }
        dispatchHostCommand(PlayerHostCommand.SeekTo(clamped))
        if (!fromSync && !state.isPreviewMode) {
            broadcastSyncIfJoined(
                action = "seek",
                track = track,
                messageId = state.activeMessageId,
                positionSeconds = clamped
            )
        }
    }

    fun stop(clearTrack: Boolean = true) {
        tickerJob?.cancel()
        tickerJob = null
        abandonAudioFocus()
        dispatchHostCommand(PlayerHostCommand.Stop)
        if (clearTrack) {
            _playbackState.value = MusicPlaybackState(isPlayerReady = _playbackState.value.isPlayerReady)
        } else {
            _playbackState.update { it.copy(isPlaying = false, isBuffering = false, currentPositionSeconds = 0f) }
        }
    }

    fun pausePreviewIfActive() {
        if (_playbackState.value.isPreviewMode) {
            stop(clearTrack = true)
        }
    }

    fun onVoiceRecordingOrCallStarted() {
        if (_playbackState.value.isPlaying) {
            pause(fromSync = false)
        }
    }

    // =========================================================================
    // Embedded IFrame Player Host Callbacks
    // =========================================================================

    fun onHostPlayerReady() {
        hostAliveForCurrentTrack = true
        _playbackState.update { it.copy(isPlayerReady = true) }
        val pending = pendingCommandAfterReady
        pendingCommandAfterReady = null
        if (pending != null) {
            _playerCommands.tryEmit(pending)
        }
    }

    fun onHostStateChanged(ytPlayerState: Int) {
        hostAliveForCurrentTrack = true
        // YouTube IFrame Player states: -1 unstarted, 0 ended, 1 playing, 2 paused, 3 buffering, 5 cued
        when (ytPlayerState) {
            1 -> {
                hostRetryCount = 0
                _playbackState.update { it.copy(isPlaying = true, isBuffering = false, errorMessage = null) }
            }
            2 -> _playbackState.update { it.copy(isPlaying = false, isBuffering = false) }
            3 -> _playbackState.update { it.copy(isBuffering = true) }
            0 -> _playbackState.update { it.copy(isPlaying = false, isBuffering = false, currentPositionSeconds = 0f) }
        }
    }

    fun onHostTimeUpdate(currentSeconds: Float, durationSeconds: Float) {
        _playbackState.update { state ->
            if (state.activeTrack == null) state
            else {
                val safeDur = if (durationSeconds > 1f) durationSeconds.toInt() else state.durationSeconds
                state.copy(
                    currentPositionSeconds = currentSeconds.coerceAtLeast(0f),
                    durationSeconds = safeDur.coerceAtLeast(1)
                )
            }
        }
    }

    private fun startPlaybackWatchdog(videoId: String) {
        hostAliveForCurrentTrack = false
        watchdogJob?.cancel()
        watchdogJob = scope.launch {
            delay(10_000L)
            val current = _playbackState.value
            if (!hostAliveForCurrentTrack && current.activeTrack?.videoId == videoId && current.errorMessage == null) {
                onHostError(-1)
            }
        }
    }

    fun onHostError(errorCode: Int) {
        Log.w(TAG, "YouTube host error $errorCode")
        val track = _playbackState.value.activeTrack
        val retryable = errorCode == 5 || errorCode == 152 || errorCode == 153
        if (retryable && track != null && hostRetryCount < 1) {
            hostRetryCount += 1
            _playbackState.update { it.copy(isBuffering = true, errorMessage = null) }
            scope.launch {
                delay(900L)
                val current = _playbackState.value
                if (current.activeTrack?.videoId == track.videoId) {
                    dispatchHostCommand(PlayerHostCommand.LoadAndPlay(track.videoId, current.currentPositionSeconds))
                }
            }
            return
        }
        val msg = when (errorCode) {
            -1 -> "The player didn't start. Check your internet, then tap play."
            2 -> "This song link is invalid"
            5, 152, 153 -> "This device couldn't start the player. Tap play to try again."
            100 -> "This song was removed from YouTube"
            101, 150 -> "This song can't play inside EchoTalk because its owner blocked embedding"
            else -> "Couldn't play this song. Tap play to try again."
        }
        _playbackState.update {
            it.copy(
                isPlaying = false,
                isBuffering = false,
                errorMessage = msg
            )
        }
    }

    // =========================================================================
    // Listen Together Sync Controls
    // =========================================================================

    fun startOrJoinListenTogether(
        conversationId: String,
        partnerId: String,
        partnerName: String,
        track: MusicTrack,
        messageId: String?
    ) {
        val currentSync = _listenTogetherState.value
        val joiningExistingPartner = currentSync.partnerTrack != null &&
            currentSync.conversationId == conversationId &&
            !currentSync.isHost

        _listenTogetherState.value = ListenTogetherState(
            isActive = true,
            conversationId = conversationId,
            partnerId = partnerId,
            partnerName = partnerName,
            isHost = !joiningExistingPartner,
            isFollowingPartner = joiningExistingPartner,
            partnerTrack = currentSync.partnerTrack ?: track,
            partnerMessageId = currentSync.partnerMessageId ?: messageId,
            partnerIsPlaying = true,
            partnerPositionSeconds = currentSync.partnerPositionSeconds,
            lastUpdatedMs = System.currentTimeMillis()
        )

        val targetTrack = if (joiningExistingPartner) (currentSync.partnerTrack ?: track) else track
        val targetMsgId = if (joiningExistingPartner) (currentSync.partnerMessageId ?: messageId) else messageId
        val startPos = if (joiningExistingPartner) {
            val elapsed = (System.currentTimeMillis() - currentSync.lastUpdatedMs).coerceAtLeast(0L) / 1000f
            if (currentSync.partnerIsPlaying) currentSync.partnerPositionSeconds + elapsed else currentSync.partnerPositionSeconds
        } else {
            _playbackState.value.currentPositionSeconds
        }

        if (joiningExistingPartner && !currentSync.partnerIsPlaying) {
            playTrack(
                track = targetTrack,
                messageId = targetMsgId,
                conversationId = conversationId,
                isPreviewMode = false,
                startPositionSeconds = startPos,
                fromSync = true
            )
            pause(fromSync = true)
        } else {
            playTrack(
                track = targetTrack,
                messageId = targetMsgId,
                conversationId = conversationId,
                isPreviewMode = false,
                startPositionSeconds = startPos,
                fromSync = joiningExistingPartner
            )
        }

        val eventAction = if (joiningExistingPartner) "join" else "play"
        broadcastSyncEvent(
            MusicSyncEvent(
                senderId = localUserIdProvider(),
                senderName = localUserNameProvider(),
                conversationId = conversationId,
                action = eventAction,
                track = targetTrack,
                messageId = targetMsgId,
                positionSeconds = startPos
            )
        )
    }

    fun leaveListenTogether() {
        val current = _listenTogetherState.value
        val convId = current.conversationId
        _listenTogetherState.value = ListenTogetherState()
        if (!convId.isNullOrBlank()) {
            broadcastSyncEvent(
                MusicSyncEvent(
                    senderId = localUserIdProvider(),
                    senderName = localUserNameProvider(),
                    conversationId = convId,
                    action = "leave",
                    track = _playbackState.value.activeTrack,
                    messageId = _playbackState.value.activeMessageId,
                    positionSeconds = _playbackState.value.currentPositionSeconds
                )
            )
        }
    }

    fun onIncomingSyncEvent(event: MusicSyncEvent, currentUserId: String = localUserIdProvider()) {
        if (currentUserId.isNotBlank() && event.senderId == currentUserId) return

        val nowMs = System.currentTimeMillis()
        val elapsedMs = (nowMs - event.timestampMs).coerceAtLeast(0L)
        val currentSync = _listenTogetherState.value

        if (event.action == "leave") {
            if (currentSync.conversationId == event.conversationId) {
                _listenTogetherState.update {
                    it.copy(
                        partnerIsPlaying = false,
                        isFollowingPartner = false,
                        lastUpdatedMs = nowMs
                    )
                }
            }
            return
        }

        val trackFromEvent = event.track ?: currentSync.partnerTrack
        val nextSyncState = currentSync.copy(
            conversationId = event.conversationId,
            partnerId = event.senderId,
            partnerName = event.senderName.ifBlank { currentSync.partnerName ?: "Partner" },
            partnerTrack = trackFromEvent,
            partnerMessageId = event.messageId ?: currentSync.partnerMessageId,
            partnerIsPlaying = event.action == "play" || event.action == "switch" || event.action == "join",
            partnerPositionSeconds = event.positionSeconds,
            lastUpdatedMs = nowMs
        )
        _listenTogetherState.value = nextSyncState

        // Only mirror playback locally if user actively joined Listen Together for this conversation
        if (!currentSync.isActive || currentSync.conversationId != event.conversationId) {
            return
        }

        val currentPlayback = _playbackState.value
        when (event.action) {
            "switch", "play" -> {
                val targetTrack = trackFromEvent ?: return
                val isSameTrack = currentPlayback.activeTrack?.videoId == targetTrack.videoId && !currentPlayback.isPreviewMode
                if (!isSameTrack) {
                    val compensated = event.positionSeconds + (elapsedMs / 1000f)
                    playTrack(
                        track = targetTrack,
                        messageId = event.messageId,
                        conversationId = event.conversationId,
                        isPreviewMode = false,
                        startPositionSeconds = compensated,
                        fromSync = true
                    )
                } else {
                    if (!currentPlayback.isPlaying) {
                        resume(fromSync = true)
                    }
                    computeTargetSeekOnSync(
                        localPositionSeconds = currentPlayback.currentPositionSeconds,
                        remotePositionSeconds = event.positionSeconds,
                        elapsedSinceEventMs = elapsedMs,
                        isRemotePlaying = true
                    )?.let { targetSeek ->
                        seekTo(targetSeek, fromSync = true)
                    }
                }
            }
            "pause" -> {
                if (currentPlayback.isPlaying) {
                    pause(fromSync = true)
                }
                computeTargetSeekOnSync(
                    localPositionSeconds = currentPlayback.currentPositionSeconds,
                    remotePositionSeconds = event.positionSeconds,
                    elapsedSinceEventMs = elapsedMs,
                    isRemotePlaying = false
                )?.let { targetSeek ->
                    seekTo(targetSeek, fromSync = true)
                }
            }
            "seek" -> {
                computeTargetSeekOnSync(
                    localPositionSeconds = currentPlayback.currentPositionSeconds,
                    remotePositionSeconds = event.positionSeconds,
                    elapsedSinceEventMs = elapsedMs,
                    isRemotePlaying = currentPlayback.isPlaying
                )?.let { targetSeek ->
                    seekTo(targetSeek, fromSync = true)
                }
            }
        }
    }

    private fun broadcastSyncIfJoined(
        action: String,
        track: MusicTrack?,
        messageId: String?,
        positionSeconds: Float
    ) {
        val sync = _listenTogetherState.value
        val convId = sync.conversationId ?: return
        if (!sync.isActive) return
        broadcastSyncEvent(
            MusicSyncEvent(
                senderId = localUserIdProvider(),
                senderName = localUserNameProvider(),
                conversationId = convId,
                action = action,
                track = track,
                messageId = messageId,
                positionSeconds = positionSeconds
            )
        )
    }

    private fun broadcastSyncEvent(event: MusicSyncEvent) {
        _outgoingSyncRequests.tryEmit(event)
        externalSyncBroadcaster?.invoke(event)
    }

    private fun dispatchHostCommand(command: PlayerHostCommand) {
        if (command is PlayerHostCommand.LoadAndPlay) startPlaybackWatchdog(command.videoId)
        if (!_playbackState.value.isPlayerReady && command !is PlayerHostCommand.Stop) {
            pendingCommandAfterReady = command
        }
        _playerCommands.tryEmit(command)
    }

    /**
     * Smooth local timer fallback only while host WebView hasn't reported live ticks yet
     * (e.g. initial buffering or Robolectric test environment).
     */
    private fun ensureFallbackTickerRunning() {
        if (tickerJob?.isActive == true) return
        tickerJob = scope.launch {
            while (true) {
                delay(500L)
                val s = _playbackState.value
                if (!s.isPlaying || s.activeTrack == null) {
                    break
                }
                if (!s.isPlayerReady) {
                    val dur = s.durationSeconds.coerceAtLeast(1).toFloat()
                    val next = s.currentPositionSeconds + 0.5f
                    if (next >= dur) {
                        _playbackState.update { it.copy(isPlaying = false, currentPositionSeconds = 0f) }
                        break
                    } else {
                        _playbackState.update { it.copy(currentPositionSeconds = next) }
                    }
                }
            }
        }
    }

    private fun requestAudioFocus() {
        val am = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = audioFocusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setOnAudioFocusChangeListener(focusChangeListener)
                    .build()
                    .also { audioFocusRequest = it }
                am.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(focusChangeListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
            }
        }
    }

    private fun abandonAudioFocus() {
        val am = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(focusChangeListener)
            }
        }
    }
}

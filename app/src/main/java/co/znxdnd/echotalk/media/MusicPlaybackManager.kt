package co.znxdnd.echotalk.media

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.AudioAttributes as Media3AudioAttributes
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import co.znxdnd.echotalk.BuildConfig
import co.znxdnd.echotalk.companion.audio.CompanionBeatDetector
import co.znxdnd.echotalk.data.model.MusicQueueItem
import co.znxdnd.echotalk.data.model.MusicTrack
import co.znxdnd.echotalk.data.remote.ResolvedAudioStream
import co.znxdnd.echotalk.data.remote.YouTubeMusicService
import co.znxdnd.echotalk.utils.ResilienceGuardian
import java.util.UUID
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

enum class PlaybackEngine {
    NONE,
    NATIVE_STREAM,
    YOUTUBE_IFRAME
}

data class MusicPlaybackState(
    val activeTrack: MusicTrack? = null,
    val activeMessageId: String? = null,
    val conversationId: String? = null,
    val isPreviewMode: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isPlayerReady: Boolean = false,
    val activeEngine: PlaybackEngine = PlaybackEngine.NONE,
    val currentPositionSeconds: Float = 0f,
    val durationSeconds: Int = 0,
    val errorMessage: String? = null,
    val canOpenExternalFallback: Boolean = false,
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
    val lastUpdatedMs: Long = 0L,
    val sharedQueue: List<MusicQueueItem> = emptyList()
)

@Serializable
data class MusicSyncEvent(
    val senderId: String,
    val senderName: String,
    val conversationId: String,
    val action: String, // "play", "pause", "seek", "switch", "join", "leave", "queue_add", "queue_remove", "queue_advance", "queue_sync"
    val track: MusicTrack? = null,
    val messageId: String? = null,
    val positionSeconds: Float = 0f,
    val timestampMs: Long = System.currentTimeMillis(),
    val queueItem: MusicQueueItem? = null,
    val queueItemId: String? = null,
    val sharedQueue: List<MusicQueueItem>? = null
)

sealed class PlayerHostCommand {
    data class LoadAndPlay(val videoId: String, val startSeconds: Float = 0f) : PlayerHostCommand()
    data object Play : PlayerHostCommand()
    data object Pause : PlayerHostCommand()
    data class SeekTo(val seconds: Float) : PlayerHostCommand()
    data object Stop : PlayerHostCommand()
}

interface NativeAudioCallbacks {
    fun onNativeBuffering()
    fun onNativeReady(durationSeconds: Int?, isPlaying: Boolean)
    fun onNativeIsPlayingChanged(isPlaying: Boolean)
    fun onNativeEnded()
    fun onNativeError(reason: String)
}

interface NativeAudioBackend {
    fun loadAndPlay(stream: ResolvedAudioStream, startPositionSeconds: Float)
    fun loadAndPlay(stream: ResolvedAudioStream, startPositionSeconds: Float, track: MusicTrack?) {
        loadAndPlay(stream, startPositionSeconds)
    }
    fun play()
    fun pause()
    fun seekTo(seconds: Float)
    fun stop()
    fun currentPositionSeconds(): Float
    fun durationSeconds(): Int?
    fun release()
}

@OptIn(UnstableApi::class)
private class ExoPlayerNativeAudioBackend(
    private val context: Context,
    private val service: YouTubeMusicService,
    private val callbacks: NativeAudioCallbacks
) : NativeAudioBackend {

    private var player: ExoPlayer? = null
    @Volatile
    private var currentUserAgent: String = "EchoTalk/1.0 (Android)"

    private fun buildOrReusePlayer(userAgent: String): ExoPlayer {
        currentUserAgent = userAgent.ifBlank { "EchoTalk/1.0 (Android)" }
        player?.let { return it }

        val dynamicUaClient = service.sharedHttpClient.newBuilder()
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", currentUserAgent)
                    .build()
                chain.proceed(req)
            }
            .build()

        val okHttpFactory = OkHttpDataSource.Factory(dynamicUaClient)
        val mediaSourceFactory = DefaultMediaSourceFactory(
            androidx.media3.datasource.DefaultDataSource.Factory(context, okHttpFactory)
        )

        val renderersFactory = object : DefaultRenderersFactory(context) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(CompanionBeatDetector.getInstance().pcmAudioProcessor))
                    .build()
            }
        }

        val created = ExoPlayer.Builder(context, renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setHandleAudioBecomingNoisy(true)
            .setAudioAttributes(
                Media3AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ false
            )
            .build()

        created.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_BUFFERING -> callbacks.onNativeBuffering()
                    Player.STATE_READY -> {
                        val durSec = (created.duration / 1000L).toInt().takeIf { created.duration != C.TIME_UNSET && it > 0 }
                        callbacks.onNativeReady(durSec, created.isPlaying)
                    }
                    Player.STATE_ENDED -> callbacks.onNativeEnded()
                    Player.STATE_IDLE -> Unit
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                callbacks.onNativeIsPlayingChanged(isPlaying)
            }

            override fun onPlayerError(error: PlaybackException) {
                callbacks.onNativeError("${error.errorCodeName}: ${error.message.orEmpty()}")
            }
        })

        player = created
        return created
    }

    fun getOrCreateSharedPlayer(): ExoPlayer = buildOrReusePlayer(currentUserAgent)

    override fun loadAndPlay(stream: ResolvedAudioStream, startPositionSeconds: Float) {
        loadAndPlay(stream, startPositionSeconds, null)
    }

    override fun loadAndPlay(stream: ResolvedAudioStream, startPositionSeconds: Float, track: MusicTrack?) {
        val exo = buildOrReusePlayer(stream.userAgent)
        val itemBuilder = MediaItem.Builder().setUri(stream.url)
        if (stream.isHls) {
            itemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
        }
        if (track != null) {
            itemBuilder.setMediaMetadata(MusicPlaybackManager.buildMediaMetadata(track))
        }
        exo.setMediaItem(itemBuilder.build())
        val startMs = (startPositionSeconds * 1000f).toLong().coerceAtLeast(0L)
        if (startMs > 0L) {
            exo.seekTo(startMs)
        }
        exo.prepare()
        exo.playWhenReady = true
    }

    override fun play() {
        player?.playWhenReady = true
        player?.play()
    }

    override fun pause() {
        player?.pause()
    }

    override fun seekTo(seconds: Float) {
        val targetMs = (seconds * 1000f).toLong().coerceAtLeast(0L)
        player?.seekTo(targetMs)
    }

    override fun stop() {
        player?.stop()
        player?.clearMediaItems()
    }

    override fun currentPositionSeconds(): Float {
        val p = player ?: return 0f
        return (p.currentPosition.coerceAtLeast(0L) / 1000f)
    }

    override fun durationSeconds(): Int? {
        val p = player ?: return null
        val d = p.duration
        return if (d != C.TIME_UNSET && d > 0L) (d / 1000L).toInt() else null
    }

    override fun release() {
        player?.release()
        player = null
    }
}

/**
 * Global singleton orchestrator for inline YouTube Music playback, combining:
 * 1) Direct InnerTube audio/HLS stream playback via Media3 ExoPlayer (primary, immune to WebView embed blocks)
 * 2) Repaired in-app YouTube IFrame WebView player host (automatic failover / fallback)
 * 3) Audio focus management, picker previews, floating mini-player, and Listen Together sync.
 */
class MusicPlaybackManager private constructor() {

    companion object {
        private const val TAG = "MusicPlaybackManager"
        const val SYNC_DRIFT_TOLERANCE_SECONDS = 1.5f
        private const val WATCHDOG_TIMEOUT_MS = 10_000L
        private const val MAX_STREAM_RECOVERIES_PER_WINDOW = 3
        private const val STREAM_RECOVERY_WINDOW_MS = 60_000L
        private const val PREMATURE_END_THRESHOLD_SECONDS = 10f
        const val STREAM_RECOVERY_FAILED_MESSAGE =
            "Couldn't keep this song playing. Tap play to continue from here."

        @Volatile
        private var instance: MusicPlaybackManager? = null

        fun getInstance(): MusicPlaybackManager {
            return instance ?: synchronized(this) {
                instance ?: MusicPlaybackManager().also { instance = it }
            }
        }

        fun getInstanceOrNull(): MusicPlaybackManager? = instance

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

        fun buildMediaMetadata(track: MusicTrack): androidx.media3.common.MediaMetadata {
            val builder = androidx.media3.common.MediaMetadata.Builder()
                .setTitle(track.title)
                .setArtist(track.artist)
            if (!track.album.isNullOrBlank()) {
                builder.setAlbumTitle(track.album)
            }
            if (track.thumbnailUrl.isNotBlank()) {
                runCatching { android.net.Uri.parse(track.thumbnailUrl) }
                    .getOrNull()
                    ?.let { builder.setArtworkUri(it) }
            }
            return builder.build()
        }
    }

    private val scope = CoroutineScope(
        SupervisorJob() + ResilienceGuardian.safeScopeExceptionHandler(TAG)
    )

    private val _playbackState = MutableStateFlow(MusicPlaybackState())
    val playbackState: StateFlow<MusicPlaybackState> = _playbackState.asStateFlow()

    private val _listenTogetherState = MutableStateFlow(ListenTogetherState())
    val listenTogetherState: StateFlow<ListenTogetherState> = _listenTogetherState.asStateFlow()

    private val _keepPlayingInBackground = MutableStateFlow(true)
    val keepPlayingInBackground: StateFlow<Boolean> = _keepPlayingInBackground.asStateFlow()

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
    private var coordinatorToken: Pair<SingleAudioCoordinator.AudioOwner, SingleAudioCoordinator.PauseCallback>? = null
    private var focusHeld = false
    private var pausedByFocus = false
    private var expectingNativePauseCallback = false
    private var hasStartedPlayingForCurrentTrack = false
    private val streamRecoveryTimestamps = mutableListOf<Long>()
    private val recordedPauseReasonsForTests = mutableListOf<String>()
    private var clockMsProvider: () -> Long = { System.currentTimeMillis() }

    private var nativePositionPollJob: Job? = null
    private var streamLoadJob: Job? = null
    private var watchdogJob: Job? = null
    private var notificationSyncJob: Job? = null

    private var pendingCommandAfterReady: PlayerHostCommand? = null
    private var hostAvailable = true
    private var hostRetryCount = 0
    private var hostAliveForCurrentTrack = false

    private var playbackGeneration = 0L
    private var nativeRefreshAttempted = false
    private var nativeFallbackAttempted = false
    private var youtubeFallbackAttempted = false

    private var localUserIdProvider: () -> String = { "" }
    private var localUserNameProvider: () -> String = { "You" }
    private var externalSyncBroadcaster: ((MusicSyncEvent) -> Unit)? = null

    private var streamResolver: suspend (String, Boolean) -> ResolvedAudioStream? = { videoId, forceRefresh ->
        YouTubeMusicService.getInstance().resolveDirectAudioStream(videoId, forceRefresh)
    }

    private var nativeBackend: NativeAudioBackend? = null
    private var customTestBackend: NativeAudioBackend? = null

    private fun syncBeatDetector(state: MusicPlaybackState = _playbackState.value) {
        val active = state.isPlaying && !state.isPreviewMode && state.activeTrack != null
        CompanionBeatDetector.getInstance().updatePlaybackState(
            isPlaying = active,
            engine = state.activeEngine,
            positionSeconds = state.currentPositionSeconds,
            trackId = state.activeTrack?.videoId
        )
    }

    private fun recordPauseReason(reason: String) {
        recordedPauseReasonsForTests.add(reason)
        Log.i(TAG, "pause reason=$reason")
    }

    private val nativeCallbacks = object : NativeAudioCallbacks {
        override fun onNativeBuffering() {
            if (_playbackState.value.activeEngine != PlaybackEngine.NATIVE_STREAM) return
            _playbackState.update { it.copy(isBuffering = true) }
        }

        override fun onNativeReady(durationSeconds: Int?, isPlaying: Boolean) {
            if (_playbackState.value.activeEngine != PlaybackEngine.NATIVE_STREAM) return
            hostAliveForCurrentTrack = true
            watchdogJob?.cancel()
            if (isPlaying) {
                hasStartedPlayingForCurrentTrack = true
                expectingNativePauseCallback = false
            } else if (_playbackState.value.isPlaying && !expectingNativePauseCallback) {
                recordPauseReason("STREAM_ERROR")
            }
            _playbackState.update { state ->
                state.copy(
                    isBuffering = false,
                    isPlaying = isPlaying,
                    durationSeconds = durationSeconds?.takeIf { it > 0 } ?: state.durationSeconds,
                    errorMessage = null,
                    canOpenExternalFallback = false
                )
            }
            if (isPlaying) {
                ensureNativePositionPolling()
            }
            syncBeatDetector()
        }

        override fun onNativeIsPlayingChanged(isPlaying: Boolean) {
            if (_playbackState.value.activeEngine != PlaybackEngine.NATIVE_STREAM) return
            if (isPlaying) {
                hostAliveForCurrentTrack = true
                hasStartedPlayingForCurrentTrack = true
                expectingNativePauseCallback = false
                watchdogJob?.cancel()
                _playbackState.update { it.copy(isPlaying = true, isBuffering = false, errorMessage = null) }
                ensureNativePositionPolling()
            } else {
                if (_playbackState.value.isPlaying && !expectingNativePauseCallback) {
                    recordPauseReason("STREAM_ERROR")
                }
                _playbackState.update { it.copy(isPlaying = false) }
            }
            syncBeatDetector()
        }

        override fun onNativeEnded() {
            if (_playbackState.value.activeEngine != PlaybackEngine.NATIVE_STREAM) return
            val state = _playbackState.value
            val backendPos = runCatching { nativeBackend?.currentPositionSeconds() }.getOrNull()
            val pos = maxOf(backendPos ?: 0f, state.currentPositionSeconds)
            val backendDur = runCatching { nativeBackend?.durationSeconds() }.getOrNull()
            val dur = (backendDur?.takeIf { it > 0 } ?: state.durationSeconds).toFloat()

            if (dur > 0f && (dur - pos) > PREMATURE_END_THRESHOLD_SECONDS) {
                _playbackState.update { it.copy(currentPositionSeconds = pos) }
                handleNativePlaybackFailure("Premature end")
                return
            }

            nativePositionPollJob?.cancel()
            expectingNativePauseCallback = true
            pausedByFocus = false
            abandonAudioFocus()
            recordPauseReason("TRACK_ENDED")
            val nextQueued = consumeNextSharedQueueItem()
            if (nextQueued != null) {
                playTrack(
                    track = nextQueued.track,
                    messageId = nextQueued.messageId,
                    conversationId = _listenTogetherState.value.conversationId,
                    isPreviewMode = false,
                    fromSync = false
                )
            } else {
                _playbackState.update {
                    it.copy(isPlaying = false, isBuffering = false, currentPositionSeconds = 0f)
                }
                syncBeatDetector()
            }
        }

        override fun onNativeError(reason: String) {
            if (_playbackState.value.activeEngine != PlaybackEngine.NATIVE_STREAM) return
            handleNativePlaybackFailure(reason)
        }
    }

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                if (!_playbackState.value.isPlaying) {
                    return@OnAudioFocusChangeListener
                }
                focusHeld = false
                pausedByFocus = false
                pauseInternal(fromSync = false, reason = "FOCUS_LOSS_PERMANENT")
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                if (!_playbackState.value.isPlaying) {
                    return@OnAudioFocusChangeListener
                }
                val hadFocus = focusHeld
                focusHeld = false
                pausedByFocus = hadFocus
                pauseInternal(fromSync = false, reason = "FOCUS_LOSS_TRANSIENT")
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                if (pausedByFocus) {
                    pausedByFocus = false
                    focusHeld = true
                    resume(fromSync = false)
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> Unit
        }
    }

    internal fun onHostStateChangedForNativeTestReady(durationSeconds: Int?, isPlaying: Boolean) {
        nativeCallbacks.onNativeReady(durationSeconds, isPlaying)
    }

    internal fun onAudioFocusChangeForTests(focusChange: Int) {
        focusChangeListener.onAudioFocusChange(focusChange)
    }

    internal fun setAudioFocusHeldForTests(held: Boolean) {
        focusHeld = held
    }

    internal fun isFocusHeldForTests(): Boolean = focusHeld

    internal fun isPausedByFocusForTests(): Boolean = pausedByFocus

    internal fun onNativeErrorForTests(reason: String = "stream_error") {
        nativeCallbacks.onNativeError(reason)
    }

    internal fun onNativeEndedForTests() {
        nativeCallbacks.onNativeEnded()
    }

    internal fun onNativeIsPlayingChangedForTests(isPlaying: Boolean) {
        nativeCallbacks.onNativeIsPlayingChanged(isPlaying)
    }

    internal fun getPauseReasonsForTests(): List<String> = recordedPauseReasonsForTests.toList()

    internal fun streamRecoveryCountForTests(): Int = streamRecoveryTimestamps.size

    internal fun configureForTests(
        resolver: (suspend (String, Boolean) -> ResolvedAudioStream?)? = null,
        backend: NativeAudioBackend? = null,
        isHostAvailable: Boolean = true,
        clockMs: (() -> Long)? = null,
        syncBroadcaster: ((MusicSyncEvent) -> Unit)? = null
    ) {
        if (resolver != null) streamResolver = resolver
        customTestBackend = backend
        nativeBackend = backend
        hostAvailable = isHostAvailable
        if (clockMs != null) clockMsProvider = clockMs
        if (syncBroadcaster != null) externalSyncBroadcaster = syncBroadcaster
    }

    internal fun resetForTests() {
        notificationSyncJob?.cancel()
        notificationSyncJob = null
        streamLoadJob?.cancel()
        streamLoadJob = null
        watchdogJob?.cancel()
        watchdogJob = null
        nativePositionPollJob?.cancel()
        nativePositionPollJob = null
        scope.coroutineContext[Job]?.cancelChildren()
        externalSyncBroadcaster = null
        stop(clearTrack = true)
        appContext = null
        audioManager = null
        coordinatorToken = null
        localUserIdProvider = { "" }
        localUserNameProvider = { "You" }
        streamResolver = { videoId, forceRefresh ->
            YouTubeMusicService.getInstance().resolveDirectAudioStream(videoId, forceRefresh)
        }
        clockMsProvider = { System.currentTimeMillis() }
        customTestBackend = null
        nativeBackend?.release()
        nativeBackend = null
        hostAvailable = true
        focusHeld = false
        pausedByFocus = false
        expectingNativePauseCallback = false
        hasStartedPlayingForCurrentTrack = false
        streamRecoveryTimestamps.clear()
        recordedPauseReasonsForTests.clear()
        _listenTogetherState.value = ListenTogetherState()
        _playbackState.value = MusicPlaybackState()
        MusicPlaybackNotificationController.resetForTests()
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
        if (coordinatorToken == null) {
            coordinatorToken = SingleAudioCoordinator.register(SingleAudioCoordinator.AudioOwner.MUSIC) {
                if (_playbackState.value.isPlaying || _playbackState.value.isBuffering) {
                    pauseInternal(fromSync = false, reason = "OTHER_AUDIO_STARTED")
                }
            }
        }
        val ctx = appContext
        if (ctx != null && notificationSyncJob?.isActive != true) {
            notificationSyncJob = scope.launch(co.znxdnd.echotalk.utils.AppDispatchers.io) {
                _playbackState
                    .map { state ->
                        val t = state.activeTrack
                        listOf(
                            t?.videoId,
                            t?.title,
                            t?.artist,
                            t?.sourcePlatform,
                            state.activeEngine,
                            state.isPlaying,
                            state.isBuffering,
                            state.isPreviewMode,
                            _keepPlayingInBackground.value,
                            _listenTogetherState.value.sharedQueue.size
                        )
                    }
                    .distinctUntilChanged()
                    .collect {
                        val state = _playbackState.value
                        if (state.isPreviewMode) return@collect
                        val allowBackground = _keepPlayingInBackground.value
                        syncBackgroundMediaServices(ctx, state, allowBackground)
                    }
            }
        }
        localUserIdProvider = currentUserIdProvider
        localUserNameProvider = currentUserNameProvider
        if (syncBroadcaster != null) {
            externalSyncBroadcaster = syncBroadcaster
        }
    }

    fun attachContext(context: Context) {
        if (appContext == null) {
            appContext = context.applicationContext
            audioManager = appContext?.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        }
    }

    fun sharedPlayer(context: Context? = appContext): Player? {
        if (context != null) attachContext(context)
        val backend = ensureNativeBackend()
        return (backend as? ExoPlayerNativeAudioBackend)?.getOrCreateSharedPlayer()
    }

    private fun syncBackgroundMediaServices(
        ctx: Context,
        state: MusicPlaybackState,
        allowBackground: Boolean
    ) {
        runCatching {
            val shouldRunSession = EchoMediaService.shouldRunBackgroundService(state, allowBackground)
            if (shouldRunSession) {
                // Use EchoMediaService (Media3 MediaSessionService) as the canonical foreground service
                // so lock-screen controls work reliably while the app is closed without two services fighting.
                MediaPlaybackService.stop(ctx)
                EchoMediaService.sync(ctx, state, true)
                MusicPlaybackNotificationController.update(ctx, state, allowBackground)
            } else {
                MusicPlaybackNotificationController.update(ctx, state, allowBackground)
                if (!allowBackground ||
                    state.activeTrack == null ||
                    state.activeEngine == PlaybackEngine.NONE ||
                    state.activeTrack.isOnlineOnly ||
                    state.activeEngine == PlaybackEngine.YOUTUBE_IFRAME
                ) {
                    MediaPlaybackService.stop(ctx)
                    EchoMediaService.stop(ctx)
                }
            }
        }
    }

    fun setKeepPlayingInBackground(enabled: Boolean) {
        _keepPlayingInBackground.value = enabled
        val ctx = appContext ?: return
        if (!enabled) {
            EchoMediaService.stop(ctx)
            MediaPlaybackService.stop(ctx)
            MusicPlaybackNotificationController.cancel(ctx)
        } else {
            val state = _playbackState.value
            val canBg = EchoMediaService.shouldRunBackgroundService(state, true)
            if (canBg) {
                syncBackgroundMediaServices(ctx, state, true)
            }
        }
    }

    fun onAppBackgrounded(keepPlayingInBackground: Boolean = _keepPlayingInBackground.value) {
        _keepPlayingInBackground.value = keepPlayingInBackground
        val state = _playbackState.value
        val activeTrack = state.activeTrack
        val isOnlineOnlyOrEmbedded = activeTrack?.isOnlineOnly == true ||
            state.activeEngine == PlaybackEngine.YOUTUBE_IFRAME
        if (isOnlineOnlyOrEmbedded && (state.isPlaying || state.isBuffering)) {
            pauseInternal(fromSync = false, reason = "ONLINE_ONLY_BACKGROUND")
            appContext?.let { ctx ->
                EchoMediaService.stop(ctx)
                MediaPlaybackService.stop(ctx)
                MusicPlaybackNotificationController.cancel(ctx)
            }
            return
        }
        if (!keepPlayingInBackground) {
            if (state.isPlaying || state.isBuffering) {
                pauseInternal(fromSync = false, reason = "BACKGROUND_DISABLED")
            }
            appContext?.let { ctx ->
                EchoMediaService.stop(ctx)
                MediaPlaybackService.stop(ctx)
                MusicPlaybackNotificationController.cancel(ctx)
            }
        } else if (activeTrack != null && (state.isPlaying || state.isBuffering) && !state.isPreviewMode) {
            appContext?.let { ctx ->
                syncBackgroundMediaServices(ctx, state, true)
            }
        }
    }

    private fun ensureNativeBackend(): NativeAudioBackend? {
        customTestBackend?.let { return it }
        nativeBackend?.let { return it }
        if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
            return null
        }
        val ctx = appContext ?: return null
        return ExoPlayerNativeAudioBackend(
            context = ctx,
            service = YouTubeMusicService.getInstance(),
            callbacks = nativeCallbacks
        ).also { nativeBackend = it }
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
            if (current.isPlaying || current.isBuffering) {
                pause()
            } else {
                resume()
            }
        } else {
            val restartPos = if (sameSource) current.currentPositionSeconds.coerceAtLeast(0f) else 0f
            playTrack(
                track = track,
                messageId = messageId,
                conversationId = conversationId,
                isPreviewMode = isPreviewMode,
                startPositionSeconds = restartPos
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
        playbackGeneration += 1L
        val generation = playbackGeneration
        syncProtectedCacheTracks(activeTrack = track)

        streamLoadJob?.cancel()
        watchdogJob?.cancel()
        nativePositionPollJob?.cancel()

        hostRetryCount = 0
        hostAliveForCurrentTrack = false
        nativeRefreshAttempted = false
        nativeFallbackAttempted = false
        youtubeFallbackAttempted = false
        hasStartedPlayingForCurrentTrack = false
        expectingNativePauseCallback = false
        pausedByFocus = false
        streamRecoveryTimestamps.clear()

        SingleAudioCoordinator.claim(SingleAudioCoordinator.AudioOwner.MUSIC)
        if (!focusHeld) {
            requestAudioFocus()
        }
        val prevState = _playbackState.value
        val sameVideo = prevState.activeTrack?.videoId == track.videoId &&
            prevState.errorMessage == null &&
            prevState.activeEngine != PlaybackEngine.NONE
        val targetStart = startPositionSeconds.coerceAtLeast(0f)

        if (sameVideo &&
            !prevState.isBuffering &&
            prevState.activeEngine == PlaybackEngine.NATIVE_STREAM &&
            targetStart <= 0.1f &&
            prevState.currentPositionSeconds < 1f
        ) {
            _playbackState.update {
                it.copy(
                    activeMessageId = messageId,
                    conversationId = conversationId ?: it.conversationId,
                    isPreviewMode = isPreviewMode,
                    isPlaying = true,
                    isBuffering = false,
                    errorMessage = null,
                    canOpenExternalFallback = false
                )
            }
            ensureNativeBackend()?.play()
            ensureNativePositionPolling()
            if (!fromSync && !isPreviewMode) {
                broadcastSyncIfJoined(action = "switch", track = track, messageId = messageId, positionSeconds = targetStart)
            }
            return
        }

        // Stop any active previous engine cleanly so two players never overlap
        runCatching { nativeBackend?.stop() }
        if (prevState.activeEngine == PlaybackEngine.YOUTUBE_IFRAME) {
            _playerCommands.tryEmit(PlayerHostCommand.Stop)
        }

        _playbackState.update {
            it.copy(
                activeTrack = track,
                activeMessageId = messageId,
                conversationId = conversationId ?: it.conversationId,
                isPreviewMode = isPreviewMode,
                isPlaying = false,
                isBuffering = true,
                activeEngine = PlaybackEngine.NONE,
                currentPositionSeconds = targetStart,
                durationSeconds = track.durationSeconds.coerceAtLeast(1),
                errorMessage = null,
                canOpenExternalFallback = false
            )
        }

        if (!fromSync && !isPreviewMode) {
            broadcastSyncIfJoined(action = "switch", track = track, messageId = messageId, positionSeconds = targetStart)
        }

        streamLoadJob = scope.launch(Dispatchers.Main.immediate) {
            val preResolvedUrl = track.previewAudioUrl?.trim()?.takeIf { it.startsWith("https://") }
            val cacheManager = appContext?.let { MusicCacheManager.getInstance(it) }
            val cachedFile = if (cacheManager != null && cacheManager.canAutoDownload(track)) {
                cacheManager.getCachedFile(track)
            } else {
                null
            }
            val backend = ensureNativeBackend()

            val stream: ResolvedAudioStream? = if (backend != null) {
                when {
                    cachedFile != null -> ResolvedAudioStream(
                        videoId = track.videoId,
                        url = android.net.Uri.fromFile(cachedFile).toString(),
                        mimeType = "audio/mp4",
                        userAgent = "EchoTalk/1.0 (Android)",
                        isHls = false,
                        durationSeconds = track.durationSeconds,
                        expiresAtEpochSeconds = (System.currentTimeMillis() / 1000L) + 86_400L,
                        sourceClient = "LOCAL_CACHE"
                    )
                    preResolvedUrl != null -> ResolvedAudioStream(
                        videoId = track.videoId,
                        url = preResolvedUrl,
                        mimeType = "audio/mp4",
                        userAgent = "EchoTalk/1.0 (Android)",
                        isHls = preResolvedUrl.contains(".m3u8", ignoreCase = true),
                        durationSeconds = track.durationSeconds,
                        expiresAtEpochSeconds = (System.currentTimeMillis() / 1000L) + 1800L,
                        sourceClient = "PRE_RESOLVED"
                    )
                    else -> runCatching { streamResolver(track.videoId, false) }.getOrNull()
                }
            } else {
                null
            }

            if (cacheManager != null && cacheManager.canAutoDownload(track) && cachedFile == null && preResolvedUrl != null) {
                scope.launch(co.znxdnd.echotalk.utils.AppDispatchers.io) {
                    runCatching { cacheManager.downloadIfAllowed(track, preResolvedUrl) }
                }
            }

            if (playbackGeneration != generation || _playbackState.value.activeTrack?.videoId != track.videoId) {
                return@launch
            }

            if (stream != null && backend != null) {
                startNativePlayback(track, stream, targetStart, generation)
            } else if (hostAvailable) {
                startYouTubeIframePlayback(track, targetStart, generation)
            } else {
                markFatalPlaybackError(
                    message = "Couldn't load an audio stream for this song. Try again or open in YouTube."
                )
            }
        }
    }

    private fun startNativePlayback(
        track: MusicTrack,
        stream: ResolvedAudioStream,
        startSeconds: Float,
        generation: Long
    ) {
        val backend = ensureNativeBackend() ?: run {
            if (hostAvailable) {
                startYouTubeIframePlayback(track, startSeconds, generation)
            } else {
                markFatalPlaybackError("Audio engine unavailable on this device.")
            }
            return
        }
        hostAliveForCurrentTrack = false
        _playerCommands.tryEmit(PlayerHostCommand.Stop)
        _playbackState.update { state ->
            state.copy(
                activeEngine = PlaybackEngine.NATIVE_STREAM,
                isBuffering = true,
                durationSeconds = stream.durationSeconds?.takeIf { it > 0 } ?: state.durationSeconds,
                errorMessage = null,
                canOpenExternalFallback = false
            )
        }
        startPlaybackWatchdog(track.videoId, generation)
        runCatching {
            backend.loadAndPlay(stream, startSeconds, track)
        }.onFailure { err ->
            handleNativePlaybackFailure(err.message ?: "Stream error")
        }
    }

    private fun startYouTubeIframePlayback(
        track: MusicTrack,
        startSeconds: Float,
        generation: Long
    ) {
        nativePositionPollJob?.cancel()
        runCatching { nativeBackend?.stop() }
        hostAliveForCurrentTrack = false
        _playbackState.update {
            it.copy(
                activeEngine = PlaybackEngine.YOUTUBE_IFRAME,
                isBuffering = true,
                errorMessage = null,
                canOpenExternalFallback = false
            )
        }
        startPlaybackWatchdog(track.videoId, generation)
        dispatchHostCommand(PlayerHostCommand.LoadAndPlay(track.videoId, startSeconds))
    }

    private fun handleNativePlaybackFailure(reason: String) {
        val state = _playbackState.value
        val track = state.activeTrack ?: return
        val generation = playbackGeneration
        val backendPos = runCatching { nativeBackend?.currentPositionSeconds() }.getOrNull()
        val resumePos = if (backendPos != null && backendPos > 0f) {
            backendPos
        } else {
            state.currentPositionSeconds
        }
        _playbackState.update { it.copy(currentPositionSeconds = resumePos) }

        if (hasStartedPlayingForCurrentTrack) {
            val nowMs = clockMsProvider()
            streamRecoveryTimestamps.removeAll { nowMs - it > STREAM_RECOVERY_WINDOW_MS }
            streamRecoveryTimestamps.add(nowMs)

            if (streamRecoveryTimestamps.size >= MAX_STREAM_RECOVERIES_PER_WINDOW) {
                streamLoadJob?.cancel()
                watchdogJob?.cancel()
                nativePositionPollJob?.cancel()
                expectingNativePauseCallback = true
                pausedByFocus = false
                abandonAudioFocus()
                runCatching { nativeBackend?.pause() }
                recordPauseReason("STREAM_RECOVERY_FAILED")
                _playbackState.update {
                    it.copy(
                        isPlaying = false,
                        isBuffering = false,
                        currentPositionSeconds = resumePos,
                        errorMessage = STREAM_RECOVERY_FAILED_MESSAGE,
                        canOpenExternalFallback = true
                    )
                }
                syncBeatDetector()
                return
            }

            recordPauseReason("STREAM_ERROR")
            streamLoadJob?.cancel()
            watchdogJob?.cancel()
            streamLoadJob = scope.launch(Dispatchers.Main.immediate) {
                val refreshed = runCatching { streamResolver(track.videoId, true) }.getOrNull()
                if (playbackGeneration != generation || _playbackState.value.activeTrack?.videoId != track.videoId) {
                    return@launch
                }
                if (refreshed != null) {
                    startNativePlayback(track, refreshed, resumePos, generation)
                } else if (!youtubeFallbackAttempted && hostAvailable) {
                    youtubeFallbackAttempted = true
                    startYouTubeIframePlayback(track, resumePos, generation)
                } else {
                    markFatalPlaybackError(
                        message = "Couldn't play this song right now. Tap play to try again or open the link.",
                        pauseReason = "STREAM_RECOVERY_FAILED"
                    )
                }
            }
            return
        }

        if (!nativeRefreshAttempted) {
            nativeRefreshAttempted = true
            recordPauseReason("STREAM_ERROR")
            streamLoadJob?.cancel()
            streamLoadJob = scope.launch(Dispatchers.Main.immediate) {
                val refreshed = runCatching { streamResolver(track.videoId, true) }.getOrNull()
                if (playbackGeneration != generation || _playbackState.value.activeTrack?.videoId != track.videoId) {
                    return@launch
                }
                if (refreshed != null) {
                    startNativePlayback(track, refreshed, resumePos, generation)
                } else if (!youtubeFallbackAttempted && hostAvailable) {
                    youtubeFallbackAttempted = true
                    startYouTubeIframePlayback(track, resumePos, generation)
                } else {
                    markFatalPlaybackError(
                        message = "Couldn't stream this song right now. Tap play or open the link.",
                        pauseReason = "STREAM_RECOVERY_FAILED"
                    )
                }
            }
            return
        }

        if (!youtubeFallbackAttempted && hostAvailable) {
            youtubeFallbackAttempted = true
            recordPauseReason("STREAM_ERROR")
            startYouTubeIframePlayback(track, resumePos, generation)
        } else {
            markFatalPlaybackError(
                message = "Couldn't play this song right now. Tap play to try again or open the link.",
                pauseReason = "STREAM_RECOVERY_FAILED"
            )
        }
    }

    fun pause(fromSync: Boolean = false) {
        pauseInternal(
            fromSync = fromSync,
            reason = if (fromSync) "SYNC_PAUSE" else "USER_PAUSE"
        )
    }

    private fun pauseInternal(fromSync: Boolean, reason: String) {
        val state = _playbackState.value
        if (state.activeTrack == null) return
        streamLoadJob?.cancel()
        watchdogJob?.cancel()
        nativePositionPollJob?.cancel()
        expectingNativePauseCallback = true
        if (reason != "FOCUS_LOSS_TRANSIENT") {
            pausedByFocus = false
            abandonAudioFocus()
        }
        recordPauseReason(reason)
        _playbackState.update {
            it.copy(isPlaying = false, isBuffering = false)
        }
        syncBeatDetector()
        when (state.activeEngine) {
            PlaybackEngine.NATIVE_STREAM -> runCatching { nativeBackend?.pause() }
            PlaybackEngine.YOUTUBE_IFRAME -> dispatchHostCommand(PlayerHostCommand.Pause)
            PlaybackEngine.NONE -> Unit
        }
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
        if (state.activeEngine == PlaybackEngine.NONE || state.errorMessage != null) {
            playTrack(
                track = track,
                messageId = state.activeMessageId,
                conversationId = state.conversationId,
                isPreviewMode = state.isPreviewMode,
                startPositionSeconds = state.currentPositionSeconds,
                fromSync = fromSync
            )
            return
        }

        pausedByFocus = false
        expectingNativePauseCallback = false
        if (!focusHeld) {
            requestAudioFocus()
        }
        _playbackState.update {
            it.copy(isPlaying = true, errorMessage = null, canOpenExternalFallback = false)
        }
        syncBeatDetector()
        when (state.activeEngine) {
            PlaybackEngine.NATIVE_STREAM -> {
                runCatching { nativeBackend?.play() }
                ensureNativePositionPolling()
            }
            PlaybackEngine.YOUTUBE_IFRAME -> {
                dispatchHostCommand(PlayerHostCommand.Play)
            }
            PlaybackEngine.NONE -> Unit
        }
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
        when (state.activeEngine) {
            PlaybackEngine.NATIVE_STREAM -> runCatching { nativeBackend?.seekTo(clamped) }
            PlaybackEngine.YOUTUBE_IFRAME -> dispatchHostCommand(PlayerHostCommand.SeekTo(clamped))
            PlaybackEngine.NONE -> Unit
        }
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
        val prev = _playbackState.value
        val hadActiveMedia = prev.activeTrack != null || prev.isPlaying || prev.isBuffering
        playbackGeneration += 1L
        streamLoadJob?.cancel()
        streamLoadJob = null
        watchdogJob?.cancel()
        watchdogJob = null
        nativePositionPollJob?.cancel()
        nativePositionPollJob = null
        pendingCommandAfterReady = null
        expectingNativePauseCallback = true
        hasStartedPlayingForCurrentTrack = false
        pausedByFocus = false
        streamRecoveryTimestamps.clear()
        abandonAudioFocus()

        if (hadActiveMedia) {
            recordPauseReason("STOPPED")
        }

        runCatching { nativeBackend?.stop() }
        dispatchHostCommand(PlayerHostCommand.Stop)

        if (clearTrack) {
            _playbackState.value = MusicPlaybackState(isPlayerReady = _playbackState.value.isPlayerReady)
            appContext?.let {
                MusicPlaybackNotificationController.cancel(it)
                MediaPlaybackService.stop(it)
                EchoMediaService.stop(it)
            }
        } else {
            _playbackState.update {
                it.copy(isPlaying = false, isBuffering = false, currentPositionSeconds = 0f)
            }
        }
        syncBeatDetector()
    }

    fun pausePreviewIfActive() {
        if (_playbackState.value.isPreviewMode) {
            stop(clearTrack = true)
        }
    }

    fun resetForSessionEnd() {
        _listenTogetherState.value = ListenTogetherState()
        stop(clearTrack = true)
    }

    fun releaseHeavyResources() {
        val state = _playbackState.value
        val preserveActiveBackground = state.isPlaying || state.isBuffering || pausedByFocus
        if (!preserveActiveBackground) {
            stop(clearTrack = false)
            runCatching { nativeBackend?.release() }
        }
    }

    fun onVoiceRecordingOrCallStarted() {
        if (_playbackState.value.isPlaying || _playbackState.value.isBuffering) {
            pausedByFocus = false
            pauseInternal(fromSync = false, reason = "VOICE_OR_CALL")
        }
    }

    fun onHostUnavailable() {
        hostAvailable = false
        val current = _playbackState.value
        if (current.activeEngine == PlaybackEngine.YOUTUBE_IFRAME && current.activeTrack != null) {
            onHostError(153)
        }
    }

    // =========================================================================
    // Embedded IFrame Player Host Callbacks
    // =========================================================================

    fun onHostPlayerReady() {
        _playbackState.update { it.copy(isPlayerReady = true) }
        val pending = pendingCommandAfterReady
        pendingCommandAfterReady = null
        if (pending != null && _playbackState.value.activeEngine == PlaybackEngine.YOUTUBE_IFRAME) {
            hostAliveForCurrentTrack = true
            _playerCommands.tryEmit(pending)
        }
    }

    fun onHostStateChanged(ytPlayerState: Int) {
        if (_playbackState.value.activeEngine != PlaybackEngine.YOUTUBE_IFRAME) return
        hostAliveForCurrentTrack = true
        watchdogJob?.cancel()
        // YouTube IFrame Player states: -1 unstarted, 0 ended, 1 playing, 2 paused, 3 buffering, 5 cued
        when (ytPlayerState) {
            1 -> {
                hostRetryCount = 0
                _playbackState.update {
                    it.copy(
                        isPlaying = true,
                        isBuffering = false,
                        errorMessage = null,
                        canOpenExternalFallback = false
                    )
                }
            }
            2 -> {
                if (_playbackState.value.isPlaying && !expectingNativePauseCallback) {
                    recordPauseReason("HOST_PAUSED")
                }
                _playbackState.update { it.copy(isPlaying = false, isBuffering = false) }
            }
            3 -> _playbackState.update { it.copy(isBuffering = true) }
            0 -> {
                pausedByFocus = false
                abandonAudioFocus()
                recordPauseReason("TRACK_ENDED")
                _playbackState.update { it.copy(isPlaying = false, isBuffering = false, currentPositionSeconds = 0f) }
            }
        }
        syncBeatDetector()
    }

    fun onHostTimeUpdate(currentSeconds: Float, durationSeconds: Float) {
        if (_playbackState.value.activeEngine != PlaybackEngine.YOUTUBE_IFRAME) return
        hostAliveForCurrentTrack = true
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
        syncBeatDetector()
    }

    private fun startPlaybackWatchdog(videoId: String, generation: Long) {
        hostAliveForCurrentTrack = false
        watchdogJob?.cancel()
        watchdogJob = scope.launch(Dispatchers.Main.immediate) {
            delay(WATCHDOG_TIMEOUT_MS)
            val current = _playbackState.value
            if (playbackGeneration == generation &&
                !hostAliveForCurrentTrack &&
                current.activeTrack?.videoId == videoId &&
                current.errorMessage == null &&
                !current.isPlaying
            ) {
                when (current.activeEngine) {
                    PlaybackEngine.NATIVE_STREAM -> handleNativePlaybackFailure("Timed out")
                    PlaybackEngine.YOUTUBE_IFRAME -> onHostError(-1)
                    PlaybackEngine.NONE -> Unit
                }
            }
        }
    }

    fun onHostError(errorCode: Int) {
        val state = _playbackState.value
        if (state.activeEngine != PlaybackEngine.YOUTUBE_IFRAME) return
        val track = state.activeTrack ?: return
        val generation = playbackGeneration
        if (BuildConfig.DEBUG) {
            Log.w(TAG, "YouTube host error $errorCode")
        }

        val retryable = errorCode == 5 || errorCode == 152 || errorCode == 153
        if (retryable && hostRetryCount < 1) {
            hostRetryCount += 1
            _playbackState.update { it.copy(isBuffering = true, errorMessage = null) }
            scope.launch(Dispatchers.Main.immediate) {
                delay(750L)
                val current = _playbackState.value
                if (playbackGeneration == generation &&
                    current.activeEngine == PlaybackEngine.YOUTUBE_IFRAME &&
                    current.activeTrack?.videoId == track.videoId
                ) {
                    startPlaybackWatchdog(track.videoId, generation)
                    dispatchHostCommand(PlayerHostCommand.LoadAndPlay(track.videoId, current.currentPositionSeconds))
                }
            }
            return
        }

        // Automatically fail over to direct audio stream if not tried yet
        if (!nativeFallbackAttempted && ensureNativeBackend() != null) {
            nativeFallbackAttempted = true
            streamLoadJob?.cancel()
            streamLoadJob = scope.launch(Dispatchers.Main.immediate) {
                val stream = runCatching { streamResolver(track.videoId, true) }.getOrNull()
                if (playbackGeneration != generation || _playbackState.value.activeTrack?.videoId != track.videoId) {
                    return@launch
                }
                if (stream != null) {
                    startNativePlayback(track, stream, _playbackState.value.currentPositionSeconds, generation)
                } else {
                    markFatalPlaybackError(userFriendlyHostErrorMessage(errorCode))
                }
            }
            return
        }

        markFatalPlaybackError(userFriendlyHostErrorMessage(errorCode))
    }

    private fun userFriendlyHostErrorMessage(errorCode: Int): String {
        return when (errorCode) {
            -1 -> "Playback timed out. Check your connection or open the link."
            2 -> "This song link is invalid."
            5, 152, 153 -> "In-app player couldn't start this track. Retry or open the link."
            100 -> "This song is no longer available online."
            101, 150 -> "This song cannot be embedded in the app. Open the link to listen."
            else -> "Couldn't play this song right now. Tap play to retry or open the link."
        }
    }

    private fun markFatalPlaybackError(
        message: String,
        pauseReason: String = "STREAM_ERROR"
    ) {
        watchdogJob?.cancel()
        nativePositionPollJob?.cancel()
        expectingNativePauseCallback = true
        pausedByFocus = false
        abandonAudioFocus()
        recordPauseReason(pauseReason)
        _playbackState.update {
            it.copy(
                isPlaying = false,
                isBuffering = false,
                errorMessage = message,
                canOpenExternalFallback = true
            )
        }
        syncBeatDetector()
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

        if (event.action == "queue_add") {
            val item = event.queueItem ?: return
            _listenTogetherState.update { state ->
                if (state.conversationId != null && state.conversationId != event.conversationId) return@update state
                val exists = state.sharedQueue.any { it.id == item.id }
                state.copy(
                    conversationId = event.conversationId,
                    sharedQueue = if (exists) state.sharedQueue else state.sharedQueue + item,
                    lastUpdatedMs = nowMs
                )
            }
            return
        }

        if (event.action == "queue_remove") {
            val removeId = event.queueItemId ?: return
            _listenTogetherState.update { state ->
                state.copy(
                    sharedQueue = state.sharedQueue.filterNot { it.id == removeId },
                    lastUpdatedMs = nowMs
                )
            }
            return
        }

        if (event.action == "queue_sync") {
            val synced = event.sharedQueue ?: return
            _listenTogetherState.update { state ->
                state.copy(
                    conversationId = event.conversationId,
                    sharedQueue = synced,
                    lastUpdatedMs = nowMs
                )
            }
            return
        }

        if (event.action == "queue_advance") {
            val nextTrack = event.track ?: consumeNextSharedQueueItem()?.track ?: return
            _listenTogetherState.update { state ->
                val remaining = event.sharedQueue ?: state.sharedQueue.drop(1)
                state.copy(sharedQueue = remaining, lastUpdatedMs = nowMs)
            }
            if (currentSync.isActive && currentSync.conversationId == event.conversationId) {
                playTrack(
                    track = nextTrack,
                    messageId = event.messageId,
                    conversationId = event.conversationId,
                    isPreviewMode = false,
                    startPositionSeconds = event.positionSeconds,
                    fromSync = true
                )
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
                    pauseInternal(fromSync = true, reason = "SYNC_PAUSE")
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
                if (!currentPlayback.isPlaying && currentPlayback.activeTrack != null) {
                    recordPauseReason("SYNC_PAUSE")
                }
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

    fun enqueueSharedTrack(track: MusicTrack, messageId: String? = null, conversationId: String? = null): MusicQueueItem {
        val convId = conversationId ?: _listenTogetherState.value.conversationId ?: _playbackState.value.conversationId ?: ""
        val item = MusicQueueItem(
            id = "q_${UUID.randomUUID().toString().take(8)}",
            track = track,
            addedByUserId = localUserIdProvider(),
            addedByName = localUserNameProvider().ifBlank { "You" },
            messageId = messageId,
            addedAtMs = clockMsProvider()
        )
        _listenTogetherState.update { state ->
            state.copy(
                conversationId = convId.ifBlank { state.conversationId },
                sharedQueue = state.sharedQueue + item,
                lastUpdatedMs = clockMsProvider()
            )
        }
        syncProtectedCacheTracks()
        if (convId.isNotBlank()) {
            broadcastSyncEvent(
                MusicSyncEvent(
                    senderId = localUserIdProvider(),
                    senderName = localUserNameProvider(),
                    conversationId = convId,
                    action = "queue_add",
                    track = track,
                    messageId = messageId,
                    timestampMs = clockMsProvider(),
                    queueItem = item
                )
            )
        }
        return item
    }

    fun removeSharedQueueTrack(queueItemId: String): Boolean {
        val localUid = localUserIdProvider()
        val currentTarget = _listenTogetherState.value.sharedQueue.firstOrNull { it.id == queueItemId }
            ?: return false
        if (currentTarget.addedByUserId.isNotBlank() &&
            localUid.isNotBlank() &&
            currentTarget.addedByUserId != localUid
        ) {
            return false
        }
        val convId = _listenTogetherState.value.conversationId.orEmpty()
        _listenTogetherState.update { state ->
            state.copy(
                sharedQueue = state.sharedQueue.filterNot { it.id == queueItemId },
                lastUpdatedMs = clockMsProvider()
            )
        }
        syncProtectedCacheTracks()
        if (convId.isNotBlank()) {
            broadcastSyncEvent(
                MusicSyncEvent(
                    senderId = localUid,
                    senderName = localUserNameProvider(),
                    conversationId = convId,
                    action = "queue_remove",
                    timestampMs = clockMsProvider(),
                    queueItemId = queueItemId
                )
            )
        }
        return true
    }

    fun reorderSharedQueue(fromIndex: Int, toIndex: Int) {
        val currentQueue = _listenTogetherState.value.sharedQueue
        if (fromIndex == toIndex || fromIndex !in currentQueue.indices || toIndex !in currentQueue.indices) return
        val mutable = currentQueue.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        val updatedQueue = mutable.toList()
        val convId = _listenTogetherState.value.conversationId.orEmpty()
        _listenTogetherState.update { state ->
            state.copy(
                sharedQueue = updatedQueue,
                lastUpdatedMs = clockMsProvider()
            )
        }
        if (convId.isNotBlank()) {
            broadcastSyncEvent(
                MusicSyncEvent(
                    senderId = localUserIdProvider(),
                    senderName = localUserNameProvider(),
                    conversationId = convId,
                    action = "queue_sync",
                    timestampMs = clockMsProvider(),
                    sharedQueue = updatedQueue
                )
            )
        }
    }

    fun advanceSharedQueue(): MusicQueueItem? {
        val nextItem = consumeNextSharedQueueItem() ?: return null
        val convId = _listenTogetherState.value.conversationId ?: _playbackState.value.conversationId
        playTrack(
            track = nextItem.track,
            messageId = nextItem.messageId,
            conversationId = convId,
            isPreviewMode = false,
            fromSync = false
        )
        if (!convId.isNullOrBlank()) {
            broadcastSyncEvent(
                MusicSyncEvent(
                    senderId = localUserIdProvider(),
                    senderName = localUserNameProvider(),
                    conversationId = convId,
                    action = "queue_advance",
                    track = nextItem.track,
                    messageId = nextItem.messageId,
                    positionSeconds = 0f,
                    timestampMs = clockMsProvider(),
                    sharedQueue = _listenTogetherState.value.sharedQueue
                )
            )
        }
        return nextItem
    }

    private fun consumeNextSharedQueueItem(): MusicQueueItem? {
        var popped: MusicQueueItem? = null
        _listenTogetherState.update { state ->
            if (state.sharedQueue.isEmpty()) state
            else {
                popped = state.sharedQueue.first()
                state.copy(
                    sharedQueue = state.sharedQueue.drop(1),
                    lastUpdatedMs = clockMsProvider()
                )
            }
        }
        syncProtectedCacheTracks()
        return popped
    }

    private fun syncProtectedCacheTracks(activeTrack: MusicTrack? = _playbackState.value.activeTrack) {
        val protected = buildList {
            if (activeTrack != null) add(activeTrack)
            _listenTogetherState.value.sharedQueue.forEach { add(it.track) }
        }
        appContext?.let { MusicCacheManager.getInstance(it) }?.setProtectedTracks(protected)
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
        if (!_playbackState.value.isPlayerReady && command !is PlayerHostCommand.Stop) {
            pendingCommandAfterReady = command
        } else {
            pendingCommandAfterReady = null
            _playerCommands.tryEmit(command)
        }
    }

    private fun ensureNativePositionPolling() {
        if (nativePositionPollJob?.isActive == true) return
        nativePositionPollJob = scope.launch(Dispatchers.Main.immediate) {
            while (isActive) {
                val state = _playbackState.value
                if (state.activeEngine != PlaybackEngine.NATIVE_STREAM || !state.isPlaying || state.activeTrack == null) {
                    break
                }
                val backend = nativeBackend
                if (backend != null) {
                    val pos = backend.currentPositionSeconds()
                    val dur = backend.durationSeconds()
                    _playbackState.update { s ->
                        if (s.activeEngine != PlaybackEngine.NATIVE_STREAM || s.activeTrack == null) s
                        else s.copy(
                            currentPositionSeconds = pos.coerceAtLeast(0f),
                            durationSeconds = dur?.takeIf { it > 0 } ?: s.durationSeconds
                        )
                    }
                    syncBeatDetector()
                }
                delay(500L)
            }
        }
    }

    private fun getOrBuildAudioFocusRequest(): AudioFocusRequest {
        return audioFocusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setWillPauseWhenDucked(false)
            .setAcceptsDelayedFocusGain(true)
            .setOnAudioFocusChangeListener(focusChangeListener)
            .build()
            .also { audioFocusRequest = it }
    }

    private fun requestAudioFocus() {
        if (focusHeld) return
        val am = audioManager ?: return
        runCatching {
            val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                am.requestAudioFocus(getOrBuildAudioFocusRequest())
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(focusChangeListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
            }
            focusHeld = (result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
        }
    }

    private fun abandonAudioFocus() {
        val am = audioManager
        focusHeld = false
        if (am == null) return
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

package co.znxdnd.echotalk.data.media.compat

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Shared ExoPlayer wrapper for editor video and audio preview.
 * Uses hardware decoders first with Media3 decoder fallback enabled, and
 * retries once via [DecodeFallbackPolicy] before surfacing a plain message.
 */
class FallbackMediaPlayer(context: Context) {

    private val appContext = context.applicationContext
    private var _player: ExoPlayer? = null
    private var currentUri: Uri? = null
    private var currentSpeed: Float = 1.0f
    private var currentVolume: Float = 1.0f
    private var currentPositionMs: Long = 0L
    private val coordinatorToken = co.znxdnd.echotalk.media.SingleAudioCoordinator.register(
        co.znxdnd.echotalk.media.SingleAudioCoordinator.AudioOwner.EDITOR_PREVIEW
    ) {
        pause()
    }

    private val _playbackState = MutableStateFlow(DecodeFallbackPolicy.reset())
    val playbackState: StateFlow<DecodePlaybackState> = _playbackState.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(playing: Boolean) {
            _isPlaying.value = playing
        }

        override fun onPlayerError(error: PlaybackException) {
            val savedPos = _player?.currentPosition?.coerceAtLeast(0L) ?: currentPositionMs
            currentPositionMs = savedPos
            val (nextState, action) = DecodeFallbackPolicy.onDecoderError(_playbackState.value)
            _playbackState.value = nextState
            when (action) {
                is DecodeAction.Retry -> {
                    rebuildAndPrepare(enableFallback = action.enableDecoderFallback, startPosMs = savedPos)
                }
                is DecodeAction.Fail -> {
                    _isPlaying.value = false
                }
            }
        }
    }

    val player: ExoPlayer
        get() = _player ?: buildPlayer(enableFallback = true).also { _player = it }

    @OptIn(UnstableApi::class)
    private fun buildPlayer(enableFallback: Boolean): ExoPlayer {
        val renderersFactory = DefaultRenderersFactory(appContext)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF)
            .setEnableDecoderFallback(enableFallback)
        return ExoPlayer.Builder(appContext, renderersFactory)
            .build()
            .apply {
                addListener(listener)
                playbackParameters = PlaybackParameters(currentSpeed)
                volume = currentVolume
            }
    }

    private fun rebuildAndPrepare(enableFallback: Boolean, startPosMs: Long) {
        val uri = currentUri ?: return
        _player?.removeListener(listener)
        _player?.release()
        val rebuilt = buildPlayer(enableFallback = enableFallback)
        _player = rebuilt
        rebuilt.setMediaItem(MediaItem.fromUri(uri))
        rebuilt.seekTo(startPosMs)
        rebuilt.prepare()
        rebuilt.playWhenReady = false
    }

    fun load(uri: Uri, startPosMs: Long = 0L, autoPlay: Boolean = false) {
        if (currentUri == uri && _player != null && !_playbackState.value.isFailed) {
            return
        }
        currentUri = uri
        currentPositionMs = startPosMs
        _playbackState.value = DecodeFallbackPolicy.reset()
        val p = player
        p.setMediaItem(MediaItem.fromUri(uri))
        if (startPosMs > 0L) p.seekTo(startPosMs)
        p.prepare()
        p.playWhenReady = autoPlay
    }

    fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.25f, 4.0f)
        currentSpeed = clamped
        _player?.playbackParameters = PlaybackParameters(clamped)
    }

    fun setVolume(volumePercent: Int) {
        val linear = (volumePercent.coerceIn(0, 200) / 100f).coerceIn(0f, 1f)
        currentVolume = linear
        _player?.volume = linear
    }

    fun play() {
        co.znxdnd.echotalk.media.SingleAudioCoordinator.claim(
            co.znxdnd.echotalk.media.SingleAudioCoordinator.AudioOwner.EDITOR_PREVIEW
        )
        _player?.play()
    }

    fun pause() {
        _player?.pause()
    }

    fun togglePlayPause() {
        val p = _player ?: return
        if (p.isPlaying) {
            p.pause()
        } else {
            co.znxdnd.echotalk.media.SingleAudioCoordinator.claim(
                co.znxdnd.echotalk.media.SingleAudioCoordinator.AudioOwner.EDITOR_PREVIEW
            )
            p.play()
        }
    }

    fun seekTo(ms: Long) {
        currentPositionMs = ms.coerceAtLeast(0L)
        _player?.seekTo(currentPositionMs)
    }

    fun retryFromError() {
        currentUri ?: return
        _playbackState.value = DecodeFallbackPolicy.reset()
        rebuildAndPrepare(enableFallback = true, startPosMs = currentPositionMs)
    }

    fun currentPositionMs(): Long = _player?.currentPosition?.coerceAtLeast(0L) ?: currentPositionMs

    fun durationMs(): Long = _player?.duration?.takeIf { it > 0L } ?: 0L

    fun release() {
        co.znxdnd.echotalk.media.SingleAudioCoordinator.unregister(coordinatorToken)
        _player?.removeListener(listener)
        _player?.release()
        _player = null
        _isPlaying.value = false
    }
}

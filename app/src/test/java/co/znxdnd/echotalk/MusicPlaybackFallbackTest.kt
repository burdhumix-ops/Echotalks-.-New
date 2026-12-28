package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.model.MusicTrack
import co.znxdnd.echotalk.data.remote.ResolvedAudioStream
import co.znxdnd.echotalk.data.remote.YouTubeMusicService
import co.znxdnd.echotalk.media.MusicPlaybackManager
import co.znxdnd.echotalk.media.NativeAudioBackend
import co.znxdnd.echotalk.media.PlaybackEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MusicPlaybackFallbackTest {

    private val testDispatcher = StandardTestDispatcher()
    private val sampleTrack = MusicTrack(
        videoId = "K4DyBUG242c",
        title = "On & On",
        artist = "Cartoon",
        thumbnailUrl = "https://i.ytimg.com/vi/K4DyBUG242c/hqdefault.jpg",
        durationSeconds = 208
    )

    private class FakeNativeBackend(
        private val manager: MusicPlaybackManager,
        var autoReady: Boolean = true
    ) : NativeAudioBackend {
        val loadedStreams = mutableListOf<ResolvedAudioStream>()
        var playCalls = 0
        var pauseCalls = 0
        var seekCalls = mutableListOf<Float>()
        var stopCalls = 0
        var positionSec = 0f
        var durationSec: Int? = 208

        override fun loadAndPlay(stream: ResolvedAudioStream, startPositionSeconds: Float) {
            loadedStreams.add(stream)
            positionSec = startPositionSeconds
            if (autoReady) {
                manager.onHostStateChangedForNativeTestReady(durationSec, true)
            }
        }

        override fun play() {
            playCalls += 1
        }

        override fun pause() {
            pauseCalls += 1
        }

        override fun seekTo(seconds: Float) {
            seekCalls.add(seconds)
            positionSec = seconds
        }

        override fun stop() {
            stopCalls += 1
        }

        override fun currentPositionSeconds(): Float = positionSec

        override fun durationSeconds(): Int? = durationSec

        override fun release() = Unit
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        MusicPlaybackManager.getInstance().resetForTests()
    }

    @After
    fun tearDown() {
        MusicPlaybackManager.getInstance().resetForTests()
        Dispatchers.resetMain()
    }

    @Test
    fun `parseInnerTubePlayerResponse prefers direct mp4 audio over webm and extracts expiry`() {
        val now = 1_700_000_000L
        val raw = """
            {
              "playabilityStatus": { "status": "OK" },
              "videoDetails": { "lengthSeconds": "208" },
              "streamingData": {
                "adaptiveFormats": [
                  {
                    "itag": 251,
                    "mimeType": "audio/webm; codecs=\"opus\"",
                    "bitrate": 160000,
                    "url": "https://rr1---sn.googlevideo.com/videoplayback?expire=1700021600&itag=251"
                  },
                  {
                    "itag": 140,
                    "mimeType": "audio/mp4; codecs=\"mp4a.40.2\"",
                    "bitrate": 128000,
                    "url": "https://rr1---sn.googlevideo.com/videoplayback?expire=1700021600&itag=140"
                  },
                  {
                    "itag": 141,
                    "mimeType": "audio/mp4; codecs=\"mp4a.40.2\"",
                    "bitrate": 256000,
                    "signatureCipher": "s=encrypted"
                  }
                ]
              }
            }
        """.trimIndent()

        val stream = YouTubeMusicService.parseInnerTubePlayerResponse(
            rawJson = raw,
            videoId = "K4DyBUG242c",
            userAgent = "TestAgent/1.0",
            sourceClient = "ANDROID_VR",
            nowEpochSeconds = now
        )

        assertNotNull(stream)
        assertEquals("https://rr1---sn.googlevideo.com/videoplayback?expire=1700021600&itag=140", stream?.url)
        assertFalse(stream?.isHls ?: true)
        assertEquals(208, stream?.durationSeconds)
        assertEquals(1_700_021_600L, stream?.expiresAtEpochSeconds)
        assertFalse(stream!!.isExpired(now + 1000L))
        assertTrue(stream.isExpired(1_700_021_500L))
    }

    @Test
    fun `parseInnerTubePlayerResponse falls back to HLS for livestreams and rejects unplayable`() {
        val liveRaw = """
            {
              "playabilityStatus": { "status": "OK" },
              "streamingData": {
                "hlsManifestUrl": "https://manifest.googlevideo.com/api/manifest/hls_variant/index.m3u8"
              }
            }
        """.trimIndent()
        val liveStream = YouTubeMusicService.parseInnerTubePlayerResponse(
            rawJson = liveRaw,
            videoId = "jfKfPfyJRdk",
            userAgent = "IosAgent/1.0",
            sourceClient = "IOS",
            nowEpochSeconds = 1_700_000_000L
        )
        assertNotNull(liveStream)
        assertTrue(liveStream?.isHls == true)

        val blockedRaw = """
            {
              "playabilityStatus": { "status": "LOGIN_REQUIRED", "reason": "Sign in" }
            }
        """.trimIndent()
        val blocked = YouTubeMusicService.parseInnerTubePlayerResponse(
            rawJson = blockedRaw,
            videoId = "abcdefghijk",
            userAgent = "TestAgent/1.0",
            sourceClient = "ANDROID_VR"
        )
        assertNull(blocked)
    }

    @Test
    fun `dual engine falls back from YouTube IFrame error 150 to native stream and avoids fatal error`() = runTest(testDispatcher) {
        val manager = MusicPlaybackManager.getInstance()
        val fakeBackend = FakeNativeBackend(manager, autoReady = true)
        var callCount = 0

        try {
            manager.configureForTests(
                resolver = { videoId, forceRefresh ->
                    callCount += 1
                    if (!forceRefresh) {
                        null
                    } else {
                        ResolvedAudioStream(
                            videoId = videoId,
                            url = "https://rr2---sn.googlevideo.com/videoplayback?itag=140",
                            mimeType = "audio/mp4",
                            userAgent = "AndroidVR/1.0",
                            expiresAtEpochSeconds = (System.currentTimeMillis() / 1000L) + 3600L
                        )
                    }
                },
                backend = fakeBackend,
                isHostAvailable = true
            )

            manager.playTrack(sampleTrack, isPreviewMode = true)
            runCurrent()

            assertEquals(PlaybackEngine.YOUTUBE_IFRAME, manager.playbackState.value.activeEngine)
            assertNull(manager.playbackState.value.errorMessage)

            manager.onHostError(150)
            runCurrent()

            assertEquals(PlaybackEngine.NATIVE_STREAM, manager.playbackState.value.activeEngine)
            assertEquals(1, fakeBackend.loadedStreams.size)
            assertEquals(2, callCount)
            assertTrue(manager.playbackState.value.isPlaying)
            assertNull(manager.playbackState.value.errorMessage)
        } finally {
            manager.stop(clearTrack = true)
            runCurrent()
        }
    }

    @Test
    fun `when both engines fail surfaces actionable error with external fallback flag`() = runTest(testDispatcher) {
        val manager = MusicPlaybackManager.getInstance()
        val fakeBackend = FakeNativeBackend(manager)

        try {
            manager.configureForTests(
                resolver = { _, _ -> null },
                backend = fakeBackend,
                isHostAvailable = true
            )

            manager.playTrack(sampleTrack, isPreviewMode = false, conversationId = "conv_1")
            runCurrent()
            assertEquals(PlaybackEngine.YOUTUBE_IFRAME, manager.playbackState.value.activeEngine)

            manager.onHostError(150)
            runCurrent()

            val state = manager.playbackState.value
            assertFalse(state.isPlaying)
            assertFalse(state.isBuffering)
            assertTrue(state.canOpenExternalFallback)
            assertTrue(
                "Expected actionable fallback error message, got: ${state.errorMessage}",
                state.errorMessage?.contains("open the link", ignoreCase = true) == true ||
                    state.errorMessage?.contains("cannot be embedded", ignoreCase = true) == true
            )
        } finally {
            manager.stop(clearTrack = true)
            runCurrent()
        }
    }

    @Test
    fun `stale YouTube host error does not interrupt active native stream playback`() = runTest(testDispatcher) {
        val manager = MusicPlaybackManager.getInstance()
        val fakeBackend = FakeNativeBackend(manager, autoReady = true)

        try {
            manager.configureForTests(
                resolver = { videoId, _ ->
                    ResolvedAudioStream(
                        videoId = videoId,
                        url = "https://rr3---sn.googlevideo.com/videoplayback?itag=140",
                        mimeType = "audio/mp4",
                        userAgent = "AndroidVR/1.0",
                        expiresAtEpochSeconds = (System.currentTimeMillis() / 1000L) + 3600L
                    )
                },
                backend = fakeBackend,
                isHostAvailable = true
            )

            manager.playTrack(sampleTrack, isPreviewMode = true)
            runCurrent()

            assertEquals(PlaybackEngine.NATIVE_STREAM, manager.playbackState.value.activeEngine)
            manager.onHostError(153)
            runCurrent()

            assertEquals(PlaybackEngine.NATIVE_STREAM, manager.playbackState.value.activeEngine)
            assertNull(manager.playbackState.value.errorMessage)
        } finally {
            manager.stop(clearTrack = true)
            runCurrent()
        }
    }

    @Test
    fun `stalled native stream watchdog automatically fails over to YouTube IFrame`() = runTest(testDispatcher) {
        val manager = MusicPlaybackManager.getInstance()
        val fakeBackend = FakeNativeBackend(manager, autoReady = false)

        try {
            manager.configureForTests(
                resolver = { videoId, forceRefresh ->
                    if (!forceRefresh) {
                        ResolvedAudioStream(
                            videoId = videoId,
                            url = "https://rr4---sn.googlevideo.com/videoplayback?itag=140",
                            mimeType = "audio/mp4",
                            userAgent = "AndroidVR/1.0",
                            expiresAtEpochSeconds = (System.currentTimeMillis() / 1000L) + 3600L
                        )
                    } else {
                        null
                    }
                },
                backend = fakeBackend,
                isHostAvailable = true
            )

            manager.playTrack(sampleTrack, isPreviewMode = true)
            runCurrent()
            assertEquals(PlaybackEngine.NATIVE_STREAM, manager.playbackState.value.activeEngine)

            advanceTimeBy(10_500L)
            runCurrent()

            assertEquals(PlaybackEngine.YOUTUBE_IFRAME, manager.playbackState.value.activeEngine)
        } finally {
            manager.stop(clearTrack = true)
            runCurrent()
        }
    }

    @Test
    fun `computeTargetSeekOnSync compensates network latency beyond drift threshold`() {
        val target = MusicPlaybackManager.computeTargetSeekOnSync(
            localPositionSeconds = 10f,
            remotePositionSeconds = 15f,
            elapsedSinceEventMs = 2000L,
            isRemotePlaying = true
        )
        assertEquals(17f, target!!, 0.01f)

        val withinTolerance = MusicPlaybackManager.computeTargetSeekOnSync(
            localPositionSeconds = 15.5f,
            remotePositionSeconds = 15f,
            elapsedSinceEventMs = 1000L,
            isRemotePlaying = true
        )
        assertNull(withinTolerance)
    }
}

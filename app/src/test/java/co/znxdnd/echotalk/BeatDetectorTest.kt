package co.znxdnd.echotalk

import co.znxdnd.echotalk.companion.audio.CompanionBeatDetector
import co.znxdnd.echotalk.media.PlaybackEngine
import kotlin.math.PI
import kotlin.math.sin
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class BeatDetectorTest {

    private lateinit var detector: CompanionBeatDetector

    @Before
    fun setUp() {
        detector = CompanionBeatDetector.getInstance()
        detector.reset()
    }

    @After
    fun tearDown() {
        detector.reset()
    }

    @Test
    fun `detects 120 bpm PCM kick pulses and 4-band RMS energy without microphone`() {
        detector.updatePlaybackState(
            isPlaying = true,
            engine = PlaybackEngine.NATIVE_STREAM,
            positionSeconds = 0f,
            trackId = "track_120"
        )

        val sr = 16000
        val chunkFrames = 320 // 20ms chunks
        val buf = ShortArray(chunkFrames)
        var timeMs = 1_000L

        // Feed 4 seconds of 120 BPM kicks (beat every 500ms) + treble hi-hat harmonics
        for (tick in 0 until 200) {
            val beatLocalMs = tick * 20 % 500
            val isKick = beatLocalMs < 80
            val isHat = (tick * 20 % 250) < 35
            for (s in 0 until chunkFrames) {
                val tSec = (tick * chunkFrames + s) / sr.toFloat()
                val bass = if (isKick) sin(2f * PI.toFloat() * 72f * tSec) * 24000f else 0f
                val hat = if (isHat) sin(2f * PI.toFloat() * 5200f * tSec) * 7500f else 0f
                val quietNoise = sin(2f * PI.toFloat() * 320f * tSec) * 600f
                buf[s] = (bass + hat + quietNoise).toInt().coerceIn(-32767, 32767).toShort()
            }
            detector.feedPcmSamples(buf, chunkFrames, sr, 1, timeMs)
            timeMs += 20L
        }

        val snap = detector.snapshot.value
        assertTrue(snap.isMusicPlaying)
        assertTrue("Expected detected beats >= 4, got ${snap.beatCount}", snap.beatCount >= 4)
        assertTrue("Expected 120 BPM estimate near [105..135], got ${snap.bpm}", snap.bpm in 105f..135f)
        assertTrue("Expected non-zero bass & treble RMS bands", snap.bassEnergy > 0.05f && snap.trebleEnergy > 0.02f)
        assertTrue("Expected PCM tap mode active", snap.usingPcmTap)
    }

    @Test
    fun `adapts BPM tracking when tempo shifts to 140 bpm`() {
        detector.updatePlaybackState(true, PlaybackEngine.NATIVE_STREAM, 0f, "track_140")
        val sr = 16000
        val chunk = 320
        val buf = ShortArray(chunk)
        var timeMs = 5_000L

        // 140 BPM -> ~428ms IBI
        for (tick in 0 until 220) {
            val beatLocalMs = (tick * 20) % 428
            val isKick = beatLocalMs < 70
            for (s in 0 until chunk) {
                val tSec = (tick * chunk + s) / sr.toFloat()
                val bass = if (isKick) sin(2f * PI.toFloat() * 75f * tSec) * 26000f else sin(2f * PI.toFloat() * 200f * tSec) * 500f
                buf[s] = bass.toInt().coerceIn(-32767, 32767).toShort()
            }
            detector.feedPcmSamples(buf, chunk, sr, 1, timeMs)
            timeMs += 20L
        }

        val snap = detector.snapshot.value
        assertTrue("Expected BPM near 140 [124..156], got ${snap.bpm}", snap.bpm in 124f..156f)
    }

    @Test
    fun `tracks continuous beat phase and energy envelope during youtube iframe playback`() {
        detector.updatePlaybackState(
            isPlaying = true,
            engine = PlaybackEngine.YOUTUBE_IFRAME,
            positionSeconds = 12f,
            trackId = "yt_fallback_track"
        )
        var lastSnap = detector.stepFrame(0.016f, nowMs = 10_000L)
        repeat(40) { idx ->
            lastSnap = detector.stepFrame(0.025f, nowMs = 10_025L + idx * 25L)
        }
        assertTrue(lastSnap.isMusicPlaying)
        assertFalse(lastSnap.usingPcmTap)
        assertTrue(lastSnap.totalBeats > 0.8f)
        assertTrue(lastSnap.overallEnergy > 0.2f)

        detector.updatePlaybackState(false, PlaybackEngine.YOUTUBE_IFRAME, 13f, "yt_fallback_track")
        val paused = detector.snapshot.value
        assertFalse(paused.isMusicPlaying)
        assertEquals(0f, paused.overallEnergy, 0.001f)
    }
}

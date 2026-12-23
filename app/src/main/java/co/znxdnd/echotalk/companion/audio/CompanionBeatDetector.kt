package co.znxdnd.echotalk.companion.audio

import co.znxdnd.echotalk.media.PlaybackEngine
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class BeatDetectionSnapshot(
    val isMusicPlaying: Boolean = false,
    val bpm: Float = 118f,
    val beatPhase: Float = 0f,
    val beatPulse: Float = 0f,
    val totalBeats: Float = 0f,
    val bassEnergy: Float = 0f,
    val lowMidEnergy: Float = 0f,
    val highMidEnergy: Float = 0f,
    val trebleEnergy: Float = 0f,
    val overallEnergy: Float = 0f,
    val beatCount: Int = 0,
    val usingPcmTap: Boolean = false
)

/**
 * Zero-microphone real-time audio beat, BPM, and 4-band energy detector.
 * Taps post-decode PCM buffers from ExoPlayer AudioSink, or tracks WebView IFrame clock.
 */
class CompanionBeatDetector {

    companion object {
        private const val HISTORY_SIZE = 43
        private const val IBI_WINDOW_SIZE = 8
        private const val MIN_BPM = 60f
        private const val MAX_BPM = 190f
        private const val MIN_BEAT_INTERVAL_MS = 250f
        private const val MAX_BEAT_INTERVAL_MS = 1050f

        @Volatile
        private var instance: CompanionBeatDetector? = null

        fun getInstance(): CompanionBeatDetector =
            instance ?: synchronized(this) { instance ?: CompanionBeatDetector().also { instance = it } }
    }

    private val _snapshot = MutableStateFlow(BeatDetectionSnapshot())
    val snapshot: StateFlow<BeatDetectionSnapshot> = _snapshot.asStateFlow()
    internal val pcmAudioProcessor: androidx.media3.common.audio.AudioProcessor by lazy { CompanionPcmBeatAudioProcessor(this) }

    private val bassHistory = FloatArray(HISTORY_SIZE)
    private var historyCursor = 0
    private var historyFilled = 0
    private val ibiHistoryMs = FloatArray(IBI_WINDOW_SIZE)
    private val ibiSortScratch = FloatArray(IBI_WINDOW_SIZE)
    private var ibiCursor = 0
    private var ibiFilled = 0

    private var lpBass = 0f; private var lpLowMid = 0f; private var lpHighMid = 0f; private var prevSample = 0f
    private var accSumSq = 0f; private var accBassSq = 0f; private var accLowMidSq = 0f; private var accHighMidSq = 0f; private var accTrebleSq = 0f
    private var accFrames = 0

    @Volatile private var playbackActive = false
    @Volatile private var playbackEngine = PlaybackEngine.NONE
    @Volatile private var playbackPosSec = 0f
    @Volatile private var activeTrackKey = ""
    @Volatile private var lastPcmTapMs = 0L

    private var lastBeatAtMs = -1L; private var estimatedBpm = 118f; private var beatPhase = 0f; private var totalBeats = 0f
    private var beatPulse = 0f; private var beatCount = 0
    private var smoothBass = 0f; private var smoothLowMid = 0f; private var smoothHighMid = 0f; private var smoothTreble = 0f; private var smoothOverall = 0f

    fun updatePlaybackState(isPlaying: Boolean, engine: PlaybackEngine, positionSeconds: Float, trackId: String?) {
        val nextKey = trackId.orEmpty()
        if (nextKey.isNotBlank() && nextKey != activeTrackKey) resetBeatHistory(isPlaying)
        activeTrackKey = nextKey
        playbackActive = isPlaying
        playbackEngine = engine
        if (positionSeconds.isFinite() && positionSeconds >= 0f) playbackPosSec = positionSeconds
        if (!isPlaying) {
            _snapshot.update {
                it.copy(isMusicPlaying = false, beatPulse = 0f, bassEnergy = 0f, lowMidEnergy = 0f, highMidEnergy = 0f, trebleEnergy = 0f, overallEnergy = 0f)
            }
        }
    }

    fun reset() {
        playbackActive = false; playbackEngine = PlaybackEngine.NONE; playbackPosSec = 0f; activeTrackKey = ""; lastPcmTapMs = 0L
        resetBeatHistory(false)
    }

    private fun resetBeatHistory(playing: Boolean) {
        bassHistory.fill(0f); historyCursor = 0; historyFilled = 0
        ibiHistoryMs.fill(0f); ibiCursor = 0; ibiFilled = 0
        lpBass = 0f; lpLowMid = 0f; lpHighMid = 0f; prevSample = 0f
        lastBeatAtMs = -1L; estimatedBpm = 118f; beatPhase = 0f; totalBeats = 0f; beatPulse = 0f; beatCount = 0
        smoothBass = 0f; smoothLowMid = 0f; smoothHighMid = 0f; smoothTreble = 0f; smoothOverall = 0f
        _snapshot.value = BeatDetectionSnapshot(isMusicPlaying = playing)
    }

    private fun accumulateMonoSample(mono: Float, aBass: Float, aLowMid: Float, aHighMid: Float) {
        lpBass += aBass * (mono - lpBass)
        lpLowMid += aLowMid * (mono - lpLowMid)
        lpHighMid += aHighMid * (mono - lpHighMid)
        val lowMidBand = lpLowMid - lpBass
        val highMidBand = lpHighMid - lpLowMid
        val trebleBand = (mono - lpHighMid) * 0.65f + (mono - prevSample) * 0.35f
        prevSample = mono
        accSumSq += mono * mono
        accBassSq += lpBass * lpBass
        accLowMidSq += lowMidBand * lowMidBand
        accHighMidSq += highMidBand * highMidBand
        accTrebleSq += trebleBand * trebleBand
        accFrames++
    }

    private fun clearAccumulators() {
        accSumSq = 0f; accBassSq = 0f; accLowMidSq = 0f; accHighMidSq = 0f; accTrebleSq = 0f; accFrames = 0
    }

    private fun smoothBandEnvelope(previous: Float, sample: Float, attack: Float, release: Float): Float =
        if (sample >= previous) previous * (1f - attack) + sample * attack
        else previous * release + sample * (1f - release)

    fun feedPcm16Buffer(buffer: ByteBuffer, sampleRateHz: Int, channelCount: Int, nowMs: Long = System.currentTimeMillis()) {
        val ch = channelCount.coerceAtLeast(1)
        val sr = sampleRateHz.coerceIn(8000, 192000).toFloat()
        val end = buffer.limit()
        val byteStep = 2 * ch
        var idx = buffer.position()
        if (end - idx < byteStep) return
        val aBass = (2f * PI.toFloat() * 140f / sr).coerceIn(0.004f, 0.25f)
        val aLowMid = (2f * PI.toFloat() * 520f / sr).coerceIn(0.02f, 0.48f)
        val aHighMid = (2f * PI.toFloat() * 2400f / sr).coerceIn(0.10f, 0.78f)
        clearAccumulators()
        while (idx + byteStep <= end) {
            var mono = 0f
            for (c in 0 until ch) {
                val p = idx + c * 2
                mono += (((buffer.get(p + 1).toInt()) shl 8) or (buffer.get(p).toInt() and 0xFF)).toShort().toInt() / 32768f
            }
            accumulateMonoSample(mono / ch.toFloat(), aBass, aLowMid, aHighMid)
            idx += byteStep
        }
        if (accFrames > 0) flushAccumulators(nowMs)
    }

    fun feedPcmSamples(samples: ShortArray, sampleCount: Int = samples.size, sampleRateHz: Int = 44100, channelCount: Int = 1, nowMs: Long) {
        val ch = channelCount.coerceAtLeast(1)
        val count = sampleCount.coerceIn(0, samples.size)
        if (count < ch) return
        val sr = sampleRateHz.coerceIn(8000, 192000).toFloat()
        val aBass = (2f * PI.toFloat() * 140f / sr).coerceIn(0.004f, 0.25f)
        val aLowMid = (2f * PI.toFloat() * 520f / sr).coerceIn(0.02f, 0.48f)
        val aHighMid = (2f * PI.toFloat() * 2400f / sr).coerceIn(0.10f, 0.78f)
        clearAccumulators()
        var i = 0
        while (i + ch <= count) {
            var mono = 0f
            for (c in 0 until ch) mono += samples[i + c] / 32768f
            accumulateMonoSample(mono / ch.toFloat(), aBass, aLowMid, aHighMid)
            i += ch
        }
        if (accFrames > 0) flushAccumulators(nowMs)
    }

    private fun flushAccumulators(nowMs: Long) {
        val n = accFrames.toFloat()
        lastPcmTapMs = nowMs
        val b = (sqrt(accBassSq / n) * 2.6f).coerceIn(0f, 1f)
        val lm = (sqrt(accLowMidSq / n) * 2.8f).coerceIn(0f, 1f)
        val hm = (sqrt(accHighMidSq / n) * 3.1f).coerceIn(0f, 1f)
        val tr = (sqrt(accTrebleSq / n) * 3.4f).coerceIn(0f, 1f)
        val ov = (sqrt(accSumSq / n) * 2.5f).coerceIn(0f, 1f)

        smoothBass = smoothBandEnvelope(smoothBass, b, attack = 0.65f, release = 0.91f)
        smoothLowMid = smoothBandEnvelope(smoothLowMid, lm, attack = 0.65f, release = 0.90f)
        smoothHighMid = smoothBandEnvelope(smoothHighMid, hm, attack = 0.65f, release = 0.89f)
        smoothTreble = smoothBandEnvelope(smoothTreble, tr, attack = 0.68f, release = 0.90f)
        smoothOverall = smoothBandEnvelope(smoothOverall, ov, attack = 0.65f, release = 0.90f)

        var historySum = 0f
        for (k in 0 until historyFilled) historySum += bassHistory[k]
        val avgBass = if (historyFilled > 0) historySum / historyFilled else 0.04f
        val onsetEnergy = b * 0.72f + lm * 0.28f
        val threshold = avgBass * 1.38f + 0.045f

        bassHistory[historyCursor] = onsetEnergy
        historyCursor = (historyCursor + 1) % HISTORY_SIZE
        if (historyFilled < HISTORY_SIZE) historyFilled++

        val dtSinceBeat = if (lastBeatAtMs >= 0L) (nowMs - lastBeatAtMs).toFloat() else 9999f
        if (historyFilled >= 6 && onsetEnergy > threshold && dtSinceBeat >= MIN_BEAT_INTERVAL_MS) {
            if (lastBeatAtMs >= 0L && dtSinceBeat <= MAX_BEAT_INTERVAL_MS) {
                ibiHistoryMs[ibiCursor] = dtSinceBeat
                ibiCursor = (ibiCursor + 1) % IBI_WINDOW_SIZE
                if (ibiFilled < IBI_WINDOW_SIZE) ibiFilled++
                estimatedBpm = computeMedianBpm()
            }
            lastBeatAtMs = nowMs
            beatCount++
            beatPulse = 1f
            beatPhase = 0f
            totalBeats = floor(totalBeats) + 1f
        }
        publishSnapshot(usingPcm = true)
    }

    private fun computeMedianBpm(): Float {
        if (ibiFilled == 0) return estimatedBpm
        for (i in 0 until ibiFilled) ibiSortScratch[i] = ibiHistoryMs[i]
        for (i in 1 until ibiFilled) {
            val key = ibiSortScratch[i]
            var j = i - 1
            while (j >= 0 && ibiSortScratch[j] > key) {
                ibiSortScratch[j + 1] = ibiSortScratch[j]; j--
            }
            ibiSortScratch[j + 1] = key
        }
        return (60_000f / ibiSortScratch[ibiFilled / 2].coerceIn(MIN_BEAT_INTERVAL_MS, MAX_BEAT_INTERVAL_MS)).coerceIn(MIN_BPM, MAX_BPM)
    }

    fun stepFrame(dtSec: Float, nowMs: Long = System.currentTimeMillis()): BeatDetectionSnapshot {
        val safeDt = dtSec.coerceIn(0.001f, 0.05f)
        val playing = playbackActive
        val pcmRecent = playing && lastPcmTapMs > 0L && (nowMs - lastPcmTapMs) < 900L

        if (playing) {
            val beatsPerSec = (estimatedBpm / 60f).coerceIn(1f, 3.2f)
            val deltaBeats = safeDt * beatsPerSec
            totalBeats += deltaBeats
            beatPhase = (beatPhase + deltaBeats) % 1f
            beatPulse = (beatPulse - safeDt * 3.8f).coerceAtLeast(0f)

            if (!pcmRecent) {
                playbackPosSec += safeDt
                val phi = (playbackPosSec * beatsPerSec) * (2f * PI.toFloat())
                val beatImpact = ((1f - beatPhase) * (1f - beatPhase)).coerceIn(0f, 1f)
                smoothBass = (0.32f + 0.56f * beatImpact).coerceIn(0f, 1f)
                smoothLowMid = (0.34f + 0.44f * abs(sin(phi * 0.5f + 0.4f))).coerceIn(0f, 1f)
                smoothHighMid = (0.28f + 0.48f * abs(sin(phi + 1.1f))).coerceIn(0f, 1f)
                smoothTreble = (0.24f + 0.52f * abs(sin(phi * 2f + 0.8f))).coerceIn(0f, 1f)
                smoothOverall = (smoothBass * 0.4f + smoothLowMid * 0.3f + smoothHighMid * 0.2f + smoothTreble * 0.1f).coerceIn(0.2f, 1f)
                if (beatPhase < deltaBeats * 1.1f) {
                    beatPulse = 0.88f
                    beatCount++
                }
            } else {
                smoothBass = (smoothBass - safeDt * 0.9f).coerceAtLeast(0.15f)
                smoothLowMid = (smoothLowMid - safeDt * 0.9f).coerceAtLeast(0.12f)
                smoothHighMid = (smoothHighMid - safeDt * 0.9f).coerceAtLeast(0.10f)
                smoothTreble = (smoothTreble - safeDt * 1.1f).coerceAtLeast(0.08f)
                smoothOverall = (smoothOverall - safeDt * 0.8f).coerceAtLeast(0.15f)
            }
        } else {
            beatPulse = (beatPulse - safeDt * 4.5f).coerceAtLeast(0f)
            smoothBass = (smoothBass - safeDt * 2.5f).coerceAtLeast(0f)
            smoothLowMid = (smoothLowMid - safeDt * 2.5f).coerceAtLeast(0f)
            smoothHighMid = (smoothHighMid - safeDt * 2.5f).coerceAtLeast(0f)
            smoothTreble = (smoothTreble - safeDt * 2.5f).coerceAtLeast(0f)
            smoothOverall = (smoothOverall - safeDt * 2.5f).coerceAtLeast(0f)
        }
        publishSnapshot(usingPcm = pcmRecent)
        return _snapshot.value
    }

    private fun publishSnapshot(usingPcm: Boolean) {
        _snapshot.value = BeatDetectionSnapshot(
            isMusicPlaying = playbackActive,
            bpm = estimatedBpm,
            beatPhase = beatPhase,
            beatPulse = beatPulse,
            totalBeats = totalBeats,
            bassEnergy = smoothBass,
            lowMidEnergy = smoothLowMid,
            highMidEnergy = smoothHighMid,
            trebleEnergy = smoothTreble,
            overallEnergy = smoothOverall,
            beatCount = beatCount,
            usingPcmTap = usingPcm
        )
    }
}

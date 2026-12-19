package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.stories.StoryQuality
import co.znxdnd.echotalk.data.stories.StoryRules
import co.znxdnd.echotalk.data.stories.VideoInfo
import co.znxdnd.echotalk.data.stories.VideoPlan
import co.znxdnd.echotalk.data.stories.VideoPlanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoPlannerTest {

    private fun makeInfo(
        durationMs: Long = 15_000L,
        width: Int = 1920,
        height: Int = 1080,
        rotationDegrees: Int = 0,
        bitrate: Int = 6_000_000,
        frameRate: Float? = 30f,
        isHdr: Boolean = false,
        hasLocation: Boolean = false,
        sizeBytes: Long = 20L * 1024 * 1024
    ) = VideoInfo(
        durationMs = durationMs,
        width = width,
        height = height,
        rotationDegrees = rotationDegrees,
        bitrate = bitrate,
        frameRate = frameRate,
        isHdr = isHdr,
        hasLocation = hasLocation,
        sizeBytes = sizeBytes
    )

    @Test
    fun `90000 ms is accepted and 90001 ms is rejected`() {
        val ok = VideoPlanner.plan(makeInfo(durationMs = 90_000L), StoryQuality.ORIGINAL, removeLocation = false)
        assertTrue(ok is VideoPlan.KeepOriginal)

        val tooLong = VideoPlanner.plan(makeInfo(durationMs = 90_001L), StoryQuality.ORIGINAL, removeLocation = false)
        assertTrue(tooLong is VideoPlan.Reject)
    }

    @Test
    fun `ORIGINAL without location keeps original with empty note`() {
        val plan = VideoPlanner.plan(makeInfo(hasLocation = false), StoryQuality.ORIGINAL, removeLocation = true)
        assertEquals(VideoPlan.KeepOriginal(""), plan)
    }

    @Test
    fun `ORIGINAL with location and removeLocation true transcodes with null targetShortSide`() {
        val plan = VideoPlanner.plan(makeInfo(hasLocation = true, bitrate = 10_000_000), StoryQuality.ORIGINAL, removeLocation = true)
        assertTrue(plan is VideoPlan.Transcode)
        val t = plan as VideoPlan.Transcode
        assertNull(t.targetShortSide)
        assertEquals(10_000_000, t.bitrate)
    }

    @Test
    fun `HD 1920x1080 landscape at 6 Mbps keeps original with note`() {
        val plan = VideoPlanner.plan(
            makeInfo(width = 1920, height = 1080, bitrate = 6_000_000, hasLocation = false),
            StoryQuality.HD,
            removeLocation = true
        )
        assertTrue(plan is VideoPlan.KeepOriginal)
        assertTrue((plan as VideoPlan.KeepOriginal).note.isNotBlank())
    }

    @Test
    fun `HD 3840x2160 landscape transcodes with targetShortSide 1080`() {
        val plan = VideoPlanner.plan(
            makeInfo(width = 3840, height = 2160, bitrate = 20_000_000),
            StoryQuality.HD,
            removeLocation = false
        )
        assertTrue(plan is VideoPlan.Transcode)
        assertEquals(1080, (plan as VideoPlan.Transcode).targetShortSide)
    }

    @Test
    fun `SD 1080x1920 portrait at 6 Mbps transcodes with targetShortSide 720 and bitrate 3000000`() {
        val plan = VideoPlanner.plan(
            makeInfo(width = 1080, height = 1920, bitrate = 6_000_000),
            StoryQuality.SD,
            removeLocation = false
        )
        assertEquals(VideoPlan.Transcode(targetShortSide = 720, bitrate = 3_000_000), plan)
    }

    @Test
    fun `HDR with HD and no removal keeps original with HDR note`() {
        val plan = VideoPlanner.plan(
            makeInfo(width = 3840, height = 2160, isHdr = true, hasLocation = false),
            StoryQuality.HD,
            removeLocation = true
        )
        assertEquals(VideoPlan.KeepOriginal("HDR videos stay at original quality."), plan)
    }

    @Test
    fun `HDR with HD and location removal on file with location rejects`() {
        val plan = VideoPlanner.plan(
            makeInfo(isHdr = true, hasLocation = true),
            StoryQuality.HD,
            removeLocation = true
        )
        assertTrue(plan is VideoPlan.Reject)
    }

    @Test
    fun `ORIGINAL over 400 MB rejects`() {
        val plan = VideoPlanner.plan(
            makeInfo(sizeBytes = StoryRules.MAX_ORIGINAL_VIDEO_BYTES + 1),
            StoryQuality.ORIGINAL,
            removeLocation = false
        )
        assertTrue(plan is VideoPlan.Reject)
    }
}

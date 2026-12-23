package co.znxdnd.echotalk

import co.znxdnd.echotalk.companion.audio.CompanionBeatDetector
import co.znxdnd.echotalk.companion.controller.LivingCompanionController
import co.znxdnd.echotalk.companion.model.CharacterState
import co.znxdnd.echotalk.media.PlaybackEngine
import kotlin.math.abs
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DanceSyncTest {

    private val testDispatcher = RobolectricTestCleanup.createTestDispatcher()

    @Before
    fun setUp() {
        RobolectricTestCleanup.setUpDeterministicTest(testDispatcher)
        CompanionBeatDetector.getInstance().reset()
    }

    @After
    fun tearDown() {
        CompanionBeatDetector.getInstance().reset()
        RobolectricTestCleanup.tearDownDeterministicTest(testDispatcher)
    }

    @Test
    fun `companion enters DANCING when music plays and returns to IDLE cleanly when paused`() {
        val controller = LivingCompanionController.createForTesting()
        controller.setCompanionEnabled(true)
        controller.setCharacterVisible(true)
        controller.onAppForegrounded()
        controller.recoverToSafeIdle()
        controller.updateViewportMetrics(1080f, 2400f, 124f)

        assertEquals(CharacterState.IDLE, controller.uiState.value.currentState)

        CompanionBeatDetector.getInstance().updatePlaybackState(
            isPlaying = true,
            engine = PlaybackEngine.NATIVE_STREAM,
            positionSeconds = 1.5f,
            trackId = "dance_sync_track"
        )

        repeat(20) {
            controller.stepFrame(0.016f, isMotionReduced = false, isLiteQuality = false)
        }
        val dancingPose = controller.poseState.value
        assertEquals(CharacterState.DANCING, controller.uiState.value.currentState)
        assertTrue("Expected elevated musicCueIntensity while dancing", dancingPose.musicCueIntensity >= 0.8f)

        CompanionBeatDetector.getInstance().updatePlaybackState(
            isPlaying = false,
            engine = PlaybackEngine.NATIVE_STREAM,
            positionSeconds = 2.0f,
            trackId = "dance_sync_track"
        )
        repeat(6) {
            controller.stepFrame(0.016f, isMotionReduced = false, isLiteQuality = false)
        }
        assertNotEquals(CharacterState.DANCING, controller.uiState.value.currentState)
    }

    @Test
    fun `companion stays silent and does not dance when disabled`() {
        val controller = LivingCompanionController.createForTesting()
        controller.setCompanionEnabled(false)
        controller.updateViewportMetrics(1080f, 2400f, 124f)

        CompanionBeatDetector.getInstance().updatePlaybackState(
            isPlaying = true,
            engine = PlaybackEngine.YOUTUBE_IFRAME,
            positionSeconds = 3f,
            trackId = "disabled_track"
        )
        val beforePose = controller.poseState.value
        repeat(10) {
            controller.stepFrame(0.016f, isMotionReduced = false, isLiteQuality = false)
        }
        val afterPose = controller.poseState.value
        assertEquals(beforePose.chestWave0, afterPose.chestWave0, 0.0001f)
        assertTrue(abs(afterPose.rootX - beforePose.rootX) < 0.0001f)
    }
}

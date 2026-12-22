package co.znxdnd.echotalk

import co.znxdnd.echotalk.media.SingleAudioCoordinator
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/**
 * Acceptance test for P4.1: Single audio controller ensures music, ambient,
 * voice notes, and editor previews never overlap.
 */
class MusicSinglePlayerTest {

    @Before
    fun setUp() {
        SingleAudioCoordinator.resetForTests()
    }

    @After
    fun tearDown() {
        SingleAudioCoordinator.resetForTests()
    }

    @Test
    fun claimingMusicPausesAmbientVoiceAndEditorPreviews() {
        var ambientPaused = 0
        var voicePaused = 0
        var editorPaused = 0
        var musicPaused = 0

        SingleAudioCoordinator.register(SingleAudioCoordinator.AudioOwner.AMBIENT) { ambientPaused++ }
        SingleAudioCoordinator.register(SingleAudioCoordinator.AudioOwner.VOICE_NOTE) { voicePaused++ }
        SingleAudioCoordinator.register(SingleAudioCoordinator.AudioOwner.EDITOR_PREVIEW) { editorPaused++ }
        SingleAudioCoordinator.register(SingleAudioCoordinator.AudioOwner.MUSIC) { musicPaused++ }

        SingleAudioCoordinator.claim(SingleAudioCoordinator.AudioOwner.MUSIC)

        assertEquals(1, ambientPaused)
        assertEquals(1, voicePaused)
        assertEquals(1, editorPaused)
        assertEquals(0, musicPaused)
    }

    @Test
    fun claimingVoiceNotePausesMusicAndAmbient() {
        var musicPaused = 0
        var ambientPaused = 0

        SingleAudioCoordinator.register(SingleAudioCoordinator.AudioOwner.MUSIC) { musicPaused++ }
        SingleAudioCoordinator.register(SingleAudioCoordinator.AudioOwner.AMBIENT) { ambientPaused++ }

        SingleAudioCoordinator.claim(SingleAudioCoordinator.AudioOwner.VOICE_NOTE)

        assertEquals(1, musicPaused)
        assertEquals(1, ambientPaused)
    }
}

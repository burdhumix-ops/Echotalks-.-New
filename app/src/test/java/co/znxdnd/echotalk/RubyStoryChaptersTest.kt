package co.znxdnd.echotalk

import co.znxdnd.echotalk.companion.ruby.RubySpec
import co.znxdnd.echotalk.companion.ruby.RubyStory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RubyStoryChaptersTest {
    @Test
    fun `echo hill has six chapters with exact unlock thresholds`() {
        assertEquals("Echo Hill", RubyStory.SETTING_NAME)
        assertEquals(6, RubyStory.chapters.size)
        assertEquals(
            listOf(0, 15, 35, 60, 80, 100),
            RubyStory.chapters.map { it.thresholdPoints }
        )
    }

    @Test
    fun `each chapter has three replayable short scenes with valid actions`() {
        RubyStory.chapters.forEach { chapter ->
            assertEquals(3, chapter.scenes.size)
            chapter.scenes.forEach { scene ->
                assertTrue("Scene ${scene.id} should have <= 5 lines", scene.lines.size in 1..5)
                assertTrue("Scene ${scene.id} action invalid", scene.action in RubySpec.BODY_ACTIONS)
                assertTrue("Scene ${scene.id} earAction invalid", scene.earAction in RubySpec.EAR_ACTIONS)
                assertNotNull(RubyStory.findScene(scene.id))
            }
        }
    }

    @Test
    fun `unlocked chapters progress monotonically with points`() {
        assertEquals(1, RubyStory.unlockedChapters(0).size)
        assertEquals(2, RubyStory.unlockedChapters(15).size)
        assertEquals(3, RubyStory.unlockedChapters(35).size)
        assertEquals(4, RubyStory.unlockedChapters(60).size)
        assertEquals(5, RubyStory.unlockedChapters(80).size)
        assertEquals(6, RubyStory.unlockedChapters(100).size)
    }
}

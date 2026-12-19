package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.stories.StoryVisibility
import co.znxdnd.echotalk.data.stories.VisibilityPlan
import co.znxdnd.echotalk.data.stories.VisibilityStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VisibilityPlanTest {

    @Test
    fun `same visibility produces no steps`() {
        for (v in StoryVisibility.entries) {
            assertTrue(VisibilityPlan.steps(v, v).isEmpty())
        }
    }

    @Test
    fun `only_me to shared enables link before writing visibility`() {
        assertEquals(
            listOf(VisibilityStep.EnableLink, VisibilityStep.WriteVisibility),
            VisibilityPlan.steps(StoryVisibility.ONLY_ME, StoryVisibility.FRIENDS)
        )
        assertEquals(
            listOf(VisibilityStep.EnableLink, VisibilityStep.WriteVisibility),
            VisibilityPlan.steps(StoryVisibility.ONLY_ME, StoryVisibility.PUBLIC)
        )
    }

    @Test
    fun `shared to only_me writes visibility before disabling link`() {
        assertEquals(
            listOf(VisibilityStep.WriteVisibility, VisibilityStep.DisableLink),
            VisibilityPlan.steps(StoryVisibility.FRIENDS, StoryVisibility.ONLY_ME)
        )
        assertEquals(
            listOf(VisibilityStep.WriteVisibility, VisibilityStep.DisableLink),
            VisibilityPlan.steps(StoryVisibility.PUBLIC, StoryVisibility.ONLY_ME)
        )
    }

    @Test
    fun `friends and public swap only writes visibility`() {
        assertEquals(
            listOf(VisibilityStep.WriteVisibility),
            VisibilityPlan.steps(StoryVisibility.FRIENDS, StoryVisibility.PUBLIC)
        )
        assertEquals(
            listOf(VisibilityStep.WriteVisibility),
            VisibilityPlan.steps(StoryVisibility.PUBLIC, StoryVisibility.FRIENDS)
        )
    }
}

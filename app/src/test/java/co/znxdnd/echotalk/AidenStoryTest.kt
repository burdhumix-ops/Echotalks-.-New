package co.znxdnd.echotalk

import co.znxdnd.echotalk.companion.story.AidenStage
import co.znxdnd.echotalk.companion.story.AidenStory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AidenStoryTest {

    private val startMillis = 1_700_000_000_000L

    @Test
    fun day59IsKidAndDay60IsAdult() {
        val day59 = startMillis + 59L * AidenStory.MILLIS_PER_DAY
        val day60 = startMillis + 60L * AidenStory.MILLIS_PER_DAY

        assertEquals(
            AidenStage.KID,
            AidenStory.stageFor(startMillis, day59, grownAlready = false, keepKid = false)
        )
        assertEquals(
            AidenStage.ADULT,
            AidenStory.stageFor(startMillis, day60, grownAlready = false, keepKid = false)
        )
    }

    @Test
    fun keepKidPausesGrowthBeforeItHappens() {
        val day120 = startMillis + 120L * AidenStory.MILLIS_PER_DAY
        assertEquals(
            AidenStage.KID,
            AidenStory.stageFor(startMillis, day120, grownAlready = false, keepKid = true)
        )
    }

    @Test
    fun grownAlreadyAlwaysForcesAdultEvenWhenKeepKidIsOn() {
        val day1 = startMillis + AidenStory.MILLIS_PER_DAY
        assertEquals(
            AidenStage.ADULT,
            AidenStory.stageFor(startMillis, day1, grownAlready = true, keepKid = true)
        )
    }

    @Test
    fun unsetStartTimeStaysKidUntilGrowthRecorded() {
        val day90 = startMillis + 90L * AidenStory.MILLIS_PER_DAY
        assertEquals(
            AidenStage.KID,
            AidenStory.stageFor(0L, day90, grownAlready = false, keepKid = false)
        )
    }

    @Test
    fun growthScenePlaysOnceOnKidToAdultTransitionOnly() {
        assertTrue(
            AidenStory.shouldPlayGrowthScene(AidenStage.KID, AidenStage.ADULT, grownAlready = false)
        )
        assertFalse(
            AidenStory.shouldPlayGrowthScene(AidenStage.KID, AidenStage.ADULT, grownAlready = true)
        )
        assertFalse(
            AidenStory.shouldPlayGrowthScene(AidenStage.ADULT, AidenStage.ADULT, grownAlready = false)
        )
        assertFalse(
            AidenStory.shouldPlayGrowthScene(AidenStage.KID, AidenStage.KID, grownAlready = false)
        )
    }
}

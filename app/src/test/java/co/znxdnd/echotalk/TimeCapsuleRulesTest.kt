package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.experience.ExperienceFeatureRules
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class TimeCapsuleRulesTest {

    private val now = 1_760_000_000_000L
    private val dayMs = 86_400_000L

    @Test
    fun validCapsulePasses() {
        val err = ExperienceFeatureRules.validateTimeCapsule(
            subject = "Next year",
            body = "Hope this day feels gentle.",
            openAtEpochMs = now + 7 * dayMs,
            nowEpochMs = now,
            waitingCount = 0
        )
        assertNull(err)
    }

    @Test
    fun lessThanOneDayRefused() {
        val err = ExperienceFeatureRules.validateTimeCapsule(
            subject = "Too soon",
            body = "Hello",
            openAtEpochMs = now + dayMs - 1000L,
            nowEpochMs = now,
            waitingCount = 0
        )
        assertNotNull(err)
    }

    @Test
    fun moreThanTenYearsRefused() {
        val err = ExperienceFeatureRules.validateTimeCapsule(
            subject = "Too far",
            body = "Hello",
            openAtEpochMs = now + 3700L * dayMs,
            nowEpochMs = now,
            waitingCount = 0
        )
        assertNotNull(err)
    }

    @Test
    fun bodyOver4000CharsRefused() {
        val err = ExperienceFeatureRules.validateTimeCapsule(
            subject = "Long note",
            body = "a".repeat(4001),
            openAtEpochMs = now + 3 * dayMs,
            nowEpochMs = now,
            waitingCount = 0
        )
        assertNotNull(err)
    }

    @Test
    fun waitingLimit20Enforced() {
        val err = ExperienceFeatureRules.validateTimeCapsule(
            subject = "Cap",
            body = "Hello",
            openAtEpochMs = now + 3 * dayMs,
            nowEpochMs = now,
            waitingCount = 20
        )
        assertNotNull(err)
    }
}

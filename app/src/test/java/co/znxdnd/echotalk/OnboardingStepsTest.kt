package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.components.part2.OnboardingProgressState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class OnboardingStepsTest {
    @Test
    fun onboardingCanAlwaysBeSkippedOrFinishedLaterAndNeverBlocksApp() {
        var state = OnboardingProgressState(stepCount = 4, current = 0)
        assertFalse(state.canEnterApp)
        state = state.next()
        assertEquals(1, state.current)
        state = state.back()
        assertEquals(0, state.current)

        assertTrue(state.skipForNow().canEnterApp)
        assertTrue(state.finishLater().canEnterApp)
        assertTrue(OnboardingProgressState(stepCount = 4, current = 3).canEnterApp)

        val src = (File("src/main/java/co/znxdnd/echotalk/ui/components/part2/Part2AuthOnboarding.kt")
            .takeIf { it.exists() } ?: File("app/src/main/java/co/znxdnd/echotalk/ui/components/part2/Part2AuthOnboarding.kt"))
            .readText()
        assertTrue(src.contains("Skip for now"))
        assertTrue(src.contains("Finish later"))
    }
}

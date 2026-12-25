package co.znxdnd.echotalk

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import co.znxdnd.echotalk.premium.PremiumHero
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PremiumHeroTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun rendersSingleTurnRingWithoutLooping() {
        rule.setContent {
            MaterialTheme {
                PremiumHero()
            }
        }
        rule.mainClock.advanceTimeBy(1_500L)
        rule.onNodeWithTag("premium_hero_ring").assertIsDisplayed()
    }
}

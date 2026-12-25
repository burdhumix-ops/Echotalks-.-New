package co.znxdnd.echotalk

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import co.znxdnd.echotalk.premium.PlanCard
import co.znxdnd.echotalk.premium.PlanUiModel
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlanCardTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun showsStorePricePeriodAndSavingsAndHandlesSelection() {
        var clicked = false
        val plan = PlanUiModel("yearly", "Yearly", "$29.99", "Per year", "Save 17%", true)
        rule.setContent {
            MaterialTheme {
                PlanCard(plan = plan, selected = false, onSelect = { clicked = true })
            }
        }
        rule.onNodeWithText("$29.99").assertIsDisplayed()
        rule.onNodeWithText("Per year").assertIsDisplayed()
        rule.onNodeWithText("Save 17%").assertIsDisplayed()
        rule.onNodeWithTag("plan_card_yearly").performClick()
        assertTrue(clicked)
    }
}

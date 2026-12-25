package co.znxdnd.echotalk

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import co.znxdnd.echotalk.premium.Entitlements
import co.znxdnd.echotalk.premium.PremiumPage
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PremiumSheetCloseTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun rendersSingleCloseButtonThatWorksEvenWhenBusy() {
        var closed = false
        rule.setContent {
            MaterialTheme {
                PremiumPage(
                    entitlements = Entitlements.FREE,
                    plans = emptyList(),
                    selectedPlanId = null,
                    statusMessage = "Checking your purchase…",
                    isBusy = true,
                    onSelectPlan = {},
                    onSubscribe = {},
                    onRestore = {},
                    onManageSubscription = {},
                    onClose = { closed = true }
                )
            }
        }
        rule.onAllNodesWithTag("premium_close_button").assertCountEquals(1)
        rule.onNodeWithTag("premium_close_button").performClick()
        assertTrue(closed)
    }
}

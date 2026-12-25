package co.znxdnd.echotalk

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import co.znxdnd.echotalk.premium.Entitlements
import co.znxdnd.echotalk.premium.PlanUiModel
import co.znxdnd.echotalk.premium.PremiumPage
import co.znxdnd.echotalk.premium.PremiumProducts
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

import androidx.compose.ui.test.performScrollTo

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class RestoreButtonTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun restoreAndManageSubscriptionAreAlwaysVisible() {
        rule.setContent {
            MaterialTheme {
                PremiumPage(
                    entitlements = Entitlements.FREE,
                    plans = listOf(PlanUiModel(PremiumProducts.MONTHLY, "Monthly", "$2.99", "Per month")),
                    selectedPlanId = PremiumProducts.MONTHLY,
                    statusMessage = null,
                    isBusy = false,
                    onSelectPlan = {},
                    onSubscribe = {},
                    onRestore = {},
                    onManageSubscription = {},
                    onClose = {}
                )
            }
        }
        rule.onNodeWithTag("premium_restore_button").performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("premium_manage_button").assertIsDisplayed()
    }
}

package co.znxdnd.echotalk

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import co.znxdnd.echotalk.premium.AiQuotaDto
import co.znxdnd.echotalk.translation.TranslationQuotaBar
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TranslationQuotaUiTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun displaysRemainingDailyAiTranslations() {
        rule.setContent {
            MaterialTheme {
                TranslationQuotaBar(quota = AiQuotaDto(cap = 5, used = 2))
            }
        }
        rule.onNodeWithText("3 left of 5").assertIsDisplayed()
    }
}

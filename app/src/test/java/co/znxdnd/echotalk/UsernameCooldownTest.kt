package co.znxdnd.echotalk

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import co.znxdnd.echotalk.ui.screens.profile.ProfileFieldLimits
import co.znxdnd.echotalk.ui.screens.profile.UsernameEditField
import co.znxdnd.echotalk.ui.screens.profile.UsernameRules
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UsernameCooldownTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun fourteenDayCooldownDisablesChangeUntilElapsed() {
        val nowMs = Instant.parse("2026-06-15T12:00:00Z").toEpochMilli()
        val threeDaysAgoIso = Instant.ofEpochMilli(nowMs - TimeUnit.DAYS.toMillis(3)).toString()
        val fifteenDaysAgoIso = Instant.ofEpochMilli(nowMs - TimeUnit.DAYS.toMillis(15)).toString()

        assertEquals(11, UsernameRules.cooldownDaysRemaining(threeDaysAgoIso, nowMs))
        assertFalse(UsernameRules.canChangeNow(threeDaysAgoIso, nowMs))
        assertEquals(0, UsernameRules.cooldownDaysRemaining(fifteenDaysAgoIso, nowMs))
        assertTrue(UsernameRules.canChangeNow(fifteenDaysAgoIso, nowMs))
        assertEquals("You can change your username once every 14 days.", ProfileFieldLimits.USERNAME_RULE_COPY)
    }

    @Test
    fun usernameInputIsDisabledWhileInCooldownWindow() {
        val recentIso = Instant.now().minusSeconds(60L * 60L * 24L * 2L).toString()
        composeTestRule.setContent {
            EchoTalkTheme {
                UsernameEditField(
                    currentUsername = "maya",
                    value = "maya",
                    onValueChange = {},
                    usernameChangedAtIso = recentIso,
                    availabilityChecker = { Result.success(true) }
                )
            }
        }
        composeTestRule.onNodeWithTag("edit_profile_username_input").assertIsNotEnabled()
    }
}

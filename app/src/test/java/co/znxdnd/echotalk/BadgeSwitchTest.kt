package co.znxdnd.echotalk

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import co.znxdnd.echotalk.ui.screens.settings.SettingsPrivacyPage
import co.znxdnd.echotalk.data.local.EchoSettings
import co.znxdnd.echotalk.data.repository.AppTheme
import co.znxdnd.echotalk.ui.theme.ThemeManager
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performScrollToNode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class BadgeSwitchTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun premiumBadgeSwitchDefaultsOnAndEmitsUpdates() {
        var lastValue: Boolean? = null
        rule.setContent {
            MaterialTheme {
                SettingsPrivacyPage(
                    settings = EchoSettings(),
                    personalizationEnabled = true,
                    isPinLockEnabled = false,
                    lockOnBackground = false,
                    semanticColors = ThemeManager.getSemanticColors(AppTheme.OBSIDIAN),
                    onUpdateGhostMode = {},
                    onUpdateProfileVisibility = {},
                    onUpdateOnlineStatus = {},
                    onUpdateReadReceipts = {},
                    onUpdateTypingIndicators = {},
                    onUpdateDmPermissions = {},
                    onTogglePersonalization = {},
                    onClearPersonalizationData = {},
                    onOpenPinSetup = {},
                    onToggleLockOnBackground = {},
                    onLockNow = {},
                    onOpenBlockedUsers = {},
                    onOpenReportUser = {},
                    onOpenSafetyCenter = {},
                    onOpenPrivacyData = {},
                    onUpdatePremiumBadgeVisible = { lastValue = it }
                )
            }
        }
        rule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("settings_premium_badge_switch"))
        rule.onNodeWithTag("settings_premium_badge_switch").assertIsOn()
        rule.onNodeWithTag("settings_premium_badge_switch").performClick()
        rule.onNodeWithTag("settings_premium_badge_switch").assertIsOff()
        assertEquals(false, lastValue)
    }
}

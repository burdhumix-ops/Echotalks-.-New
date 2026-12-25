package co.znxdnd.echotalk

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import co.znxdnd.echotalk.navigation.custom.NavIconCatalog
import co.znxdnd.echotalk.navigation.custom.NavItemEditorRow
import co.znxdnd.echotalk.navigation.custom.NavItemPref
import co.znxdnd.echotalk.navigation.custom.NavLayoutPref
import co.znxdnd.echotalk.navigation.custom.NavRules
import co.znxdnd.echotalk.ui.components.NavTab
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NavSettingsAlwaysVisibleTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun settingsRuleAlwaysKeepsSettingsVisible() {
        val layout = NavLayoutPref(
            items = listOf(
                NavItemPref("profile", visible = true),
                NavItemPref("dms", visible = true),
                NavItemPref("discover", visible = true),
                NavItemPref(NavRules.SETTINGS_ID, visible = true)
            )
        )
        val after = NavRules.setVisible(layout, NavRules.SETTINGS_ID, false)
        assertTrue(after.items.first { it.id == NavRules.SETTINGS_ID }.visible)
    }

    @Test
    fun settingsRowDisablesVisibilitySwitchInEditor() {
        val spec = NavIconCatalog.specs(NavTab.allTabs).getValue(NavRules.SETTINGS_ID)
        rule.setContent {
            MaterialTheme {
                NavItemEditorRow(
                    index = 0,
                    count = 2,
                    item = NavItemPref(NavRules.SETTINGS_ID, visible = true),
                    spec = spec,
                    onVisibleChange = {},
                    onIconChange = {},
                    onMoveUp = {},
                    onMoveDown = {},
                    onDragStep = {}
                )
            }
        }
        rule.onNodeWithTag("nav_visible_switch_settings").assertIsOn().assertIsNotEnabled()
    }
}

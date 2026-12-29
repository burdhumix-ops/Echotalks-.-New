package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.components.DoubleTapScrollDetector
import co.znxdnd.echotalk.ui.components.KeyboardNavBarController
import co.znxdnd.echotalk.ui.components.NavBarScreenMemory
import co.znxdnd.echotalk.ui.components.NavBarVisibility
import co.znxdnd.echotalk.ui.components.hasHiddenTabUnread
import co.znxdnd.echotalk.ui.components.performNavToggleHaptic
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SuggestionTest {

    @Test
    fun unreadDotShowsOnlyWhenHiddenTabHasUnreadItems() {
        assertFalse(hasHiddenTabUnread("dms", mapOf("dms" to 5, "discover" to 0)))
        assertTrue(hasHiddenTabUnread("discover", mapOf("dms" to 3, "discover" to 0)))
        assertFalse(hasHiddenTabUnread("discover", mapOf("dms" to 0, "discover" to 0)))
    }

    @Test
    fun doubleTapActiveTabTriggersScrollToTop() {
        var now = 1_000L
        val detector = DoubleTapScrollDetector(windowMs = 350L, clockMs = { now })

        assertFalse(detector.registerTap("discover", isAlreadyActive = false))
        now += 100L
        assertTrue(detector.registerTap("discover", isAlreadyActive = true))
        now += 500L
        assertFalse(detector.registerTap("discover", isAlreadyActive = true))
    }

    @Test
    fun screenMemoryRemembersVisibilityPerScreen() {
        val memory = NavBarScreenMemory()
        val visibility = NavBarVisibility()

        memory.record("discover", false)
        memory.record("dms", true)

        memory.switchScreen("discover", visibility)
        assertFalse(visibility.isVisible)

        memory.switchScreen("dms", visibility)
        assertTrue(visibility.isVisible)
    }

    @Test
    fun hapticTickRespectsSettingAndNullView() {
        assertFalse(performNavToggleHaptic(view = null, hapticsEnabled = true))
        assertFalse(performNavToggleHaptic(view = null, hapticsEnabled = false))
    }

    @Test
    fun keyboardHidesBarInChatAndRestoresPriorStateOnClose() {
        val controller = KeyboardNavBarController()
        val visibility = NavBarVisibility(initialVisible = true)

        controller.onKeyboardChanged(isKeyboardOpen = true, inChat = true, visibility = visibility)
        assertFalse(visibility.isVisible)

        controller.onKeyboardChanged(isKeyboardOpen = false, inChat = true, visibility = visibility)
        assertTrue(visibility.isVisible)

        // If the bar was already hidden before opening the keyboard, keep it hidden after close.
        visibility.hide()
        controller.onKeyboardChanged(isKeyboardOpen = true, inChat = true, visibility = visibility)
        assertFalse(visibility.isVisible)
        controller.onKeyboardChanged(isKeyboardOpen = false, inChat = true, visibility = visibility)
        assertFalse(visibility.isVisible)
    }
}

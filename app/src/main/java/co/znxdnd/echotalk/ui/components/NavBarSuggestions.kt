package co.znxdnd.echotalk.ui.components

import android.view.View
import androidx.compose.runtime.Stable
import co.znxdnd.echotalk.utils.EchoHaptics

/**
 * The five optional navigation bar ergonomics enhancements:
 * 3.1 Unread dot on reveal handle when a hidden tab has unread items.
 * 3.2 Double-tap on the active tab scrolls the active screen list to the top.
 * 3.3 Per-screen remembered bar visibility while the app process is alive.
 * 3.4 Subtle haptic tick on bar hide/show when user haptics are enabled.
 * 3.5 Hide bar while the IME keyboard is open in chat and restore prior state on close.
 */

/** 3.1: Returns true when any tab that is not currently active has unread items. */
fun hasHiddenTabUnread(
    activeTabId: String,
    unreadByTabId: Map<String, Int>
): Boolean = unreadByTabId.any { (tabId, count) ->
    tabId != activeTabId && count > 0
}

/** 3.2: Detects a double-tap on the currently active navigation tab. */
class DoubleTapScrollDetector(
    private val windowMs: Long = 350L,
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {
    private var lastTabId: String? = null
    private var lastTapMs: Long = 0L

    /** Returns true when this tap completes a double-tap on an already active tab. */
    fun registerTap(tabId: String, isAlreadyActive: Boolean): Boolean {
        if (!isAlreadyActive) {
            lastTabId = tabId
            lastTapMs = clockMs()
            return false
        }
        val now = clockMs()
        val isDouble = lastTabId == tabId && (now - lastTapMs) in 0L..windowMs
        lastTabId = tabId
        lastTapMs = if (isDouble) 0L else now
        return isDouble
    }
}

/** 3.3: Remembers whether the navigation bar was shown or hidden per screen during this session. */
@Stable
class NavBarScreenMemory {
    private val visibilityByScreen = mutableMapOf<String, Boolean>()

    fun record(screenId: String, visible: Boolean) {
        visibilityByScreen[screenId] = visible
    }

    fun recall(screenId: String, defaultVisible: Boolean = true): Boolean =
        visibilityByScreen[screenId] ?: defaultVisible

    fun switchScreen(
        nextScreenId: String,
        visibility: NavBarVisibility,
        defaultVisible: Boolean = true
    ) {
        visibility.restore(recall(nextScreenId, defaultVisible))
    }

    fun clear() {
        visibilityByScreen.clear()
    }
}

/** 3.4: Emits a subtle haptic tick when toggling bar visibility if haptics are enabled. */
fun performNavToggleHaptic(view: View?, hapticsEnabled: Boolean): Boolean {
    if (!hapticsEnabled || view == null) return false
    EchoHaptics.tick(view, enabled = true)
    return true
}

/** 3.5: Keeps the bar hidden while the soft keyboard is open in chat, restoring state on close. */
@Stable
class KeyboardNavBarController {
    private var savedBeforeKeyboard: Boolean? = null

    fun onKeyboardChanged(
        isKeyboardOpen: Boolean,
        inChat: Boolean,
        visibility: NavBarVisibility
    ) {
        if (inChat && isKeyboardOpen) {
            if (savedBeforeKeyboard == null) {
                savedBeforeKeyboard = visibility.isVisible
            }
            visibility.hide()
        } else if (!isKeyboardOpen && savedBeforeKeyboard != null) {
            val previous = savedBeforeKeyboard ?: true
            savedBeforeKeyboard = null
            visibility.restore(previous)
        }
    }
}

package co.znxdnd.echotalk.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import co.znxdnd.echotalk.companion.interaction.AnchorRole
import co.znxdnd.echotalk.companion.interaction.InteractionAnchor

/**
 * Dimensions, physics, and timing specifications for the fixed-height expandable bottom bar.
 */
object BottomBarStateSpecs {
    const val SLOT_WIDTH_DP = 56f
    const val INNER_PADDING_DP = 16f
    const val DEFAULT_VISIBLE_COUNT = 3
    const val EXPANDED_VISIBLE_COUNT = 6
    const val DEFAULT_WIDTH_DP = DEFAULT_VISIBLE_COUNT * SLOT_WIDTH_DP + INNER_PADDING_DP // 184 dp
    const val EXPANDED_WIDTH_DP = EXPANDED_VISIBLE_COUNT * SLOT_WIDTH_DP + INNER_PADDING_DP // 352 dp
    const val FIXED_HEIGHT_DP = 56f
    const val CHEVRON_VISUAL_DP = 28f
    const val SCREEN_EDGE_MARGIN_DP = 8f
    const val FLING_VELOCITY_THRESHOLD_DP_PER_SEC = 800f
    const val AUTO_CLOSE_DELAY_MS = 2_500L
    const val REVEAL_ICON_FADE_MS = 120
    const val REVEAL_ICON_STAGGER_MS = 16
    const val REDUCED_MOTION_WIDTH_MS = 120
    const val HIDE_RISE_OFFSET_DP = 12f
    const val UNREAD_DOT_SIZE_DP = 6f

    /** Display order: 3 default (Profile, Chats, Discover), 3 expanded (Rooms, Arcade, EchoBot), 1 scrolled (Settings). */
    val ORDERED_BAR_TABS: List<NavTab> = listOf(
        NavTab.PROFILE,
        NavTab.DMS,
        NavTab.DISCOVER,
        NavTab.ROOMS,
        NavTab.ARCADE,
        NavTab.AI,
        NavTab.SETTINGS
    )

    fun maxExpandedWidthDp(screenWidthDp: Float): Float {
        if (screenWidthDp <= 0f) return EXPANDED_WIDTH_DP
        return minOf(EXPANDED_WIDTH_DP, (screenWidthDp - SCREEN_EDGE_MARGIN_DP).coerceAtLeast(DEFAULT_WIDTH_DP))
    }

    fun defaultWidthDp(screenWidthDp: Float): Float {
        if (screenWidthDp <= 0f) return DEFAULT_WIDTH_DP
        return minOf(DEFAULT_WIDTH_DP, (screenWidthDp - SCREEN_EDGE_MARGIN_DP).coerceAtLeast(0f))
    }

    fun widthForProgress(progress: Float, screenWidthDp: Float): Float {
        val clamped = progress.coerceIn(0f, 1f)
        val minW = defaultWidthDp(screenWidthDp)
        val maxW = maxExpandedWidthDp(screenWidthDp)
        return minW + (maxW - minW) * clamped
    }

    fun openWidthSpring() = spring<Float>(dampingRatio = 0.78f, stiffness = 380f)
    fun closeWidthSpring() = spring<Float>(dampingRatio = 0.85f, stiffness = 420f)
    fun handleEntranceSpring() = spring<Float>(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 380f)

    /** Builds interactive anchors scaled to the active bar width so companion spots track width updates. */
    fun anchorsForWidth(currentWidthDp: Float, chevronVisible: Boolean = true): List<InteractionAnchor> {
        val safeWidth = currentWidthDp.coerceAtLeast(DEFAULT_WIDTH_DP)
        val chevronNormX = ((safeWidth - CHEVRON_VISUAL_DP * 0.5f) / safeWidth).coerceIn(0.80f, 0.96f)
        val base = mutableListOf(
            InteractionAnchor("nav_pull_right", AnchorRole.PULL_HANDLE, normalizedX = 0.94f, normalizedY = 0.3f),
            InteractionAnchor("nav_pull_left", AnchorRole.PULL_HANDLE, normalizedX = 0.06f, normalizedY = 0.3f),
            InteractionAnchor("nav_sit_center", AnchorRole.SIT_SPOT, normalizedX = 0.50f, normalizedY = 0.0f),
            InteractionAnchor("nav_peek_corner", AnchorRole.PEEK_CORNER, normalizedX = 0.86f, normalizedY = 0.0f)
        )
        if (chevronVisible) {
            base += InteractionAnchor("nav_open_chevron", AnchorRole.HANG_EDGE, normalizedX = chevronNormX, normalizedY = 0.5f)
        }
        return base
    }
}

/**
 * Width state machine for the bottom navigation bar.
 * Manages compact (3-tab) vs expanded (6-tab) state, horizontal drag/fling momentum,
 * chevron toggle, and 2.5 s idle auto-close paused while a finger touches the bar.
 */
@Stable
class BottomBarWidthState(
    initialExpanded: Boolean = false,
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {
    var isExpanded: Boolean by mutableStateOf(initialExpanded)
        private set

    var isDragging: Boolean by mutableStateOf(false)
        private set

    var dragProgress: Float by mutableFloatStateOf(if (initialExpanded) 1f else 0f)
        private set

    var isFingerDown: Boolean by mutableStateOf(false)
        private set

    var lastTouchTimeMs: Long by mutableLongStateOf(clockMs())
        private set

    fun open(nowMs: Long = clockMs()) {
        isExpanded = true
        isDragging = false
        dragProgress = 1f
        lastTouchTimeMs = nowMs
    }

    fun close(nowMs: Long = clockMs()) {
        isExpanded = false
        isDragging = false
        dragProgress = 0f
        lastTouchTimeMs = nowMs
    }

    fun toggle(nowMs: Long = clockMs()) {
        if (isExpanded) close(nowMs) else open(nowMs)
    }

    fun recordTouchDown(nowMs: Long = clockMs()) {
        isFingerDown = true
        lastTouchTimeMs = nowMs
    }

    fun recordTouchUp(nowMs: Long = clockMs()) {
        isFingerDown = false
        lastTouchTimeMs = nowMs
    }

    fun recordInteraction(nowMs: Long = clockMs()) {
        lastTouchTimeMs = nowMs
    }

    fun onDragDelta(deltaDp: Float, screenWidthDp: Float, nowMs: Long = clockMs()) {
        val span = (BottomBarStateSpecs.maxExpandedWidthDp(screenWidthDp) - BottomBarStateSpecs.defaultWidthDp(screenWidthDp))
            .coerceAtLeast(1f)
        if (!isDragging) {
            isDragging = true
            dragProgress = if (isExpanded) 1f else 0f
        }
        dragProgress = (dragProgress + (deltaDp / span)).coerceIn(0f, 1f)
        lastTouchTimeMs = nowMs
    }

    /**
     * Resolves drag/fling completion:
     * - Fling right faster than +800 dp/s opens.
     * - Fling left faster than -800 dp/s closes.
     * - Otherwise snaps to the nearest state (0.5 midpoint).
     */
    fun finishDragOrFling(velocityX_DpPerSec: Float, nowMs: Long = clockMs()): Boolean {
        val targetOpen = when {
            velocityX_DpPerSec > BottomBarStateSpecs.FLING_VELOCITY_THRESHOLD_DP_PER_SEC -> true
            velocityX_DpPerSec < -BottomBarStateSpecs.FLING_VELOCITY_THRESHOLD_DP_PER_SEC -> false
            else -> dragProgress >= 0.5f
        }
        isDragging = false
        isExpanded = targetOpen
        dragProgress = if (targetOpen) 1f else 0f
        lastTouchTimeMs = nowMs
        return targetOpen
    }

    fun shouldAutoClose(nowMs: Long = clockMs()): Boolean {
        if (!isExpanded || isFingerDown || isDragging) return false
        return (nowMs - lastTouchTimeMs) >= BottomBarStateSpecs.AUTO_CLOSE_DELAY_MS
    }

    fun remainingAutoCloseMs(nowMs: Long = clockMs()): Long {
        if (!isExpanded || isFingerDown || isDragging) return BottomBarStateSpecs.AUTO_CLOSE_DELAY_MS
        return (BottomBarStateSpecs.AUTO_CLOSE_DELAY_MS - (nowMs - lastTouchTimeMs)).coerceAtLeast(0L)
    }
}

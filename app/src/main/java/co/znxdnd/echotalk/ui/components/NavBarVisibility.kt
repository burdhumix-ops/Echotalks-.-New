package co.znxdnd.echotalk.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.ui.motion.EchoMotion

/** Thresholds and dimensions for the auto-hiding floating navigation bar. */
object NavBarVisibilitySpecs {
    const val HIDE_DOWN_THRESHOLD: Float = 24f
    const val SHOW_UP_THRESHOLD: Float = 12f
    val HANDLE_WIDTH: Dp = 40.dp
    val HANDLE_HEIGHT: Dp = 24.dp
    val BOTTOM_EXTRA_GAP: Dp = 12.dp
    val HIDE_BUTTON_SIZE: Dp = 48.dp
    val UNREAD_DOT_SIZE: Dp = 6.dp
    const val AUTO_CLOSE_DELAY_MS: Long = 2_500L
}

/**
 * Tracks scroll direction via [NestedScrollConnection] to auto-hide the navigation bar on
 * sustained downward scrolling (> 24 px) and show it on upward scrolling (> 12 px), at the
 * top of a list, or at the end of a list.
 */
@Stable
class NavBarVisibility(
    initialVisible: Boolean = true,
    private val onVisibilityChanged: (Boolean) -> Unit = {}
) {
    var isVisible: Boolean by mutableStateOf(initialVisible)
        private set

    private var downRun: Float = 0f
    private var upRun: Float = 0f

    val nestedScrollConnection: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            consumeScrollDelta(available.y)
            return Offset.Zero
        }
    }

    /** Processes a vertical scroll delta (negative = scrolling down, positive = scrolling up). */
    fun consumeScrollDelta(deltaY: Float) {
        when {
            deltaY < 0f -> {
                downRun += -deltaY
                upRun = 0f
                if (downRun > NavBarVisibilitySpecs.HIDE_DOWN_THRESHOLD && isVisible) {
                    setVisibleInternal(false)
                }
            }
            deltaY > 0f -> {
                upRun += deltaY
                downRun = 0f
                if (upRun > NavBarVisibilitySpecs.SHOW_UP_THRESHOLD && !isVisible) {
                    setVisibleInternal(true)
                }
            }
        }
    }

    /** Shows the bar when the user reaches either the very top or very bottom of a scrollable list. */
    fun onScrollBounds(atTop: Boolean, atEnd: Boolean) {
        if ((atTop || atEnd) && !isVisible) {
            show()
        }
    }

    fun show() {
        downRun = 0f
        upRun = 0f
        if (!isVisible) {
            setVisibleInternal(true)
        }
    }

    fun hide() {
        downRun = 0f
        upRun = 0f
        if (isVisible) {
            setVisibleInternal(false)
        }
    }

    fun restore(visible: Boolean) {
        downRun = 0f
        upRun = 0f
        if (isVisible != visible) {
            isVisible = visible
        }
    }

    /** Returns remaining milliseconds before an expanded bar should auto-close after idle touch. */
    fun computeAutoCloseDelayMs(isExpanded: Boolean, isFingerDown: Boolean, lastTouchTimeMs: Long, nowMs: Long): Long? {
        if (!isExpanded || isFingerDown) return null
        val elapsed = (nowMs - lastTouchTimeMs).coerceAtLeast(0L)
        return (NavBarVisibilitySpecs.AUTO_CLOSE_DELAY_MS - elapsed).coerceAtLeast(0L)
    }

    private fun setVisibleInternal(visible: Boolean) {
        isVisible = visible
        onVisibilityChanged(visible)
    }
}

/** Animated bottom list clearance: bar height + system navigation bar inset + 12 dp. */
@Composable
fun animatedNavBarBottomPadding(
    isBarVisible: Boolean,
    barHeight: Dp,
    navBarInset: Dp,
    extraGap: Dp = NavBarVisibilitySpecs.BOTTOM_EXTRA_GAP
): Dp {
    val target = if (isBarVisible) {
        barHeight + navBarInset + extraGap
    } else {
        navBarInset + extraGap
    }
    val animated by animateDpAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = EchoMotion.BASE_MS, easing = EchoMotion.Standard),
        label = "navBarBottomPadding"
    )
    return animated
}

/**
 * 40x24 dp bottom-center reveal handle shown when the navigation bar is hidden.
 * Reserves a full 48 dp touch target via [minimumInteractiveComponentSize].
 */
@Composable
fun NavBarRevealHandle(
    onShowBar: () -> Unit,
    modifier: Modifier = Modifier,
    showUnreadDot: Boolean = false
) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(bottom = 6.dp)
            .minimumInteractiveComponentSize()
            .size(
                width = NavBarVisibilitySpecs.HANDLE_WIDTH,
                height = NavBarVisibilitySpecs.HANDLE_HEIGHT
            )
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.88f))
            .border(
                width = 0.8.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.50f),
                shape = shape
            )
            .clickable(onClick = onShowBar)
            .testTag("nav_bar_reveal_handle"),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.KeyboardArrowUp,
            contentDescription = "Show navigation bar",
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(18.dp)
        )
        if (showUnreadDot) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-6).dp, y = 4.dp)
                    .size(NavBarVisibilitySpecs.UNREAD_DOT_SIZE)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .testTag("nav_bar_handle_unread_dot")
            )
        }
    }
}

/** Chevron-down hide button (48 dp target) placed at the top-right corner of the floating bar. */
@Composable
fun NavBarHideButton(
    onHideBar: () -> Unit,
    modifier: Modifier = Modifier
) {
    IconButton(
        onClick = onHideBar,
        modifier = modifier
            .size(NavBarVisibilitySpecs.HIDE_BUTTON_SIZE)
            .testTag("nav_bar_hide_button")
    ) {
        Icon(
            imageVector = Icons.Rounded.KeyboardArrowDown,
            contentDescription = "Hide navigation bar",
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.88f),
            modifier = Modifier.size(18.dp)
        )
    }
}

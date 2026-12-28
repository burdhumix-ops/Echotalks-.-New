package co.znxdnd.echotalk.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.data.model.User

const val SWIPE_VISIBLE_TAB_SLOTS = 3

/**
 * Computes the first visible index needed to keep [selectedIndex] visible inside
 * a [SWIPE_VISIBLE_TAB_SLOTS]-wide window over [itemCount] items.
 */
internal fun swipeTabTargetStartIndex(
    selectedIndex: Int,
    itemCount: Int,
    visibleSlots: Int = SWIPE_VISIBLE_TAB_SLOTS
): Int {
    if (itemCount <= visibleSlots || selectedIndex < 0) return 0
    val lastStart = (itemCount - visibleSlots).coerceAtLeast(0)
    return selectedIndex.coerceAtMost(lastStart)
}

/**
 * Computes the first visible index that centers [selectedIndex] inside
 * a [SWIPE_VISIBLE_TAB_SLOTS]-wide window over [itemCount] items, clamping to
 * the start/end bounds when selecting edge items.
 */
internal fun swipeTabCenteredStartIndex(
    selectedIndex: Int,
    itemCount: Int,
    visibleSlots: Int = SWIPE_VISIBLE_TAB_SLOTS
): Int {
    if (itemCount <= visibleSlots || selectedIndex < 0) return 0
    val lastStart = (itemCount - visibleSlots).coerceAtLeast(0)
    return (selectedIndex - visibleSlots / 2).coerceIn(0, lastStart)
}

/**
 * Shared three-slot snapping horizontal row used by both the default [BottomNavBar]
 * and the customized [co.znxdnd.echotalk.navigation.custom.EchoNavBar].
 * Each slot occupies exactly one third of the available width.
 */
@Composable
fun <T> ThreeSlotSnapRow(
    items: List<T>,
    selectedIndex: Int,
    key: (T) -> Any,
    contentType: (T) -> Any = { "nav_tab" },
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(
        initialFirstVisibleItemIndex = swipeTabCenteredStartIndex(selectedIndex, items.size)
    ),
    slotContent: @Composable (item: T, slotWidth: Dp) -> Unit
) {
    LaunchedEffect(selectedIndex, items.size) {
        if (selectedIndex in items.indices && items.size > SWIPE_VISIBLE_TAB_SLOTS) {
            val targetStart = swipeTabCenteredStartIndex(selectedIndex, items.size)
            val layoutInfo = listState.layoutInfo
            val targetItemInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.index == targetStart }
            val scrollSpec = spring<Float>(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
            if (targetItemInfo != null) {
                val deltaPx = targetItemInfo.offset - layoutInfo.viewportStartOffset
                if (kotlin.math.abs(deltaPx) > 1) {
                    listState.animateScrollBy(deltaPx.toFloat(), animationSpec = scrollSpec)
                }
            } else {
                val currentStart = listState.firstVisibleItemIndex
                if (currentStart != targetStart || listState.firstVisibleItemScrollOffset != 0) {
                    val estimatedSlotPx = layoutInfo.viewportSize.width.toFloat() / SWIPE_VISIBLE_TAB_SLOTS
                    if (estimatedSlotPx > 0f && kotlin.math.abs(targetStart - currentStart) <= SWIPE_VISIBLE_TAB_SLOTS) {
                        val deltaPx = (targetStart - currentStart) * estimatedSlotPx - listState.firstVisibleItemScrollOffset
                        listState.animateScrollBy(deltaPx, animationSpec = scrollSpec)
                    } else {
                        listState.animateScrollToItem(targetStart)
                    }
                }
            }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val slotWidth = maxWidth / SWIPE_VISIBLE_TAB_SLOTS
        LazyRow(
            state = listState,
            flingBehavior = rememberSnapFlingBehavior(lazyListState = listState),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(
                items = items,
                key = key,
                contentType = contentType
            ) { item ->
                Box(
                    modifier = Modifier
                        .width(slotWidth)
                        .heightIn(min = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    slotContent(item, slotWidth)
                }
            }
        }
    }
}

/**
 * Three-tab snapping bottom bar row where each slot occupies one third of the bar width.
 * Swiping moves by tab, tapping selects a tab, and the selected tab is kept on screen.
 */
@Composable
fun SwipeTabBar(
    tabs: List<NavTab>,
    selected: NavTab,
    onSelect: (NavTab) -> Unit,
    modifier: Modifier = Modifier,
    currentUser: User? = null,
    dmBadgeCount: Int = 0,
    scrollTargetTab: NavTab = selected,
    listState: LazyListState = rememberLazyListState(
        initialFirstVisibleItemIndex = swipeTabCenteredStartIndex(tabs.indexOf(scrollTargetTab), tabs.size)
    ),
    slotContent: (@Composable (tab: NavTab, width: Dp, selected: Boolean, onClick: () -> Unit) -> Unit)? = null
) {
    val focusIndex = tabs.indexOf(scrollTargetTab)
    ThreeSlotSnapRow(
        items = tabs,
        selectedIndex = focusIndex,
        key = { it.id },
        contentType = { "nav_tab" },
        modifier = modifier,
        listState = listState
    ) { tab, slotWidth ->
        if (slotContent != null) {
            slotContent(tab, slotWidth, tab == selected) { onSelect(tab) }
        } else {
            NavSlot(
                tab = tab,
                width = slotWidth,
                selected = tab == selected,
                currentUser = currentUser,
                dmBadgeCount = dmBadgeCount,
                onClick = { onSelect(tab) }
            )
        }
    }
}

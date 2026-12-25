package co.znxdnd.echotalk.ui.components.dms

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Pure directional-lock classifier for DM list swipe-to-reveal.
 * A drag is classified as horizontal only if past touchSlop and |totalX| > 2 * |totalY|.
 */
internal object SwipeRevealPhysics {
    const val MAX_REVEAL_DP = 216f
    const val SNAP_THRESHOLD_RATIO = 0.5f
    const val FLICK_VELOCITY_THRESHOLD_PX = -24f

    fun classifyHorizontalLock(totalX: Float, totalY: Float, touchSlop: Float): Boolean? {
        val absX = abs(totalX)
        val absY = abs(totalY)
        if (absX <= touchSlop && absY <= touchSlop) return null
        return absX > 2f * absY
    }

    fun shouldSettleOpen(offsetPx: Float, maxRevealPx: Float, lastDeltaX: Float): Boolean {
        if (maxRevealPx <= 0f) return false
        return abs(offsetPx) >= maxRevealPx * SNAP_THRESHOLD_RATIO || lastDeltaX < FLICK_VELOCITY_THRESHOLD_PX
    }
}

/**
 * Direction-locked swipe-to-reveal row exposing Pin, Mute, Archive/Unarchive, and Delete buttons.
 * Swiping never auto-commits destructive actions; users must explicitly tap the revealed action.
 */
@Composable
fun SwipeRevealRow(
    itemId: String,
    isOpen: Boolean,
    isPinned: Boolean,
    isMuted: Boolean,
    isArchived: Boolean,
    onOpenChange: (Boolean) -> Unit,
    onPin: () -> Unit,
    onMute: () -> Unit,
    onArchive: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val maxRevealPx = with(density) { SwipeRevealPhysics.MAX_REVEAL_DP.dp.toPx() }
    val offsetX = remember(itemId) { Animatable(if (isOpen) -maxRevealPx else 0f) }
    val currentIsOpen by rememberUpdatedState(isOpen)

    LaunchedEffect(isOpen, maxRevealPx) {
        val target = if (isOpen) -maxRevealPx else 0f
        if (abs(offsetX.value - target) > 0.5f) {
            offsetX.animateTo(
                targetValue = target,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clipToBounds()
            .testTag("swipe_reveal_row_$itemId")
            .pointerInput(itemId, maxRevealPx) {
                val slop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var totalX = 0f
                    var totalY = 0f
                    var lockedHorizontal: Boolean? = null
                    var lastDx = 0f
                    var currentOffset = if (abs(offsetX.value) > 0.5f) {
                        offsetX.value
                    } else if (currentIsOpen) {
                        -maxRevealPx
                    } else {
                        0f
                    }

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                            ?: event.changes.firstOrNull()
                            ?: break
                        if (!change.pressed) break

                        val delta = change.positionChange()
                        totalX += delta.x
                        totalY += delta.y

                        if (lockedHorizontal == null) {
                            lockedHorizontal = SwipeRevealPhysics.classifyHorizontalLock(totalX, totalY, slop)
                            if (lockedHorizontal == false) {
                                // Vertical gesture wins: leave unconsumed for LazyColumn
                                break
                            }
                            if (lockedHorizontal == true) {
                                currentOffset = (currentOffset + totalX).coerceIn(-maxRevealPx, 0f)
                                change.consume()
                                lastDx = totalX
                                val snapTarget = currentOffset
                                scope.launch { offsetX.snapTo(snapTarget) }
                                continue
                            }
                        }

                        if (lockedHorizontal == true) {
                            change.consume()
                            lastDx = delta.x
                            currentOffset = (currentOffset + delta.x).coerceIn(-maxRevealPx, 0f)
                            val snapTarget = currentOffset
                            scope.launch { offsetX.snapTo(snapTarget) }
                        }
                    }

                    if (lockedHorizontal == true) {
                        val open = SwipeRevealPhysics.shouldSettleOpen(currentOffset, maxRevealPx, lastDx)
                        onOpenChange(open)
                        scope.launch {
                            val target = if (open) -maxRevealPx else 0f
                            offsetX.animateTo(
                                targetValue = target,
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                            )
                        }
                    }
                }
            }
    ) {
        // Explicit revealed action tray behind the row (4 x 54dp = 216dp total)
        Row(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(SwipeRevealPhysics.MAX_REVEAL_DP.dp)
                .testTag("swipe_reveal_tray_$itemId"),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SwipeActionTile(
                label = if (isPinned) "Unpin" else "Pin",
                icon = Icons.Default.PushPin,
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                testTag = "swipe_action_pin_$itemId",
                onClick = {
                    onOpenChange(false)
                    onPin()
                }
            )
            SwipeActionTile(
                label = if (isMuted) "Unmute" else "Mute",
                icon = if (isMuted) Icons.Default.NotificationsActive else Icons.Default.NotificationsOff,
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                testTag = "swipe_action_mute_$itemId",
                onClick = {
                    onOpenChange(false)
                    onMute()
                }
            )
            SwipeActionTile(
                label = if (isArchived) "Unarchive" else "Archive",
                icon = if (isArchived) Icons.Default.Unarchive else Icons.Default.Archive,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                testTag = "swipe_action_archive_$itemId",
                onClick = {
                    onOpenChange(false)
                    onArchive()
                }
            )
            SwipeActionTile(
                label = "Delete",
                icon = Icons.Default.Delete,
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                testTag = "swipe_action_delete_$itemId",
                onClick = {
                    onOpenChange(false)
                    onDelete()
                }
            )
        }

        // Foreground conversation content translated cleanly via offset
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
        ) {
            content()
        }
    }
}

@Composable
private fun SwipeActionTile(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = containerColor,
        contentColor = contentColor,
        modifier = Modifier
            .width(54.dp)
            .heightIn(min = 64.dp)
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 2.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

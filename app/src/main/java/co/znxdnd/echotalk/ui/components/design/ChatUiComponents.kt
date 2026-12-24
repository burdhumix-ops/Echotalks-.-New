package co.znxdnd.echotalk.ui.components.design

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.ui.components.EchoAnimations
import co.znxdnd.echotalk.ui.theme.EchoMetrics
import co.znxdnd.echotalk.ui.theme.EchoMotion
import co.znxdnd.echotalk.ui.theme.EchoRadius
import co.znxdnd.echotalk.ui.theme.EchoSpacing
import co.znxdnd.echotalk.ui.theme.EchoTypeScale

/**
 * Unread count badge guaranteed to be at least 20dp in diameter with >= 12sp label text.
 */
@Composable
fun EchoUnreadBadge(
    count: Int,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    if (count <= 0) return
    val badgeModifier = modifier
        .defaultMinSize(
            minWidth = EchoMetrics.unreadBadgeMinSize,
            minHeight = EchoMetrics.unreadBadgeMinSize
        )
        .let { if (testTag != null) it.testTag(testTag) else it }

    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primary,
        modifier = badgeModifier
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Text(
                text = if (count > 99) "99+" else "$count",
                color = MaterialTheme.colorScheme.onPrimary,
                style = MaterialTheme.typography.labelMedium,
                fontSize = EchoTypeScale.minFontSize,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

/**
 * Slim request banner rendered cleanly below the top bar with 48dp Accept and Decline targets.
 */
@Composable
fun RequestChatBanner(
    label: String,
    isOutgoing: Boolean,
    isDeclined: Boolean,
    busy: Boolean,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = modifier
            .fillMaxWidth()
            .testTag("request_chat_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = EchoSpacing.space12, vertical = EchoSpacing.space4),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = if (isDeclined) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSecondaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = EchoSpacing.space8)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(EchoSpacing.space8)) {
                if (isOutgoing && !isDeclined) {
                    OutlinedButton(
                        onClick = onCancel,
                        enabled = !busy,
                        shape = EchoRadius.buttonShape,
                        modifier = Modifier
                            .heightIn(min = EchoSpacing.minTouchTarget)
                            .testTag("request_banner_cancel_button")
                    ) {
                        Text(
                            text = "Cancel",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                } else if (!isDeclined) {
                    Button(
                        onClick = onAccept,
                        enabled = !busy,
                        shape = EchoRadius.buttonShape,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = EchoSpacing.minTouchTarget)
                            .testTag("request_banner_accept_button")
                    ) {
                        Text(
                            text = "Accept",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    OutlinedButton(
                        onClick = onDecline,
                        enabled = !busy,
                        shape = EchoRadius.buttonShape,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = EchoSpacing.minTouchTarget)
                            .testTag("request_banner_decline_button")
                    ) {
                        Text(
                            text = "Decline",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

/**
 * Suggestion chip wrapper that fades cleanly over 200ms (instant under Reduce Motion).
 */
@Composable
fun SuggestionFadeContainer(
    visible: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val fadeMs = EchoAnimations.scaledDuration(EchoMotion.fadeDurationMs)
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(durationMillis = fadeMs, easing = EchoMotion.standardEasing)),
        exit = fadeOut(animationSpec = tween(durationMillis = fadeMs, easing = EchoMotion.standardEasing)),
        modifier = modifier
    ) {
        content()
    }
}

/**
 * Pill shown above the composer when scrolled up and new messages arrive.
 */
@Composable
fun EchoNewMessagesPill(
    visible: Boolean,
    unreadCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    SuggestionFadeContainer(visible = visible, modifier = modifier) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .heightIn(min = EchoSpacing.minTouchTarget)
                .testTag("new_messages_pill")
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = EchoSpacing.space16, vertical = EchoSpacing.space8)
            ) {
                val label = if (unreadCount > 0) "New messages ($unreadCount)" else "New messages"
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

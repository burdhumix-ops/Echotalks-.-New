package co.znxdnd.echotalk.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.R

/**
 * Reusable Material 3 offline status banner that listens to combined device connectivity
 * and repository offline status, preserving readable contrast on all themes.
 */
@Composable
fun OfflineStatusBanner(
    visible: Boolean,
    isReconnecting: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    canRetryWhileReconnecting: Boolean = false
) {
    val motionReduced = EchoAnimations.isMotionReduced()
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = if (motionReduced) {
            EnterTransition.None
        } else {
            expandVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) + fadeIn(
                animationSpec = tween(
                    durationMillis = EchoAnimations.scaledDuration(220),
                    easing = EchoAnimations.SmoothEaseOut
                )
            )
        },
        exit = if (motionReduced) {
            ExitTransition.None
        } else {
            shrinkVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            ) + fadeOut(
                animationSpec = tween(
                    durationMillis = EchoAnimations.scaledDuration(160)
                )
            )
        }
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .testTag("offline_cached_banner")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isReconnecting) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .size(18.dp)
                            .testTag("offline_retry_progress"),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.CloudOff,
                        contentDescription = stringResource(R.string.offline_banner_message),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = if (isReconnecting) {
                        stringResource(R.string.offline_banner_reconnecting)
                    } else {
                        stringResource(R.string.offline_banner_message)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onRetry,
                    enabled = !isReconnecting || canRetryWhileReconnecting,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("offline_retry_button")
                ) {
                    Text(
                        text = if (isReconnecting && !canRetryWhileReconnecting) {
                            stringResource(R.string.offline_syncing)
                        } else {
                            stringResource(R.string.offline_retry)
                        },
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

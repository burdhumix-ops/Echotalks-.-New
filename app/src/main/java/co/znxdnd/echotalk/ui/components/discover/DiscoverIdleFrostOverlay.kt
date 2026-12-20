package co.znxdnd.echotalk.ui.components.discover

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.ui.components.EchoAnimations
import co.znxdnd.echotalk.ui.components.MotionTestHooks
import kotlinx.coroutines.delay

/**
 * Subtle frosted bottom-bar shimmer and peeking companion character badges shown
 * ONLY on the top 2 Discover profile cards after 5 seconds of inactivity.
 * Resets immediately on any touch/swipe/drag and respects reduce-motion settings.
 */
@Composable
fun DiscoverIdleFrostOverlay(
    cardIndex: Int,
    interactionKey: Any,
    modifier: Modifier = Modifier
) {
    val isTopTwo = cardIndex in 0..1
    var isIdle by remember(cardIndex, interactionKey) { mutableStateOf(false) }

    LaunchedEffect(cardIndex, interactionKey, isTopTwo) {
        isIdle = false
        if (isTopTwo) {
            delay(5_000L)
            isIdle = true
        }
    }

    val reduceMotion = MotionTestHooks.isMotionPaused || EchoAnimations.isMotionReduced()
    val shimmerOffset = if (isIdle && !reduceMotion) {
        val transition = rememberInfiniteTransition(label = "discover_frost_shimmer")
        val anim by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "frost_offset"
        )
        anim
    } else {
        0.5f
    }

    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.tertiary
    val surface = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f)
    val onSurface = MaterialTheme.colorScheme.onSurface

    AnimatedVisibility(
        visible = isTopTwo && isIdle,
        enter = fadeIn(tween(260)) + slideInVertically(tween(260)) { it / 2 },
        exit = fadeOut(tween(150)) + slideOutVertically(tween(150)) { it / 2 },
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 8.dp)
            .testTag("discover_idle_frost_overlay")
    ) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = surface,
                tonalElevation = 4.dp,
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.fillMaxWidth().height(48.dp)) {
                        val x = size.width * shimmerOffset
                        drawRoundRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    primary.copy(alpha = 0.25f),
                                    Color.White.copy(alpha = 0.55f),
                                    secondary.copy(alpha = 0.25f)
                                ),
                                start = Offset(x - 160f, 0f),
                                end = Offset(x + 160f, size.height)
                            ),
                            cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx()),
                            style = Stroke(width = 3f)
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(horizontal = 16.dp)
                    ) {
                        PeekingCharacterDot(color = primary, eyeColor = onSurface)
                        Text(
                            text = if (cardIndex == 0) "Swipe right to say hello" else "Still deciding? Take your time",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = onSurface
                        )
                        PeekingCharacterDot(color = secondary, eyeColor = onSurface)
                    }
                }
            }
        }
    }
}

@Composable
private fun PeekingCharacterDot(color: Color, eyeColor: Color) {
    Canvas(modifier = Modifier.size(20.dp)) {
        drawCircle(color = color.copy(alpha = 0.9f))
        val eyeY = size.height * 0.42f
        val eyeR = size.width * 0.08f
        drawCircle(color = eyeColor, radius = eyeR, center = Offset(size.width * 0.34f, eyeY))
        drawCircle(color = eyeColor, radius = eyeR, center = Offset(size.width * 0.66f, eyeY))
    }
}

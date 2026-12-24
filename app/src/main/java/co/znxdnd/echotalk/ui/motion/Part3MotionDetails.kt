package co.znxdnd.echotalk.ui.motion

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import co.znxdnd.echotalk.ui.design.Radius
import co.znxdnd.echotalk.ui.design.Spacing

@Composable
fun UnreadBadge(count: Int) {
    val reduce = rememberReduceMotion()
    val scale = remember { Animatable(1f) }
    var last by remember { mutableIntStateOf(count) }
    LaunchedEffect(count, reduce) {
        if (count != last) {
            if (!reduce) {
                scale.animateTo(1.25f, spring(dampingRatio = 0.5f, stiffness = 500f))
                scale.animateTo(1f, spring())
            }
            last = count
        }
    }
    Badge(
        modifier = Modifier.graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
        }
    ) {
        Text("$count")
    }
}

@Composable
fun ELoadingState(modifier: Modifier = Modifier) {
    val reduce = rememberReduceMotion()
    val alpha = remember { Animatable(if (reduce) 0.6f else 0f) }
    LaunchedEffect(reduce) {
        if (reduce) alpha.snapTo(0.6f) else alpha.animateTo(0.6f, tween(EchoMotion.BASE_MS))
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(Spacing.l),
        verticalArrangement = Arrangement.spacedBy(Spacing.m)
    ) {
        repeat(3) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .graphicsLayer { this.alpha = alpha.value }
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(Radius.m))
            )
        }
    }
}

@Composable
fun RevealImage(url: String?, modifier: Modifier = Modifier) {
    var loaded by remember(url) { mutableStateOf(false) }
    val reduce = rememberReduceMotion()
    val blur by animateDpAsState(
        targetValue = if (loaded || reduce) 0.dp else 16.dp,
        animationSpec = tween(EchoMotion.BASE_MS),
        label = "reveal"
    )
    AsyncImage(
        model = url,
        contentDescription = null,
        onSuccess = { loaded = true },
        modifier = modifier.then(
            if (Build.VERSION.SDK_INT >= 31 && !reduce) {
                Modifier.blur(blur)
            } else {
                Modifier.graphicsLayer { alpha = if (loaded || reduce) 1f else 0f }
            }
        )
    )
}

fun Modifier.swipeToReply(
    thresholdPx: Float,
    hapticsOn: Boolean,
    onTick: () -> Unit,
    onReply: () -> Unit
): Modifier = this.pointerInput(thresholdPx, hapticsOn) {
    var total = 0f
    var ticked = false
    detectHorizontalDragGestures(
        onDragStart = {
            total = 0f
            ticked = false
        },
        onHorizontalDrag = { _, dragAmount ->
            total = (total + dragAmount).coerceAtLeast(0f)
            if (!ticked && total > thresholdPx) {
                ticked = true
                if (hapticsOn) onTick()
            }
        },
        onDragEnd = {
            if (total > thresholdPx) onReply()
        }
    )
}

fun Modifier.cachedGlow(color: Color): Modifier = this.drawWithCache {
    val brush = Brush.radialGradient(listOf(color, Color.Transparent))
    onDrawBehind { drawRect(brush) }
}

fun sharedAvatarKey(id: String): String = "avatar-$id"
fun sharedContainerKey(id: String): String = "container-$id"

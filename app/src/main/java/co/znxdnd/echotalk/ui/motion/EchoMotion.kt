package co.znxdnd.echotalk.ui.motion

import android.app.Activity
import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

object EchoMotion {
    const val FAST_MS = 120
    const val BASE_MS = 200
    const val SLOW_MS = 300
    val Standard: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val Decelerate: Easing = CubicBezierEasing(0f, 0f, 0.2f, 1f)

    fun <T> bubbleSpring(): SpringSpec<T> = spring(dampingRatio = 0.8f, stiffness = 380f)
    fun <T> pressSpring(): SpringSpec<T> = spring(dampingRatio = 0.6f, stiffness = 700f)

    // True when the system animations are turned off.
    fun reduceMotion(context: Context): Boolean =
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        ) == 0f
}

@Composable
fun rememberReduceMotion(): Boolean = EchoMotion.reduceMotion(LocalContext.current)

@Composable
fun Modifier.echoPressScale(interaction: MutableInteractionSource): Modifier {
    val pressed by interaction.collectIsPressedAsState()
    val reduce = rememberReduceMotion()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduce) 0.97f else 1f,
        animationSpec = EchoMotion.pressSpring(),
        label = "echoPress"
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun BubbleSpringIn(content: @Composable () -> Unit) {
    val reduce = rememberReduceMotion()
    val progress = remember { Animatable(if (reduce) 1f else 0f) }
    val density = LocalDensity.current
    val riseOffsetPx = with(density) { 12.dp.toPx() }
    LaunchedEffect(reduce) {
        if (reduce) progress.snapTo(1f) else progress.animateTo(1f, EchoMotion.bubbleSpring())
    }
    Box(
        Modifier.graphicsLayer {
            alpha = progress.value
            translationY = (1f - progress.value) * riseOffsetPx
        }
    ) { content() }
}

@Composable
fun SendRise(content: @Composable () -> Unit) {
    val reduce = rememberReduceMotion()
    val density = LocalDensity.current
    val offsetPx = with(density) { 14.dp.toPx() }
    val rise = remember { Animatable(if (reduce) 0f else offsetPx) }
    LaunchedEffect(reduce) {
        if (reduce) rise.snapTo(0f) else rise.animateTo(0f, tween(150, easing = EchoMotion.Standard))
    }
    Box(Modifier.graphicsLayer { translationY = rise.value }) { content() }
}

fun isBatterySaverOn(context: Context): Boolean =
    context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true

fun Activity.requestHighestRefreshRate() {
    if (Build.VERSION.SDK_INT >= 30) {
        val dm = getSystemService(android.hardware.display.DisplayManager::class.java)
        val activeDisplay = runCatching { display }.getOrNull()
            ?: dm?.getDisplay(android.view.Display.DEFAULT_DISPLAY)
            ?: return
        val best = activeDisplay.supportedModes?.maxByOrNull { it.refreshRate } ?: return
        window.attributes = window.attributes.apply { preferredDisplayModeId = best.modeId }
    }
}

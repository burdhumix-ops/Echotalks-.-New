package co.znxdnd.echotalk.ui.theme

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import co.znxdnd.echotalk.data.personalization.AnimationLevel
import co.znxdnd.echotalk.data.personalization.PerformanceMode
import co.znxdnd.echotalk.data.personalization.PersonalizationManager
import co.znxdnd.echotalk.data.repository.AppTheme
import co.znxdnd.echotalk.ui.components.EchoAnimations
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/** Tilt motion setting. On by default. Needs no permission. */
object SpecialThemeMotion {
    private const val PREFS = "special_theme_motion"
    private const val KEY_TILT = "tilt_enabled"
    private var loaded = false
    val tiltEnabled: MutableState<Boolean> = mutableStateOf(true)

    fun init(context: Context) {
        if (loaded) return
        loaded = true
        tiltEnabled.value = prefs(context).getBoolean(KEY_TILT, true)
    }

    fun setTilt(context: Context, enabled: Boolean) {
        tiltEnabled.value = enabled
        prefs(context).edit().putBoolean(KEY_TILT, enabled).apply()
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

/** Largest tilt angle that counts as full movement, in radians (about 20 degrees). */
internal const val MAX_TILT_RAD = 0.35f
/** How quickly the image follows the phone. Smaller is smoother and slower. */
internal const val TILT_SMOOTHING = 0.10f
/** Tilt smaller than this is treated as hand tremor and ignored, in radians. */
internal const val TILT_DEADZONE_RAD = 0.004f
/** Small extra zoom so no edge shows at full tilt. */
internal const val OVERSCAN_SAFETY = 0.01f

/** How far the image may move from its centre, in dp. Kept small so the image is not zoomed much. */
private const val MAX_SHIFT_DP = 8f
private const val TOUCH_SENSITIVITY = 0.6f

/** Maps a tilt angle in radians to the range -1 to 1. */
internal fun normalizeTilt(radians: Float): Float = (radians / MAX_TILT_RAD).coerceIn(-1f, 1f)

/** Moves the current value a small step toward the target. */
internal fun smoothTilt(current: Float, target: Float): Float =
    current + (target - current) * TILT_SMOOTHING

/** Removes tilt smaller than the dead zone. */
internal fun applyDeadzone(radians: Float): Float =
    if (abs(radians) < TILT_DEADZONE_RAD) 0f else radians

/** Difference between two angles, wrapped to the range -pi to pi, so crossing pi does not jump. */
internal fun angleDiff(a: Float, b: Float): Float = atan2(sin(a - b), cos(a - b))

/**
 * Smallest zoom that still covers the screen when the image moves by maxShiftPx in any direction.
 * With 8 dp of movement on a 360 dp wide screen this is about 1.054 (about 5%), not a large zoom.
 */
internal fun overscanZoom(maxShiftPx: Float, widthPx: Float, heightPx: Float): Float {
    val shortest = minOf(widthPx, heightPx).coerceAtLeast(1f)
    return 1f + 2f * (maxShiftPx / shortest) + OVERSCAN_SAFETY
}

/**
 * Full-screen artwork background for the artwork themes.
 * The image follows the gyroscope, or a drag when there is no gyroscope.
 * Movement is smooth, ignores tiny tremor, and never shows an edge.
 * Zoom is minimal, and there is no zoom at all when motion is off.
 * The veil colours passed in are ignored. Each theme sets its own scrim.
 */
@Composable
fun SpecialArtworkBackground(
    artworkResId: Int,
    veilTop: Color,
    veilBottom: Color,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    LaunchedEffect(context) { SpecialThemeMotion.init(context) }
    val personalization = remember(context) { PersonalizationManager.getInstance(context) }
    val config by personalization.config.collectAsState()

    val motionAllowed = SpecialThemeMotion.tiltEnabled.value &&
        !EchoAnimations.reduceMotionGlobal &&
        config.animationLevel != AnimationLevel.OFF &&
        config.performanceMode != PerformanceMode.BATTERY_SAVER
    val sensorTilt = rememberTiltOffset(enabled = motionAllowed)
    val dragTilt = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val scope = rememberCoroutineScope()

    val density = LocalDensity.current
    val maxShiftPx = with(density) { MAX_SHIFT_DP.dp.toPx() }
    val isAiko = ThemeManager.colors.theme == AppTheme.SPECIAL_AIKO
    val scrimColor = if (isAiko) Color(0x2EFFFFFF) else Color(0x40000000)

    BoxWithConstraints(modifier = modifier.fillMaxSize().clipToBounds()) {
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val zoom = if (motionAllowed) overscanZoom(maxShiftPx, widthPx, heightPx) else 1f
        val shortestPx = minOf(widthPx, heightPx).coerceAtLeast(1f)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(motionAllowed, shortestPx) {
                    if (motionAllowed) {
                        detectDragGestures(
                            onDragEnd = { scope.launch { dragTilt.animateTo(Offset.Zero, SpringTokens.offset) } },
                            onDragCancel = { scope.launch { dragTilt.animateTo(Offset.Zero, SpringTokens.offset) } },
                            onDrag = { change, drag ->
                                change.consume()
                                val factor = TOUCH_SENSITIVITY / (shortestPx * 0.5f)
                                val next = dragTilt.value + Offset(drag.x * factor, drag.y * factor)
                                val clamped = Offset(next.x.coerceIn(-1f, 1f), next.y.coerceIn(-1f, 1f))
                                scope.launch { dragTilt.snapTo(clamped) }
                            }
                        )
                    }
                }
        ) {
            Image(
                painter = painterResource(id = artworkResId),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = zoom
                        scaleY = zoom
                        val sensor = sensorTilt.value
                        val drag = dragTilt.value
                        val x = (sensor.x + drag.x).coerceIn(-1f, 1f)
                        val y = (sensor.y + drag.y).coerceIn(-1f, 1f)
                        translationX = -x * maxShiftPx
                        translationY = -y * maxShiftPx
                    }
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(scrimColor, Color.Transparent, Color.Transparent, scrimColor)
                        )
                    )
            )
        }
    }
}

/**
 * Reads the device rotation sensor only while the screen is resumed.
 * The first reading after each resume becomes the resting pose, so the image starts centred.
 * Returns a value from -1 to 1 on each axis.
 */
@Composable
fun rememberTiltOffset(enabled: Boolean): State<Offset> {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val tilt = remember { mutableStateOf(Offset.Zero) }

    DisposableEffect(lifecycleOwner, enabled) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor: Sensor? = if (!enabled || sensorManager == null) {
            null
        } else {
            sensorManager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
                ?: sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        }
        val listener: TiltListener? = if (sensor == null) null else TiltListener(tilt, currentDisplayRotation(context))

        fun start() {
            if (sensorManager != null && sensor != null && listener != null) {
                listener.recalibrate()
                sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
            }
        }

        fun stop() {
            if (sensorManager != null && listener != null) {
                sensorManager.unregisterListener(listener)
            }
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> start()
                Lifecycle.Event.ON_PAUSE -> stop()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) start()

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            stop()
            tilt.value = Offset.Zero
        }
    }
    return tilt
}

/** Current rotation of the screen (0, 90, 180 or 270 degrees). Keeps the tilt direction correct in landscape. */
@Suppress("DEPRECATION")
private fun currentDisplayRotation(context: Context): Int =
    (context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)
        ?.defaultDisplay
        ?.rotation
        ?: Surface.ROTATION_0

/** Maps the sensor frame to the screen frame for the current rotation. */
private fun remapForDisplay(source: FloatArray, out: FloatArray, rotation: Int): FloatArray {
    val axes = when (rotation) {
        Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
        Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
        Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
        else -> return source
    }
    return if (SensorManager.remapCoordinateSystem(source, axes.first, axes.second, out)) out else source
}

private class TiltListener(
    private val target: MutableState<Offset>,
    private val displayRotation: Int
) : SensorEventListener {
    private val rotation = FloatArray(9)
    private val remapped = FloatArray(9)
    private val orientation = FloatArray(3)
    private var baseRoll = 0f
    private var basePitch = 0f
    private var calibrated = false
    private var smoothX = 0f
    private var smoothY = 0f

    /** Next reading becomes the resting pose. Call it on every resume. */
    fun recalibrate() {
        calibrated = false
    }

    override fun onSensorChanged(event: SensorEvent) {
        SensorManager.getRotationMatrixFromVector(rotation, event.values)
        val matrix = remapForDisplay(rotation, remapped, displayRotation)
        SensorManager.getOrientation(matrix, orientation)
        val roll = orientation[2]
        val pitch = orientation[1]
        if (!calibrated) {
            baseRoll = roll
            basePitch = pitch
            smoothX = 0f
            smoothY = 0f
            calibrated = true
        }
        val dRoll = applyDeadzone(angleDiff(roll, baseRoll))
        val dPitch = applyDeadzone(angleDiff(pitch, basePitch))
        smoothX = smoothTilt(smoothX, normalizeTilt(dRoll))
        smoothY = smoothTilt(smoothY, normalizeTilt(dPitch))
        target.value = Offset(smoothX, smoothY)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}

package co.znxdnd.echotalk.ui.theme

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import co.znxdnd.echotalk.data.personalization.AnimationLevel
import co.znxdnd.echotalk.data.personalization.PerformanceMode
import co.znxdnd.echotalk.data.personalization.PersonalizationManager
import co.znxdnd.echotalk.data.repository.AppTheme
import co.znxdnd.echotalk.ui.components.EchoAnimations
import co.znxdnd.echotalk.ui.components.MotionTestHooks
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/** Motion intensity mode for Aiko and Ichiro artwork themes. Default is Wide. */
enum class SpecialMotionMode(
    val id: String,
    val displayName: String,
    val description: String
) {
    OFF("off", "Off", "Still artwork with no tilt or sensor listener."),
    CALM("calm", "Calm", "Gentle parallax depth without breathing drift."),
    WIDE("wide", "Wide", "Full 4D tilt, layered depth, sheen, and breathing drift.");

    companion object {
        fun fromId(id: String?): SpecialMotionMode =
            entries.firstOrNull { it.id == id } ?: WIDE
    }
}

/** Tilt motion setting for special artwork themes. Default is Wide with breathing on. Needs no permission. */
object SpecialThemeMotion {
    private const val PREFS = "special_theme_motion"
    private const val KEY_TILT = "tilt_enabled"
    private const val KEY_MODE = "motion_mode"
    private const val KEY_BREATHING = "breathing_enabled"
    private var loaded = false

    val motionMode: MutableState<SpecialMotionMode> = mutableStateOf(SpecialMotionMode.WIDE)
    val breathingEnabled: MutableState<Boolean> = mutableStateOf(true)
    val tiltEnabled: MutableState<Boolean> = mutableStateOf(true)

    fun init(context: Context) {
        if (loaded) return
        loaded = true
        val p = prefs(context)
        val hasMode = p.contains(KEY_MODE)
        val legacyTilt = p.getBoolean(KEY_TILT, true)
        val mode = when {
            hasMode -> SpecialMotionMode.fromId(p.getString(KEY_MODE, SpecialMotionMode.WIDE.id))
            !legacyTilt -> SpecialMotionMode.OFF
            else -> SpecialMotionMode.WIDE
        }
        motionMode.value = mode
        tiltEnabled.value = mode != SpecialMotionMode.OFF
        breathingEnabled.value = p.getBoolean(KEY_BREATHING, true)
    }

    fun setMode(context: Context, mode: SpecialMotionMode) {
        motionMode.value = mode
        tiltEnabled.value = mode != SpecialMotionMode.OFF
        prefs(context).edit()
            .putString(KEY_MODE, mode.id)
            .putBoolean(KEY_TILT, mode != SpecialMotionMode.OFF)
            .apply()
    }

    fun setBreathing(context: Context, enabled: Boolean) {
        breathingEnabled.value = enabled
        prefs(context).edit().putBoolean(KEY_BREATHING, enabled).apply()
    }

    /** Backwards-compatible switch: false maps to Off, true maps to Wide. */
    fun setTilt(context: Context, enabled: Boolean) {
        setMode(context, if (enabled) SpecialMotionMode.WIDE else SpecialMotionMode.OFF)
    }

    /** Pure helper to check whether sensor listener should be active. */
    fun shouldListenToSensor(
        mode: SpecialMotionMode,
        reduceMotion: Boolean,
        batterySaver: Boolean
    ): Boolean = mode != SpecialMotionMode.OFF && !reduceMotion && !batterySaver

    /** Pure helper to check whether 4D breathing drift should run. */
    fun shouldBreathe(
        mode: SpecialMotionMode,
        breathingEnabled: Boolean,
        reduceMotion: Boolean,
        batterySaver: Boolean
    ): Boolean = mode == SpecialMotionMode.WIDE && breathingEnabled && !reduceMotion && !batterySaver

    /** Pure helper mapping legacy tilt flag to mode. */
    fun modeFromLegacyTilt(tiltEnabled: Boolean): SpecialMotionMode =
        if (tiltEnabled) SpecialMotionMode.WIDE else SpecialMotionMode.OFF

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

/** Largest tilt angle in radians: 0.50 rad (~29°) for Wide, 0.28 rad (~16°) for Calm. */
internal const val MAX_TILT_RAD_WIDE = 0.50f
internal const val MAX_TILT_RAD_CALM = 0.28f
internal const val MAX_TILT_RAD = MAX_TILT_RAD_WIDE

/** How quickly the image follows the phone. Smaller is smoother and slower. */
internal const val TILT_SMOOTHING = 0.10f
/** Tilt smaller than this is treated as hand tremor and ignored, in radians. */
internal const val TILT_DEADZONE_RAD = 0.004f
/** Small extra zoom so no edge shows at full tilt. */
internal const val OVERSCAN_SAFETY = 0.02f

/** Three depth layer shift amplitudes in dp. */
internal const val FAR_LAYER_SHIFT_DP = 22f
internal const val MIDDLE_LAYER_SHIFT_DP = 12f
internal const val NEAR_LAYER_SHIFT_DP = 6f
internal const val NEAR_LAYER_MAX_ROTATION_DEG = 6f

/** Slow 4D breathing drift in Wide mode. */
internal const val BREATHING_AMPLITUDE_DP = 2.5f
internal const val BREATHING_PERIOD_MS = 7000

private const val TOUCH_SENSITIVITY = 0.5f

/** Maps a tilt angle in radians to the range -1 to 1 for the active mode. */
internal fun normalizeTilt(radians: Float, mode: SpecialMotionMode = SpecialMotionMode.WIDE): Float {
    val maxRad = when (mode) {
        SpecialMotionMode.CALM -> MAX_TILT_RAD_CALM
        SpecialMotionMode.OFF -> return 0f
        SpecialMotionMode.WIDE -> MAX_TILT_RAD_WIDE
    }
    return (radians / maxRad).coerceIn(-1f, 1f)
}

/** Clamps near-layer 3D tilt rotation to at most 6 degrees on each axis. */
internal fun clampNearRotationDeg(degrees: Float): Float =
    degrees.coerceIn(-NEAR_LAYER_MAX_ROTATION_DEG, NEAR_LAYER_MAX_ROTATION_DEG)

/** Moves the current value a small step toward the target. */
internal fun smoothTilt(current: Float, target: Float): Float =
    current + (target - current) * TILT_SMOOTHING

/** Removes tilt smaller than the dead zone. */
internal fun applyDeadzone(radians: Float): Float =
    if (abs(radians) < TILT_DEADZONE_RAD) 0f else radians

/** Difference between two angles, wrapped to the range -pi to pi, so crossing pi does not jump. */
internal fun angleDiff(a: Float, b: Float): Float = atan2(sin(a - b), cos(a - b))

/**
 * Smallest zoom that still covers the screen when the far layer moves by maxShiftPx in any direction.
 * zoom = 1 + 2 * (maxShiftPx / shorterSide) + 0.02
 */
internal fun overscanZoom(maxShiftPx: Float, widthPx: Float, heightPx: Float): Float {
    val shortest = minOf(widthPx, heightPx).coerceAtLeast(1f)
    return 1f + 2f * (maxShiftPx / shortest) + OVERSCAN_SAFETY
}

/**
 * Full-screen three-layer 4D artwork background for SPECIAL_AIKO and SPECIAL_WEB.
 * Far layer: artwork (22 dp shift, no rotation, optional 7s breathing drift in Wide mode).
 * Middle layer: texture & face badge (12 dp shift).
 * Near layer: Ichiro spider / Aiko subtle floating petal sheen (6 dp shift, <= 6° 3D rotation).
 * Sheen: soft gradient moving opposite the tilt (alpha 0.12).
 * Drag-to-tilt only reacts to unconsumed drags where no scroll container or text field handles the gesture.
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
    val lifecycleOwner = LocalLifecycleOwner.current

    val reduceMotion = MotionTestHooks.isMotionPaused || EchoAnimations.isMotionReduced() || config.animationLevel == AnimationLevel.OFF
    val batterySaver = config.performanceMode == PerformanceMode.BATTERY_SAVER
    val mode = SpecialThemeMotion.motionMode.value
    val motionAllowed = SpecialThemeMotion.shouldListenToSensor(mode, reduceMotion, batterySaver)
    val isResumed = remember { mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            isResumed.value = when (event) {
                Lifecycle.Event.ON_RESUME -> true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> false
                else -> isResumed.value
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val breatheActive = isResumed.value && SpecialThemeMotion.shouldBreathe(
        mode = mode,
        breathingEnabled = SpecialThemeMotion.breathingEnabled.value,
        reduceMotion = reduceMotion,
        batterySaver = batterySaver
    )

    val sensorTilt = rememberTiltOffset(enabled = motionAllowed, mode = mode)
    val dragTilt = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val scope = rememberCoroutineScope()

    val breathingPhase = if (breatheActive) {
        val infinite = rememberInfiniteTransition(label = "SpecialBreathing")
        val value by infinite.animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = BREATHING_PERIOD_MS / 2, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "BreathingPhase"
        )
        value
    } else {
        0f
    }

    val density = LocalDensity.current
    val farShiftPx = with(density) { FAR_LAYER_SHIFT_DP.dp.toPx() }
    val middleShiftPx = with(density) { MIDDLE_LAYER_SHIFT_DP.dp.toPx() }
    val nearShiftPx = with(density) { NEAR_LAYER_SHIFT_DP.dp.toPx() }
    val breathPx = with(density) { BREATHING_AMPLITUDE_DP.dp.toPx() }

    val palette = activeSpecialPalette()
    val isAiko = ThemeManager.colors.theme == AppTheme.SPECIAL_AIKO
    val scrimTop = if (isAiko) Color(0x4DFFF4F7) else Color(0x730E0814)
    val scrimBottom = if (isAiko) Color(0x66FFF0F5) else Color(0x8C080410)
    val sheenColor = if (isAiko) Color.White.copy(alpha = 0.13f) else Color(0xFFC9A7EB).copy(alpha = 0.13f)

    BoxWithConstraints(modifier = modifier.fillMaxSize().clipToBounds()) {
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val zoom = if (motionAllowed) overscanZoom(farShiftPx, widthPx, heightPx) else 1f
        val shortestPx = minOf(widthPx, heightPx).coerceAtLeast(1f)

        Box(
            modifier = Modifier
                .fillMaxSize()
                // Only respond to unconsumed background drags so lists and text fields always win.
                .pointerInput(motionAllowed, shortestPx) {
                    if (motionAllowed) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = true)
                            var prev = down.position
                            var moved = false
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    if (moved) {
                                        scope.launch { dragTilt.animateTo(Offset.Zero, SpringTokens.offset) }
                                    }
                                    break
                                }
                                if (change.isConsumed) {
                                    // A child list, scroll view, or text field claimed the drag. Release cleanly.
                                    if (moved) {
                                        scope.launch { dragTilt.animateTo(Offset.Zero, SpringTokens.offset) }
                                    }
                                    break
                                }
                                val delta = change.position - prev
                                prev = change.position
                                moved = true
                                val factor = TOUCH_SENSITIVITY / (shortestPx * 0.5f)
                                val next = dragTilt.value + Offset(delta.x * factor, delta.y * factor)
                                val clamped = Offset(next.x.coerceIn(-1f, 1f), next.y.coerceIn(-1f, 1f))
                                scope.launch { dragTilt.snapTo(clamped) }
                            }
                        }
                    }
                }
        ) {
            // Far layer: artwork itself (up to 22 dp opposite tilt, no rotation, optional breathing drift)
            Image(
                painter = painterResource(id = artworkResId),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = zoom
                        scaleY = zoom
                        val x = (sensorTilt.value.x + dragTilt.value.x).coerceIn(-1f, 1f)
                        val y = (sensorTilt.value.y + dragTilt.value.y).coerceIn(-1f, 1f)
                        translationX = -x * farShiftPx
                        translationY = -y * farShiftPx + (breathingPhase * breathPx)
                    }
            )

            // Middle layer: subtle texture and soft face watermark (up to 12 dp shift)
            if (palette != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val x = (sensorTilt.value.x + dragTilt.value.x).coerceIn(-1f, 1f)
                            val y = (sensorTilt.value.y + dragTilt.value.y).coerceIn(-1f, 1f)
                            translationX = -x * middleShiftPx
                            translationY = -y * middleShiftPx
                        }
                ) {
                    SpecialTextureLayer(palette = palette, alpha = if (isAiko) 0.14f else 0.18f)
                    SpecialFaceBadge(
                        palette = palette,
                        diameterDp = 44,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 64.dp, end = 20.dp)
                            .alpha(0.28f)
                    )
                }
            }

            // Near layer: Ichiro spider below content layer (up to 6 dp shift, <= 6° 3D rotation)
            if (palette?.spiderRes != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val x = (sensorTilt.value.x + dragTilt.value.x).coerceIn(-1f, 1f)
                            val y = (sensorTilt.value.y + dragTilt.value.y).coerceIn(-1f, 1f)
                            translationX = -x * nearShiftPx
                            translationY = -y * nearShiftPx
                            rotationY = clampNearRotationDeg(x * NEAR_LAYER_MAX_ROTATION_DEG)
                            rotationX = clampNearRotationDeg(-y * NEAR_LAYER_MAX_ROTATION_DEG)
                            cameraDistance = 14f * density.density
                        }
                ) {
                    SpecialSpiderSticker(
                        palette = palette,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .offset(x = 18.dp, y = 76.dp)
                            .size(56.dp)
                            .alpha(0.32f)
                    )
                }
            }

            // Soft light sheen moving against tilt (alpha 0.13)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val x = (sensorTilt.value.x + dragTilt.value.x).coerceIn(-1f, 1f)
                        val y = (sensorTilt.value.y + dragTilt.value.y).coerceIn(-1f, 1f)
                        translationX = x * middleShiftPx * 1.5f
                        translationY = y * middleShiftPx * 1.5f
                    }
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color.Transparent, sheenColor, Color.Transparent),
                            start = Offset(0f, 0f),
                            end = Offset(widthPx.coerceAtLeast(1f), heightPx.coerceAtLeast(1f))
                        )
                    )
            )

            // Artwork scrim keeps artwork visible while lifting text contrast
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(scrimTop, Color.Transparent, Color.Transparent, scrimBottom)
                        )
                    )
            )
        }
    }
}

/**
 * Reads the device rotation sensor only while the screen is resumed and motion is active.
 * Uses SENSOR_DELAY_UI for battery-friendly smoothness.
 */
@Composable
fun rememberTiltOffset(
    enabled: Boolean,
    mode: SpecialMotionMode = SpecialMotionMode.WIDE
): State<Offset> {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val tilt = remember { mutableStateOf(Offset.Zero) }

    DisposableEffect(lifecycleOwner, enabled, mode) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor: Sensor? = if (!enabled || mode == SpecialMotionMode.OFF || sensorManager == null) {
            null
        } else {
            sensorManager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
                ?: sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        }
        val listener: TiltListener? = if (sensor == null) {
            null
        } else {
            TiltListener(tilt, currentDisplayRotation(context), mode)
        }

        fun start() {
            if (sensorManager != null && sensor != null && listener != null) {
                listener.recalibrate()
                sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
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

@Suppress("DEPRECATION")
private fun currentDisplayRotation(context: Context): Int =
    (context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)
        ?.defaultDisplay
        ?.rotation
        ?: Surface.ROTATION_0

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
    private val displayRotation: Int,
    private val mode: SpecialMotionMode
) : SensorEventListener {
    private val rotation = FloatArray(9)
    private val remapped = FloatArray(9)
    private val orientation = FloatArray(3)
    private var baseRoll = 0f
    private var basePitch = 0f
    private var calibrated = false
    private var smoothX = 0f
    private var smoothY = 0f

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
        smoothX = smoothTilt(smoothX, normalizeTilt(dRoll, mode))
        smoothY = smoothTilt(smoothY, normalizeTilt(dPitch, mode))
        target.value = Offset(smoothX, smoothY)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}

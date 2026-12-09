package co.znxdnd.echotalk.ui.theme

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import co.znxdnd.echotalk.R
import co.znxdnd.echotalk.data.personalization.AnimationLevel
import co.znxdnd.echotalk.data.personalization.PerformanceMode
import co.znxdnd.echotalk.data.personalization.PersonalizationManager
import co.znxdnd.echotalk.data.repository.AppTheme
import co.znxdnd.echotalk.ui.components.EchoAnimations

/** Tilt motion setting for the artwork themes. On by default. Needs no permission. */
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

internal const val MAX_TILT_RAD = 0.5f
internal const val TILT_SMOOTHING = 0.12f

/** Maps a tilt angle in radians to the range -1 to 1. */
internal fun normalizeTilt(radians: Float): Float = (radians / MAX_TILT_RAD).coerceIn(-1f, 1f)

/** Moves the current value a small step toward the target, so the motion stays smooth. */
internal fun smoothTilt(current: Float, target: Float): Float =
    current + (target - current) * TILT_SMOOTHING

/**
 * Resolves which background drawable to show for the active special theme.
 * Swaps Aiko to the horizontal cover drawing only on flip-phone small cover screens.
 */
fun resolveSpecialArtworkResId(
    theme: AppTheme,
    defaultArtworkResId: Int?,
    isFlipCoverScreen: Boolean
): Int? {
    if (defaultArtworkResId == null) return null
    return if (theme == AppTheme.SPECIAL_AIKO && isFlipCoverScreen) {
        R.drawable.special_aiko_cover
    } else {
        defaultArtworkResId
    }
}

/** True when tilt parallax should run under current motion, animation, and battery settings. */
@Composable
fun rememberSpecialTiltAllowed(): Boolean {
    val context = LocalContext.current
    LaunchedEffect(context) { SpecialThemeMotion.init(context) }
    val personalization = remember(context) { PersonalizationManager.getInstance(context) }
    val config by personalization.config.collectAsState()
    return SpecialThemeMotion.tiltEnabled.value &&
        !EchoAnimations.reduceMotionGlobal &&
        config.animationLevel != AnimationLevel.OFF &&
        config.performanceMode != PerformanceMode.BATTERY_SAVER
}

@Composable
fun SpecialArtworkBackground(
    artworkResId: Int,
    veilTop: Color,
    veilBottom: Color,
    modifier: Modifier = Modifier
) {
    val tiltAllowed = rememberSpecialTiltAllowed()
    val tilt = rememberTiltOffset(enabled = tiltAllowed)
    val density = LocalDensity.current
    val maxShiftX = with(density) { 14.dp.toPx() }
    val maxShiftY = with(density) { 10.dp.toPx() }

    Box(modifier = modifier.clipToBounds()) {
        Image(
            painter = painterResource(id = artworkResId),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = 1.12f
                    scaleY = 1.12f
                    translationX = -tilt.value.x * maxShiftX
                    translationY = -tilt.value.y * maxShiftY
                }
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(veilTop, veilBottom)))
        )
    }
}

private object TiltSensorHub {
    val tiltState: MutableState<Offset> = mutableStateOf(Offset.Zero)
    private var activeCount = 0
    private var sensorManager: SensorManager? = null
    private var listener: TiltListener? = null

    fun acquire(context: Context) {
        activeCount += 1
        if (activeCount != 1) return
        val manager = context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
            ?: manager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        if (manager != null && sensor != null) {
            val newListener = TiltListener(tiltState)
            sensorManager = manager
            listener = newListener
            manager.registerListener(newListener, sensor, SensorManager.SENSOR_DELAY_GAME)
        }
    }

    fun release() {
        if (activeCount <= 0) return
        activeCount -= 1
        if (activeCount == 0) {
            listener?.let { sensorManager?.unregisterListener(it) }
            listener = null
            sensorManager = null
            tiltState.value = Offset.Zero
        }
    }
}

/** Reads the device tilt only while at least one subscriber is resumed. Gives a value from -1 to 1 on each axis. */
@Composable
fun rememberTiltOffset(enabled: Boolean): State<Offset> {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val zeroState = remember { mutableStateOf(Offset.Zero) }

    DisposableEffect(lifecycleOwner, enabled) {
        var acquired = false

        fun start() {
            if (enabled && !acquired) {
                acquired = true
                TiltSensorHub.acquire(context)
            }
        }

        fun stop() {
            if (acquired) {
                acquired = false
                TiltSensorHub.release()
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
        if (enabled && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            start()
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            stop()
        }
    }
    return if (enabled) TiltSensorHub.tiltState else zeroState
}

private class TiltListener(private val target: MutableState<Offset>) : SensorEventListener {
    private val rotation = FloatArray(9)
    private val orientation = FloatArray(3)
    private var smoothX = 0f
    private var smoothY = 0f

    override fun onSensorChanged(event: SensorEvent) {
        SensorManager.getRotationMatrixFromVector(rotation, event.values)
        SensorManager.getOrientation(rotation, orientation)
        smoothX = smoothTilt(smoothX, normalizeTilt(orientation[2]))
        smoothY = smoothTilt(smoothY, normalizeTilt(orientation[1]))
        target.value = Offset(smoothX, smoothY)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}

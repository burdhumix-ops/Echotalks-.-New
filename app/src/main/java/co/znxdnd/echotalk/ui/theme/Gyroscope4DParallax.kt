package co.znxdnd.echotalk.ui.theme

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 4D gyroscope motion telemetry for volumetric live smoke & glass reflection:
 * - [tiltX], [tiltY]: horizontal & vertical normalized tilt [-1f..1f] (roll & pitch)
 * - [depthZ]: normalized forward/back pitch depth [-1f..1f] for Z-plane focal bloom
 * - [curlWarp]: 4th dimension — accumulated rotational curl displacement [-1f..1f]
 * - [energy]: damped motion impulse [0f..1f] that highlights smoke rim folds softly when tilted
 */
@Immutable
data class Gyroscope4DState(
    val tiltX: Float = 0f,
    val tiltY: Float = 0f,
    val depthZ: Float = 0f,
    val curlWarp: Float = 0f,
    val energy: Float = 0f
) {
    fun parallaxForDepth(depthMultiplier: Float): Offset =
        Offset(tiltX * depthMultiplier, tiltY * depthMultiplier)
}

internal object Gyro4DSpecs {
    const val MAX_TILT_RAD = 0.45f
    const val DEADZONE_RAD = 0.004f
    const val TILT_SMOOTHING = 0.085f
    const val DEPTH_SMOOTHING = 0.075f
    const val ENERGY_DECAY = 0.92f
    const val CURL_DECAY = 0.96f
    const val FAR_SHIFT_DP = 14f
    const val MID_SHIFT_DP = 28f
    const val NEAR_SHIFT_DP = 44f
}

private fun Float.finiteOrZero(): Float = if (isFinite()) this else 0f

internal fun applyGyro4DDeadzone(radians: Float): Float {
    val safe = radians.finiteOrZero()
    return if (abs(safe) < Gyro4DSpecs.DEADZONE_RAD) 0f else safe
}

internal fun normalizeGyroAxis(radians: Float, maxRad: Float = Gyro4DSpecs.MAX_TILT_RAD): Float {
    if (!radians.isFinite() || !maxRad.isFinite() || maxRad <= 0f) return 0f
    return (radians / maxRad).coerceIn(-1f, 1f)
}

internal fun wrapAngleDiff(a: Float, b: Float): Float {
    if (!a.isFinite() || !b.isFinite()) return 0f
    return atan2(sin(a - b), cos(a - b)).finiteOrZero()
}

internal fun smoothGyro4DStep(
    current: Gyroscope4DState,
    targetTiltX: Float,
    targetTiltY: Float,
    targetDepthZ: Float,
    angularImpulse: Float = 0f
): Gyroscope4DState {
    val curX = current.tiltX.finiteOrZero().coerceIn(-1f, 1f)
    val curY = current.tiltY.finiteOrZero().coerceIn(-1f, 1f)
    val curZ = current.depthZ.finiteOrZero().coerceIn(-1f, 1f)
    val curCurl = current.curlWarp.finiteOrZero().coerceIn(-1f, 1f)
    val curEnergy = current.energy.finiteOrZero().coerceIn(0f, 1f)

    val safeTargetX = targetTiltX.finiteOrZero().coerceIn(-1f, 1f)
    val safeTargetY = targetTiltY.finiteOrZero().coerceIn(-1f, 1f)
    val safeTargetZ = targetDepthZ.finiteOrZero().coerceIn(-1f, 1f)
    val safeOmega = angularImpulse.finiteOrZero().coerceIn(0f, 10f)

    val nextX = (curX + (safeTargetX - curX) * Gyro4DSpecs.TILT_SMOOTHING).coerceIn(-1f, 1f)
    val nextY = (curY + (safeTargetY - curY) * Gyro4DSpecs.TILT_SMOOTHING).coerceIn(-1f, 1f)
    val nextZ = (curZ + (safeTargetZ - curZ) * Gyro4DSpecs.DEPTH_SMOOTHING).coerceIn(-1f, 1f)
    val deltaMag = sqrt((nextX - curX) * (nextX - curX) + (nextY - curY) * (nextY - curY))
    val combinedImpulse = (deltaMag * 4.5f + safeOmega * 0.25f).coerceIn(0f, 1f)
    val nextEnergy = maxOf(curEnergy * Gyro4DSpecs.ENERGY_DECAY, combinedImpulse).coerceIn(0f, 1f)
    val targetCurl = ((nextX * 0.55f - nextY * 0.35f) + combinedImpulse * 0.35f).coerceIn(-1f, 1f)
    val nextCurl = (curCurl * Gyro4DSpecs.CURL_DECAY + (targetCurl - curCurl) * 0.08f).coerceIn(-1f, 1f)
    return Gyroscope4DState(
        tiltX = nextX,
        tiltY = nextY,
        depthZ = nextZ,
        curlWarp = nextCurl,
        energy = nextEnergy
    )
}

internal fun readDisplayRotationSafe(context: Context): Int =
    runCatching {
        context.getSystemService(DisplayManager::class.java)
            ?.getDisplay(Display.DEFAULT_DISPLAY)
            ?.rotation
    }.getOrNull() ?: Surface.ROTATION_0

private fun remapGyroCoordinateMatrix(source: FloatArray, out: FloatArray, rotation: Int): FloatArray {
    val axes = when (rotation) {
        Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
        Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
        Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
        else -> return source
    }
    return if (SensorManager.remapCoordinateSystem(source, axes.first, axes.second, out)) out else source
}

/**
 * Lifecycle-aware 4D gyroscope observer for live smoke and glass reflections.
 * Uses GAME_ROTATION_VECTOR (fallback ROTATION_VECTOR) plus optional TYPE_GYROSCOPE angular energy
 * at SENSOR_DELAY_UI. Automatically pauses on background and clears to neutral when disabled.
 */
@Composable
fun rememberGyroscope4DState(enabled: Boolean): State<Gyroscope4DState> {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val state = remember { mutableStateOf(Gyroscope4DState()) }

    DisposableEffect(lifecycleOwner, enabled) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val rotationSensor = if (!enabled || sensorManager == null) null else {
            sensorManager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
                ?: sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        }
        val gyroSensor = if (!enabled || sensorManager == null) null else {
            sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
        }
        val listener = if (rotationSensor != null || gyroSensor != null) {
            Gyro4DSensorListener(state, readDisplayRotationSafe(context))
        } else {
            null
        }

        fun register() {
            if (sensorManager == null || listener == null) return
            listener.recalibrate()
            rotationSensor?.let { sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
            gyroSensor?.let { sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        }

        fun unregister() {
            if (sensorManager != null && listener != null) {
                sensorManager.unregisterListener(listener)
            }
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> register()
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> unregister()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (enabled && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            register()
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            unregister()
            state.value = Gyroscope4DState()
        }
    }
    return state
}

private class Gyro4DSensorListener(
    private val target: MutableState<Gyroscope4DState>,
    private val displayRotation: Int
) : SensorEventListener {
    private val rotation = FloatArray(9)
    private val remapped = FloatArray(9)
    private val orientation = FloatArray(3)
    private var baseRoll = 0f
    private var basePitch = 0f
    private var baseYaw = 0f
    private var calibrated = false
    @Volatile
    private var latestAngularImpulse = 0f

    fun recalibrate() {
        calibrated = false
        latestAngularImpulse = 0f
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_GYROSCOPE -> {
                val wx = event.values.getOrNull(0) ?: 0f
                val wy = event.values.getOrNull(1) ?: 0f
                val wz = event.values.getOrNull(2) ?: 0f
                val mag = sqrt(wx * wx + wy * wy + wz * wz)
                latestAngularImpulse = (mag / 3.2f).coerceIn(0f, 1f)
            }
            Sensor.TYPE_GAME_ROTATION_VECTOR,
            Sensor.TYPE_ROTATION_VECTOR -> {
                SensorManager.getRotationMatrixFromVector(rotation, event.values)
                val matrix = remapGyroCoordinateMatrix(rotation, remapped, displayRotation)
                SensorManager.getOrientation(matrix, orientation)
                val yaw = orientation[0]
                val pitch = orientation[1]
                val roll = orientation[2]
                if (!calibrated) {
                    baseYaw = yaw
                    basePitch = pitch
                    baseRoll = roll
                    calibrated = true
                }
                val dRoll = applyGyro4DDeadzone(wrapAngleDiff(roll, baseRoll))
                val dPitch = applyGyro4DDeadzone(wrapAngleDiff(pitch, basePitch))
                val dYaw = applyGyro4DDeadzone(wrapAngleDiff(yaw, baseYaw))
                val tx = normalizeGyroAxis(dRoll + dYaw * 0.25f)
                val ty = normalizeGyroAxis(dPitch)
                val tz = normalizeGyroAxis(dPitch * 0.7f - abs(dRoll) * 0.35f)
                val impulse = latestAngularImpulse
                latestAngularImpulse *= 0.6f
                target.value = smoothGyro4DStep(
                    current = target.value,
                    targetTiltX = tx,
                    targetTiltY = ty,
                    targetDepthZ = tz,
                    angularImpulse = impulse
                )
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}

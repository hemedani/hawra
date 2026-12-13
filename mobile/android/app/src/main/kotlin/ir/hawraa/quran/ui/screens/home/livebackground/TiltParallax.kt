package ir.hawraa.quran.ui.screens.home.livebackground

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.view.Surface
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import kotlin.math.atan2
import kotlin.math.sqrt

/**
 * Smoothed gyroscope tilt, in -1..1 on each axis. x is roll (side to side), y is pitch (forward and
 * back). Written by the sensor listener and read only inside draw/layer lambdas, so a moving phone
 * never recomposes the scene — it only redraws it.
 */
internal class TiltParallax {
    internal val x = mutableFloatStateOf(0f)
    internal val y = mutableFloatStateOf(0f)
}

/**
 * Whether the screen this is composed into is on top of the app right now.
 *
 * A sensor is a battery cost that a backgrounded screen has no use for: a scene or a wordmark that
 * nobody is looking at must not keep the gyroscope awake. Both the sea and Home's mark gate
 * their tilt on this.
 */
@Composable
internal fun rememberIsResumed(): Boolean {
    val owner = LocalLifecycleOwner.current
    var resumed by remember {
        mutableStateOf(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> resumed = true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> resumed = false
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(observer)
        resumed = owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    return resumed
}

/**
 * Wires [Sensor.TYPE_GAME_ROTATION_VECTOR] (falling back to the rotation vector, then to the raw
 * accelerometer's gravity direction) while [active]. It unregisters in `onDispose`, so leaving the
 * screen, backgrounding the app or turning motion off cannot leak a listener.
 *
 * The neutral point is captured on first sample and then re-centred slowly, because a reader holds
 * the phone at a steady angle for a long time — a fixed baseline captured once would drift away from
 * their posture and leave the scene permanently offset.
 */
@Composable
internal fun rememberTiltParallax(active: Boolean): TiltParallax {
    val context = LocalContext.current
    val geometry = LocalHawraaGeometry.current.liveSea
    val tilt = remember { TiltParallax() }

    DisposableEffect(active, context, geometry) {
        val manager = context.getSystemService(SensorManager::class.java)
        val sensor = manager?.let(::pickSensor)
        if (!active || manager == null || sensor == null) {
            tilt.x.floatValue = 0f
            tilt.y.floatValue = 0f
            onDispose { }
        } else {
            val listener = TiltListener(
                sensor = sensor,
                displayRotation = { context.currentDisplayRotation() },
                fullTiltRad = geometry.fullTiltRad,
                smoothing = geometry.tiltSmoothing,
                recenterSeconds = geometry.recenterSeconds,
                onTilt = { x, y ->
                    tilt.x.floatValue = x
                    tilt.y.floatValue = y
                },
            )
            val registered = manager.registerListener(
                listener,
                sensor,
                SensorManager.SENSOR_DELAY_GAME,
            )
            onDispose {
                if (registered) manager.unregisterListener(listener)
            }
        }
    }
    return tilt
}

private fun pickSensor(manager: SensorManager): Sensor? =
    manager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
        ?: manager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        ?: manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

private class TiltListener(
    private val sensor: Sensor,
    private val displayRotation: () -> Int,
    private val fullTiltRad: Float,
    private val smoothing: Float,
    private val recenterSeconds: Float,
    private val onTilt: (Float, Float) -> Unit,
) : SensorEventListener {

    private val accelerometer = sensor.type == Sensor.TYPE_ACCELEROMETER
    private val rotationMatrix = FloatArray(9)
    private val remapped = FloatArray(9)
    private val orientation = FloatArray(3)
    private val gravity = FloatArray(3)

    private var hasBaseline = false
    private var baselineRoll = 0.0
    private var baselinePitch = 0.0
    private var smoothRoll = 0.0
    private var smoothPitch = 0.0
    private var lastTimestamp = 0L

    override fun onSensorChanged(event: SensorEvent) {
        // Process at most ~30 Hz even though the sensor streams faster: below that the smoothing
        // coefficient assumes a fixed step, and above it the eye cannot see the difference.
        if (lastTimestamp != 0L && event.timestamp - lastTimestamp < FRAME_NANOS) return
        val dt = if (lastTimestamp == 0L) {
            FRAME_SECONDS
        } else {
            ((event.timestamp - lastTimestamp) / 1_000_000_000.0).coerceIn(0.0, 0.2)
        }
        lastTimestamp = event.timestamp

        val (roll, pitch) = if (accelerometer) {
            accelerometerAngles(event.values)
        } else {
            rotationVectorAngles(event.values)
        }
        if (roll.isNaN() || pitch.isNaN()) return

        if (!hasBaseline) {
            baselineRoll = roll
            baselinePitch = pitch
            smoothRoll = roll
            smoothPitch = pitch
            hasBaseline = true
        }

        // Let the neutral point follow a steady posture (tau ≈ 6–8 s) …
        val recenter = (dt / recenterSeconds).coerceIn(0.0, 1.0)
        baselineRoll += (roll - baselineRoll) * recenter
        baselinePitch += (pitch - baselinePitch) * recenter

        // … and low-pass the live reading so the result never jitters.
        smoothRoll += (roll - smoothRoll) * smoothing
        smoothPitch += (pitch - smoothPitch) * smoothing

        val nx = ((smoothRoll - baselineRoll) / fullTiltRad).coerceIn(-1.0, 1.0).toFloat()
        val ny = ((smoothPitch - baselinePitch) / fullTiltRad).coerceIn(-1.0, 1.0).toFloat()
        onTilt(nx, ny)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun rotationVectorAngles(values: FloatArray): Pair<Double, Double> {
        SensorManager.getRotationMatrixFromVector(rotationMatrix, values)
        remapForDisplay(rotationMatrix, remapped, displayRotation())
        SensorManager.getOrientation(remapped, orientation)
        // orientation = [azimuth, pitch, roll]
        return orientation[2].toDouble() to orientation[1].toDouble()
    }

    /**
     * Gravity fallback for devices with no rotation vector at all. It is only honest when the phone
     * is roughly upright (how people read); a flat phone is degenerate, which is why this is the
     * last resort and not the first choice.
     */
    private fun accelerometerAngles(values: FloatArray): Pair<Double, Double> {
        val alpha = 0.15f
        for (i in 0 until 3) gravity[i] += alpha * (values[i] - gravity[i])
        val gx = gravity[0]
        val gy = gravity[1]
        val gz = gravity[2]
        if (sqrt(gx * gx + gy * gy + gz * gz) < 0.1f) return Double.NaN to Double.NaN
        val rawRoll = atan2(gx.toDouble(), gy.toDouble())
        val rawPitch = atan2(gz.toDouble(), gy.toDouble())
        return when (displayRotation()) {
            Surface.ROTATION_90 -> -rawPitch to rawRoll
            Surface.ROTATION_180 -> -rawRoll to -rawPitch
            Surface.ROTATION_270 -> rawPitch to -rawRoll
            else -> rawRoll to rawPitch
        }
    }

    private companion object {
        const val FRAME_NANOS = 33_000_000L
        const val FRAME_SECONDS = 0.033
    }
}

/**
 * Remaps the rotation matrix into the current *screen* orientation before `getOrientation`, so that
 * "roll" is always the screen's left-right axis and "pitch" its vertical axis, in every orientation.
 */
private fun remapForDisplay(src: FloatArray, dst: FloatArray, rotation: Int) {
    when (rotation) {
        Surface.ROTATION_90 -> SensorManager.remapCoordinateSystem(
            src,
            SensorManager.AXIS_Y,
            SensorManager.AXIS_MINUS_X,
            dst,
        )
        Surface.ROTATION_180 -> SensorManager.remapCoordinateSystem(
            src,
            SensorManager.AXIS_MINUS_X,
            SensorManager.AXIS_MINUS_Y,
            dst,
        )
        Surface.ROTATION_270 -> SensorManager.remapCoordinateSystem(
            src,
            SensorManager.AXIS_MINUS_Y,
            SensorManager.AXIS_X,
            dst,
        )
        else -> System.arraycopy(src, 0, dst, 0, 9)
    }
}

@Suppress("DEPRECATION")
private fun Context.currentDisplayRotation(): Int =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        display.rotation
    } else {
        getSystemService(WindowManager::class.java)?.defaultDisplay?.rotation ?: Surface.ROTATION_0
    }

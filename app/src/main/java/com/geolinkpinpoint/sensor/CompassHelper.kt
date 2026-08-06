package com.geolinkpinpoint.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class CompassState(
    val azimuth: Float = 0f,
    val isAvailable: Boolean = false,
    val needsCalibration: Boolean = false
)

/**
 * Converts a magnetic-north [magneticAzimuth] to a true-north heading by adding the local
 * magnetic [declinationDegrees] (positive east, negative west), normalized to [0, 360).
 *
 * Uses a floored modulo so a negative declination near north (e.g. 2 - 5) wraps to 357
 * instead of going negative.
 */
fun trueHeading(magneticAzimuth: Float, declinationDegrees: Float): Float =
    (((magneticAzimuth + declinationDegrees) % 360f) + 360f) % 360f

class CompassHelper(context: Context) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val magnetometer = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

    private val _compassState = MutableStateFlow(CompassState())
    val compassState: StateFlow<CompassState> = _compassState.asStateFlow()

    private var gravity: FloatArray? = null
    private var geomagnetic: FloatArray? = null
    private var currentAzimuth = 0f
    private var lastEmitTimeNanos = 0L
    private var magnetometerUnreliable = false

    private val alpha = 0.15f

    /**
     * Current display rotation ([Surface.ROTATION_0] .. [Surface.ROTATION_270]), set by the
     * UI layer. The sensor azimuth is relative to the device's natural (portrait) axis;
     * this drives a [SensorManager.remapCoordinateSystem] so the heading tracks the top of
     * the screen in landscape and reverse orientations too.
     */
    var displayRotation: Int = Surface.ROTATION_0

    private companion object {
        const val THROTTLE_INTERVAL_NS = 50_000_000L // 50ms
    }

    val isAvailable: Boolean
        get() = accelerometer != null && magnetometer != null

    fun start() {
        if (accelerometer != null && magnetometer != null) {
            lastEmitTimeNanos = 0L
            sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI)
            sensorManager.registerListener(this, magnetometer, SensorManager.SENSOR_DELAY_UI)
            _compassState.value = _compassState.value.copy(isAvailable = true)
        }
    }

    fun stop() {
        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> gravity = lowPass(event.values, gravity)
            Sensor.TYPE_MAGNETIC_FIELD -> geomagnetic = lowPass(event.values, geomagnetic)
        }

        val g = gravity ?: return
        val m = geomagnetic ?: return

        val rotationMatrix = FloatArray(9)
        val inclinationMatrix = FloatArray(9)

        if (SensorManager.getRotationMatrix(rotationMatrix, inclinationMatrix, g, m)) {
            val orientation = FloatArray(3)
            SensorManager.getOrientation(remapForDisplayRotation(rotationMatrix), orientation)
            val azimuthDegrees = ((Math.toDegrees(orientation[0].toDouble()).toFloat()) + 360) % 360
            currentAzimuth = azimuthDegrees

            val now = System.nanoTime()
            if (now - lastEmitTimeNanos >= THROTTLE_INTERVAL_NS) {
                lastEmitTimeNanos = now
                _compassState.value = CompassState(
                    azimuth = currentAzimuth,
                    isAvailable = true,
                    needsCalibration = magnetometerUnreliable
                )
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        if (sensor?.type == Sensor.TYPE_MAGNETIC_FIELD) {
            magnetometerUnreliable = accuracy == SensorManager.SENSOR_STATUS_UNRELIABLE
            _compassState.value = _compassState.value.copy(needsCalibration = magnetometerUnreliable)
        }
    }

    /**
     * Remaps [rotationMatrix] from the device's natural orientation into the current
     * display orientation so that azimuth 0 means "top of the screen points north".
     */
    private fun remapForDisplayRotation(rotationMatrix: FloatArray): FloatArray {
        val (axisX, axisY) = when (displayRotation) {
            Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
            Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
            Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
            else -> return rotationMatrix
        }
        val remapped = FloatArray(9)
        SensorManager.remapCoordinateSystem(rotationMatrix, axisX, axisY, remapped)
        return remapped
    }

    private fun lowPass(input: FloatArray, output: FloatArray?): FloatArray {
        if (output == null) return input.copyOf()
        return FloatArray(input.size) { i ->
            output[i] + alpha * (input[i] - output[i])
        }
    }
}

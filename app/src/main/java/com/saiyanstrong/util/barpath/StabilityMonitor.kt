package com.saiyanstrong.util.barpath

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.saiyanstrong.domain.util.PhoneTilt
import com.saiyanstrong.domain.util.angularVelocityMagnitude

/**
 * Gyroscope + gravity listener driving the "hold still" and "phone tilted" hints on the camera screen — separate from
 * [BarPathVideoRecorder]'s own gyro listener, which only runs during an active recording (for
 * offline shake compensation, a different concern with a different lifecycle). This one runs
 * for as long as the camera preview is visible, independent of whether recording has started.
 *
 * `SENSOR_DELAY_UI` (not `SENSOR_DELAY_FASTEST`) — this only drives a UI hint, not a precision
 * measurement, so there's no reason to burn extra CPU/battery sampling faster than the eye can see.
 *
 * Callbacks land on the thread [start] was called from (no Handler specified) — call from the
 * main/Compose thread and it's safe to update Compose state directly from the callbacks. A phone without
 * one of the sensors never gets that callback.
 */
class StabilityMonitor(
    private val onMagnitudeChanged: (Float) -> Unit,
    private val onTiltChanged: (PhoneTilt) -> Unit
) : SensorEventListener {

    private var sensorManager: SensorManager? = null

    fun start(context: Context) {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return
        sensorManager = manager
        val sensor = manager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
            ?: manager.getDefaultSensor(Sensor.TYPE_GYROSCOPE_UNCALIBRATED)
        val gravity = manager.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        listOfNotNull(sensor, gravity).forEach { manager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) }
    }

    fun stop() {
        sensorManager?.unregisterListener(this)
        sensorManager = null
    }

    override fun onSensorChanged(event: SensorEvent) {
        val (x, y, z) = event.values
        when (event.sensor.type) {
            Sensor.TYPE_GRAVITY, Sensor.TYPE_ACCELEROMETER ->
                PhoneTilt.fromGravity(x.toDouble(), y.toDouble(), z.toDouble())?.let(onTiltChanged)
            else -> onMagnitudeChanged(angularVelocityMagnitude(x, y, z))
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}

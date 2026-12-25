package com.saiyanstrong.util.barpath

import android.content.Context
import android.util.Log
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import java.io.File
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import com.saiyanstrong.domain.util.CameraInUse
import com.saiyanstrong.domain.util.GravityTimeline
import com.saiyanstrong.domain.util.GyroTimeline
import kotlin.math.abs

/**
 * Thin CameraX wrapper: bind preview + video capture to a [PreviewView], record silently (no
 * audio — one less permission, and audio isn't used for anything here) to a cache file. Not
 * tested against a real device this session — CameraX's binding/lifecycle behavior is exactly
 * the kind of thing that needs a real phone to confirm.
 */
class BarPathVideoRecorder {

    private var videoCapture: VideoCapture<Recorder>? = null
    private var activeRecording: Recording? = null
    private var starter: CameraStarter? = null
    /** The view the camera is for; null = nobody wants it. */
    private var shownIn: PreviewView? = null

    /** The lens, size and frame rate of the running camera; null before the first picture. */
    private var cameraInUse: CameraInUse? = null

    private var sensorManager: SensorManager? = null
    private var gyroSensor: Sensor? = null
    private var gyroListener: SensorEventListener? = null
    private var currentGyroTimeline: GyroTimeline? = null

    /** How the phone was held during the last recording; null when it has no gravity or motion sensor. */
    var gravity: GravityTimeline? = null
        private set
    private var gravityListener: SensorEventListener? = null

    private var cumulativeGyroX = 0.0
    private var cumulativeGyroY = 0.0
    private var lastGyroTimestampNs = 0L

    /**
     * Starts the camera ([CameraStarter]). Async: [onReady] fires with the first frame, so the UI can keep RECORD disabled
     * until then (a camera without a picture records nothing). [onFailed] = no picture, and why.
     */
    fun bindCamera(
        context: Context,
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        onReady: (CameraInUse) -> Unit,
        onFailed: (CameraProblem) -> Unit,
    ) {
        shownIn = previewView
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            if (shownIn !== previewView) return@addListener // closed meanwhile
            try {
                starter?.stop()
                videoCapture = null
                cameraInUse = null
                starter = CameraStarter(
                    context, providerFuture.get(), lifecycleOwner, previewView,
                    onReady = { capture, inUse -> videoCapture = capture; cameraInUse = inUse; onReady(inUse) },
                    onFailed = onFailed
                ).also { it.start() }
            } catch (t: Throwable) {
                // Last-resort guard: nothing on the camera provider callback may crash the app.
                Log.e("BarPathVideoRecorder", "Camera setup failed", t)
                onFailed(CameraProblem("Setup: ${(t.cause ?: t).javaClass.simpleName}"))
            }
        }, ContextCompat.getMainExecutor(context))
    }

    /** [previewView] is gone: frees the camera, unless another view has it by now. */
    fun release(previewView: PreviewView) {
        if (shownIn !== previewView) return
        shownIn = null
        starter?.stop()
        starter = null
        videoCapture = null
    }

    fun startRecording(context: Context, onFinalized: (path: String?, gyroTimeline: GyroTimeline?, camera: CameraInUse?, videoStartUptimeNs: Long, errorDetail: String?) -> Unit) {
      try {
        val capture = videoCapture ?: run { onFinalized(null, null, null, 0L, "camera not ready (bind incomplete)"); return }
        val outputDir = File(context.cacheDir, "bar_path").apply { mkdirs() }
        val outputFile = File(outputDir, "recording_${System.currentTimeMillis()}.mp4")

        startGravity(context)

        // Gyro capture is strictly optional (nothing reads it yet; kept for camera-motion work). At
        // SENSOR_DELAY_FASTEST it needs HIGH_SAMPLING_RATE_SENSORS (declared in the manifest on 12+),
        // but a device that still rejects it (or has no gyro) must NOT block recording.
        try {
            sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
            gyroSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE_UNCALIBRATED)
                ?: sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

            currentGyroTimeline = GyroTimeline()
            cumulativeGyroX = 0.0
            cumulativeGyroY = 0.0
            lastGyroTimestampNs = 0L

            gyroListener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    if (lastGyroTimestampNs != 0L) {
                        val dt = (event.timestamp - lastGyroTimestampNs) / 1e9
                        cumulativeGyroX += event.values[0] * dt
                        cumulativeGyroY += event.values[1] * dt
                        currentGyroTimeline?.addSample(event.timestamp, cumulativeGyroX, cumulativeGyroY)
                    }
                    lastGyroTimestampNs = event.timestamp
                }
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
            }
            gyroSensor?.let {
                sensorManager?.registerListener(gyroListener, it, SensorManager.SENSOR_DELAY_FASTEST)
            }
        } catch (t: Throwable) {
            Log.w("BarPathVideoRecorder", "Gyro capture unavailable; recording without shake compensation", t)
            runCatching { gyroListener?.let { sensorManager?.unregisterListener(it) } }
            gyroListener = null
            currentGyroTimeline = null
        }

        var videoStartUptimeNs = 0L

        activeRecording = capture.output
            .prepareRecording(context, FileOutputOptions.Builder(outputFile).build())
            .start(ContextCompat.getMainExecutor(context)) { event ->
                if (event is VideoRecordEvent.Start) {
                    videoStartUptimeNs = SystemClock.elapsedRealtimeNanos()
                }
                if (event is VideoRecordEvent.Finalize) {
                    stopGravity()
                    val timeline = currentGyroTimeline
                    gyroListener?.let { sensorManager?.unregisterListener(it) }
                    gyroListener = null
                    currentGyroTimeline = null

                    if (event.hasError()) {
                        val detail = describeRecordError(event.error, event.cause)
                        Log.e("BarPathVideoRecorder", "Recording error: $detail", event.cause)
                        outputFile.delete()
                        onFinalized(null, null, null, 0L, detail)
                    } else {
                        onFinalized(outputFile.absolutePath, timeline, cameraInUse, videoStartUptimeNs, null)
                    }
                }
            }
      } catch (t: Throwable) {
        // Record start can throw on device (codec/camera state) — never crash; reset and report.
        Log.e("BarPathVideoRecorder", "startRecording failed", t)
        stopGravity()
        gyroListener?.let { sensorManager?.unregisterListener(it) }
        gyroListener = null
        currentGyroTimeline = null
        onFinalized(null, null, null, 0L, "start failed: ${t.javaClass.simpleName} ${t.message ?: ""}".trim())
      }
    }

    /** Optional like the gyro: without it the video is recorded all the same, only not corrected for lean. */
    private fun startGravity(context: Context) {
        stopGravity()
        gravity = null
        runCatching {
            val manager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
            val sensor = manager.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
            val timeline = GravityTimeline()
            val listener = object : SensorEventListener {
                // The same clock as the video's start time; some phones stamp sensor events with another one.
                override fun onSensorChanged(event: SensorEvent) = timeline.add(
                    SystemClock.elapsedRealtimeNanos(),
                    event.values[0].toDouble(), event.values[1].toDouble(), event.values[2].toDouble()
                )
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
            }
            sensorManager = manager
            manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
            gravityListener = listener
            gravity = timeline
        }.onFailure { Log.w("BarPathVideoRecorder", "Gravity capture unavailable; no lean correction", it) }
    }

    private fun stopGravity() {
        gravityListener?.let { listener -> runCatching { sensorManager?.unregisterListener(listener) } }
        gravityListener = null
    }

    /** Turns a CameraX [VideoRecordEvent.Finalize] error code into a short human-readable reason,
     * so the UI can show WHY a recording failed instead of a generic message — the only diagnostic
     * available without USB logcat access. */
    private fun describeRecordError(error: Int, cause: Throwable?): String {
        val name = when (error) {
            VideoRecordEvent.Finalize.ERROR_INSUFFICIENT_STORAGE -> "not enough storage"
            VideoRecordEvent.Finalize.ERROR_FILE_SIZE_LIMIT_REACHED -> "file size limit"
            VideoRecordEvent.Finalize.ERROR_INVALID_OUTPUT_OPTIONS -> "invalid output options"
            VideoRecordEvent.Finalize.ERROR_ENCODING_FAILED -> "encoding failed"
            VideoRecordEvent.Finalize.ERROR_RECORDER_ERROR -> "recorder error"
            VideoRecordEvent.Finalize.ERROR_NO_VALID_DATA -> "no valid data (clip too short?)"
            VideoRecordEvent.Finalize.ERROR_SOURCE_INACTIVE -> "the camera stopped, for example because of a call or because you left the app"
            VideoRecordEvent.Finalize.ERROR_DURATION_LIMIT_REACHED -> "duration limit"
            VideoRecordEvent.Finalize.ERROR_RECORDING_GARBAGE_COLLECTED -> "recording was garbage-collected"
            else -> "unknown"
        }
        val causeMsg = cause?.message?.takeIf { it.isNotBlank() }?.let { " — $it" } ?: ""
        return "code $error: $name$causeMsg"
    }

    fun stopRecording() {
        runCatching { activeRecording?.stop() }
        activeRecording = null
        stopGravity()
        gyroListener?.let { runCatching { sensorManager?.unregisterListener(it) } }
        gyroListener = null
    }
}

/**
 * The frame rate range (lowest to highest fps) to record with: up to 60 fps, preferring one that may slow down
 * to 30 in a dim gym; else a steady 30. Null = none of [ranges] fits, leave it to the phone.
 */
internal fun chooseFrameRate(ranges: List<Pair<Int, Int>>): Pair<Int, Int>? = ranges
    .filter { (lowest, highest) -> lowest <= highest && highest in 30..60 }
    .minWithOrNull(compareBy({ -it.second }, { abs(it.first - 30) }))

package com.saiyanstrong.util.barpath

import android.content.Context
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.util.Range
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.CameraSelector
import androidx.camera.core.DynamicRange
import androidx.camera.core.ExtendableBuilder
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.VideoCapture
import androidx.camera.view.PreviewView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import com.saiyanstrong.domain.util.BackLens
import com.saiyanstrong.domain.util.CameraInUse
import com.saiyanstrong.domain.util.mainLenses
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Starts preview and video on the phone's main lens. CameraX's default back camera is the ultra-wide one on some phones,
 * and that lens bends the picture. Each way to start is tried in turn: the main lens fixed in place, the same camera
 * without fixing it, then the default camera, each at 1080p with up to 60 fps, then 30. A way that fails, or that
 * shows no picture in time, is skipped; the last one is the plain default camera, so recording always works.
 *
 * Main thread only.
 *
 * @param onReady a camera is running, recording can start.
 * @param onCameraInUse the lens, size and frame rate really in use; again when one of them changes.
 */
@OptIn(ExperimentalCamera2Interop::class)
internal class CameraStarter(
    context: Context,
    private val provider: ProcessCameraProvider,
    private val lifecycleOwner: LifecycleOwner,
    private val previewView: PreviewView,
    private val onReady: (VideoCapture<Recorder>) -> Unit,
    private val onCameraInUse: (CameraInUse) -> Unit,
    private val onFailed: () -> Unit,
) {
    /** @param quality null = whatever the phone can do. */
    private data class CameraTry(
        val cameraId: String?, val physicalId: String?, val selector: CameraSelector,
        val quality: Quality?, val frameRate: Pair<Int, Int>?,
    )

    private val cameraManager = context.getSystemService(CameraManager::class.java)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var tries: List<CameraTry> = emptyList()
    private var watcher: FrameWatcher? = null
    private var timeouts = 0

    fun start() {
        tries = buildTries()
        tryFrom(0)
    }

    /** No more tries and no more news; the camera itself stops with the screen. */
    fun stop() {
        watcher = null
        mainHandler.removeCallbacksAndMessages(null)
    }

    private fun buildTries(): List<CameraTry> {
        val defaultId = runCatching {
            Camera2CameraInfo.from(CameraSelector.DEFAULT_BACK_CAMERA.filter(provider.availableCameraInfos).first()).cameraId
        }.getOrNull()
        val lastTry = CameraTry(defaultId, null, CameraSelector.DEFAULT_BACK_CAMERA, quality = null, frameRate = null)
        return runCatching {
            val cameras = provider.availableCameraInfos.associateBy { Camera2CameraInfo.from(it).cameraId }
            val lenses = cameras.keys.flatMap { cameraManager.readBackLenses(it) }
            Log.i(TAG, "Default camera $defaultId, back lenses: " + lenses.joinToString { "${it.cameraId}/${it.physicalId} ${it.equivalentMm?.roundToInt()} mm" })
            val sources = mainLenses(lenses).take(2).flatMap { listOf(it.cameraId to it.physicalId, it.cameraId to null) } + (defaultId to null)
            sources.distinct().flatMap { (cameraId, physicalId) ->
                val camera = cameras[cameraId] ?: return@flatMap emptyList()
                val supported = Recorder.getVideoCapabilities(camera).getSupportedQualities(DynamicRange.SDR)
                val quality = QUALITIES.firstOrNull { it in supported } ?: return@flatMap emptyList()
                val rates = camera.supportedFrameRateRanges.map { it.lower to it.upper }
                listOf(chooseFrameRate(rates), chooseFrameRate(rates.filter { (_, highest) -> highest <= 30 })).distinct()
                    .map { CameraTry(cameraId, physicalId, camera.cameraSelector, quality, it) }
            }
        }.onFailure { Log.w(TAG, "Couldn't look through the lenses", it) }.getOrDefault(emptyList()) + lastTry
    }

    private fun tryFrom(index: Int) {
        stop()
        val current = tries.getOrNull(index) ?: return onFailed()
        val isLast = index == tries.lastIndex
        val frameWatcher = FrameWatcher(current)
        val capture = try {
            bind(current, frameWatcher)
        } catch (e: Exception) {
            Log.w(TAG, "Camera try failed: $current", e)
            return tryFrom(index + 1)
        }
        watcher = frameWatcher
        if (isLast) {
            onReady(capture)
        } else {
            frameWatcher.onPicture = { onReady(capture) }
            waitForPicture(index, frameWatcher)
        }
    }

    private fun waitForPicture(index: Int, frameWatcher: FrameWatcher) {
        mainHandler.postDelayed({
            when {
                frameWatcher.hasPicture -> Unit
                // In the background no camera runs, that says nothing about this one.
                !lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) -> waitForPicture(index, frameWatcher)
                else -> {
                    Log.w(TAG, "No picture in time: ${tries[index]}")
                    timeouts++
                    tryFrom(if (timeouts >= MAX_TIMEOUTS) tries.lastIndex else index + 1)
                }
            }
        }, PICTURE_TIMEOUT_MS)
    }

    private fun bind(current: CameraTry, frameWatcher: FrameWatcher): VideoCapture<Recorder> {
        val recorder = Recorder.Builder().setQualitySelector(current.quality?.let { QualitySelector.from(it) } ?: ANY_QUALITY).build()
        // The preview has the video's shape, or it would show more or less than what is recorded.
        val previewBuilder = Preview.Builder().setResolutionSelector(WIDE_PICTURE).setPreviewStabilizationEnabled(false)
        // Stabilisation moves and crops the picture, which reads as bar movement.
        val captureBuilder = VideoCapture.Builder(recorder).setVideoStabilizationEnabled(false)
        current.frameRate?.let { (lowest, highest) -> captureBuilder.setTargetFrameRate(Range(lowest, highest)) }
        Camera2Interop.Extender(previewBuilder).setSessionCaptureCallback(frameWatcher)
        current.physicalId?.let { fixLens(previewBuilder, it); fixLens(captureBuilder, it) }

        val preview = previewBuilder.build().also { it.surfaceProvider = previewView.surfaceProvider }
        val capture = captureBuilder.build()
        provider.unbindAll()
        provider.bindToLifecycle(lifecycleOwner, current.selector, preview, capture).cameraControl.setZoomRatio(1f)
        return capture
    }

    private fun <T> fixLens(builder: ExtendableBuilder<T>, physicalId: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) Camera2Interop.Extender(builder).setPhysicalCameraId(physicalId)
    }

    /** Reads from the frames that come in which lens and frame rate are really used. */
    private inner class FrameWatcher(private val current: CameraTry) : CameraCaptureSession.CaptureCallback() {
        // Main thread.
        var hasPicture = false
        var onPicture: () -> Unit = {}

        // Camera thread.
        private var countStartNs = 0L
        private var frames = 0
        private var framesPerSecond: Int? = null
        private var lens: BackLens? = null
        private var lensId: String? = null
        private var lastSent: CameraInUse? = null

        override fun onCaptureCompleted(session: CameraCaptureSession, request: CaptureRequest, result: TotalCaptureResult) {
            val atNs = result.get(CaptureResult.SENSOR_TIMESTAMP) ?: 0L
            if (lastSent != null && ++frames < FRAMES_PER_COUNT) return
            if (lastSent != null && atNs > countStartNs) {
                val counted = (frames * 1e9 / (atNs - countStartNs)).roundToInt()
                // One more or less is only noise.
                if (framesPerSecond?.let { abs(it - counted) < 2 } != true) framesPerSecond = counted
            }
            countStartNs = atNs
            frames = 0

            val physicalId = usedPhysicalId(result)
            if (lens == null || physicalId != lensId) {
                lensId = physicalId
                lens = current.cameraId?.let { id -> physicalId?.let { cameraManager.readLens(id, it) } ?: cameraManager.readLens(id, null) }
            }
            val inUse = CameraInUse(lens, HEIGHTS_PX[current.quality], framesPerSecond)
            if (inUse == lastSent) return
            lastSent = inUse
            Log.i(TAG, "Camera in use: ${inUse.details()}, asked for lens ${current.physicalId}")
            mainHandler.post {
                if (watcher !== this) return@post
                onCameraInUse(inUse)
                if (!hasPicture) {
                    hasPicture = true
                    onPicture()
                }
            }
        }

        /** The lens inside a combined camera; null for a simple camera or when the phone doesn't tell. */
        private fun usedPhysicalId(result: TotalCaptureResult): String? {
            val asked = current.physicalId
            return when {
                // The phone lists the lenses that were asked for by name here, and only those.
                asked != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && asked in result.physicalCameraResults -> asked
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> result.get(CaptureResult.LOGICAL_MULTI_CAMERA_ACTIVE_PHYSICAL_ID)
                else -> null
            }
        }
    }

    private companion object {
        const val TAG = "BarPathCamera"
        const val PICTURE_TIMEOUT_MS = 3_000L
        /** After this many tries without a picture: straight to the default camera. */
        const val MAX_TIMEOUTS = 2
        const val FRAMES_PER_COUNT = 30

        val QUALITIES = listOf(Quality.FHD, Quality.HD, Quality.SD)
        val HEIGHTS_PX = mapOf(Quality.FHD to 1080, Quality.HD to 720, Quality.SD to 480)
        val ANY_QUALITY: QualitySelector = QualitySelector.fromOrderedList(QUALITIES, FallbackStrategy.lowerQualityOrHigherThan(Quality.SD))
        val WIDE_PICTURE: ResolutionSelector = ResolutionSelector.Builder()
            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY)
            .setResolutionStrategy(ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY)
            .build()
    }
}

package com.saiyanstrong.util.barpath

import android.content.Context
import android.hardware.camera2.CameraManager
import android.util.Log
import android.util.Range
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraInfo
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraState
import androidx.camera.core.DynamicRange
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.VideoCapture
import androidx.camera.view.PreviewView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.asFlow
import androidx.lifecycle.lifecycleScope
import com.saiyanstrong.domain.util.CameraInUse
import com.saiyanstrong.domain.util.betterThanDefault
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Why there is no picture. [details] says what each try ended with. [isTurnedOff] = camera error 5: "Sensors off" is on
 * or the phone's rules forbid the camera. With only "Camera access" off most phones give a black picture and no error.
 */
data class CameraProblem(val details: String, val isTurnedOff: Boolean = false)

private const val TURNED_OFF = "error ${CameraState.ERROR_CAMERA_DISABLED}"

/**
 * Starts preview and video on the back camera. Try 1 is the plain CameraX way with the preview in the video's shape and
 * stabilisation off. No picture in time, or an error: the camera is closed first, then try 2 is the plain way without
 * those extras, exactly as in v0.124.0. There are no other tries.
 *
 * The black picture in v0.125.0 and v0.126.0 was "Sensors off" on the phone (camera error 5), not this code. Two things
 * v0.125.0 did stay out to keep it simple, neither was the cause: a resolution strategy for the preview (it switches off
 * CameraX's 1080p limit, so the phone can be asked for its biggest picture) and `setPhysicalCameraId`.
 *
 * Main thread only.
 *
 * @param onReady the first frame is on the screen, recording can start.
 * @param onFailed no picture after both tries.
 */
@OptIn(ExperimentalCamera2Interop::class)
@kotlin.OptIn(ExperimentalCoroutinesApi::class)
internal class CameraStarter(
    context: Context,
    private val provider: ProcessCameraProvider,
    private val lifecycleOwner: LifecycleOwner,
    private val previewView: PreviewView,
    private val onReady: (VideoCapture<Recorder>, CameraInUse) -> Unit,
    private val onFailed: (CameraProblem) -> Unit,
) {
    private class BoundCamera(val camera: Camera, val capture: VideoCapture<Recorder>, val maxFramesPerSecond: Int?)

    private val cameraManager = context.getSystemService(CameraManager::class.java)
    private var job: Job? = null

    fun start() {
        job = lifecycleOwner.lifecycleScope.launch {
            val problems = mutableListOf<String>()
            for (number in 1..2) {
                val selector = if (number == 1) mainCamera() else CameraSelector.DEFAULT_BACK_CAMERA
                var bound: BoundCamera? = null
                val problem = try {
                    bound = bind(selector, hasExtras = number == 1)
                    problemOf(bound.camera)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Camera try $number failed", e)
                    e.javaClass.simpleName
                }
                if (bound != null && problem == null) {
                    val inUse = describe(bound)
                    Log.i(TAG, "Camera in use, try $number: ${inUse.details()}")
                    onReady(bound.capture, inUse)
                    return@launch
                }
                problems += "Try $number: camera ${idOf(selector)}, $problem"
                Log.w(TAG, "No picture. ${problems.last()}")
                provider.unbindAll()
                if (number == 1) bound?.let { waitUntilClosed(it.camera) }
            }
            onFailed(CameraProblem(problems.joinToString(" · "), isTurnedOff = problems.any { it.endsWith(TURNED_OFF) }))
        }
    }

    /** Frees the camera. */
    fun stop() {
        job?.cancel()
        provider.unbindAll()
    }

    /** The default back camera, unless its own values say that it isn't a main camera and another one is. */
    private fun mainCamera(): CameraSelector = runCatching {
        val cameras = provider.availableCameraInfos.associateBy { Camera2CameraInfo.from(it).cameraId }
        val default = idOf(CameraSelector.DEFAULT_BACK_CAMERA)?.let(cameraManager::readBackLens)
        betterThanDefault(default, cameras.keys.mapNotNull(cameraManager::readBackLens))?.let { cameras[it.cameraId]?.cameraSelector }
    }.getOrNull() ?: CameraSelector.DEFAULT_BACK_CAMERA

    private fun idOf(selector: CameraSelector): String? =
        runCatching { idOf(selector.filter(provider.availableCameraInfos).first()) }.getOrNull()

    private fun idOf(camera: CameraInfo): String = Camera2CameraInfo.from(camera).cameraId

    /** Without [hasExtras] this is the code of v0.124.0; keep it that way. */
    private fun bind(selector: CameraSelector, hasExtras: Boolean): BoundCamera {
        val previewBuilder = Preview.Builder()
        // The preview has the video's shape, or it would show more or less than what is recorded.
        if (hasExtras) previewBuilder.setResolutionSelector(WIDE_PICTURE).setPreviewStabilizationEnabled(false)
        val preview = previewBuilder.build().also { it.surfaceProvider = previewView.surfaceProvider }
        // Whatever the phone supports: a quality it can't record fails only when the video is finished.
        val recorder = Recorder.Builder()
            .setQualitySelector(QualitySelector.fromOrderedList(QUALITIES, FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)))
            .build()
        val frameRate = runCatching {
            val ranges = selector.filter(provider.availableCameraInfos).first().supportedFrameRateRanges
            chooseFrameRate(ranges.map { it.lower to it.upper })
        }.getOrNull()

        fun bindWith(rate: Pair<Int, Int>?): BoundCamera {
            val captureBuilder = VideoCapture.Builder(recorder)
            // Stabilisation moves and crops the picture, which reads as bar movement.
            if (hasExtras) captureBuilder.setVideoStabilizationEnabled(false)
            rate?.let { captureBuilder.setTargetFrameRate(Range(it.first, it.second)) }
            val capture = captureBuilder.build()
            provider.unbindAll()
            return BoundCamera(provider.bindToLifecycle(lifecycleOwner, selector, preview, capture), capture, rate?.second)
        }
        // A phone that can't combine this frame rate with 1080p still gets a camera.
        return try {
            bindWith(frameRate)
        } catch (e: IllegalArgumentException) {
            if (frameRate == null) throw e
            bindWith(null)
        }
    }

    /** Null once the first frame is on the screen; else what the camera says at its first error, or when the time is over. */
    private suspend fun problemOf(camera: Camera): String? {
        val state = camera.cameraInfo.cameraState
        val before = state.value // can still be the error of an earlier try
        val hasPicture = previewView.previewStreamState.asFlow().filter { it == PreviewView.StreamState.STREAMING }.map { true }
        val hasError = state.asFlow().filter { it !== before && it.error != null }.map { false }
        // No camera runs in the background, that says nothing about this one: the time starts again on the way back.
        return lifecycleOwner.lifecycle.currentStateFlow.map { it.isAtLeast(Lifecycle.State.STARTED) }.distinctUntilChanged()
            .transformLatest { isOnScreen ->
                if (isOnScreen) {
                    val isRunning = withTimeoutOrNull(PICTURE_TIMEOUT_MS) { merge(hasPicture, hasError).first() } == true
                    emit(if (isRunning) null else state.value.describe())
                }
            }.first()
    }

    private fun CameraState?.describe(): String =
        if (this == null) "no state" else "$type, " + (error?.let { "error ${it.code}" } ?: "no error")

    private suspend fun waitUntilClosed(camera: Camera) {
        withTimeoutOrNull(CLOSE_TIMEOUT_MS) { camera.cameraInfo.cameraState.asFlow().first { it.type == CameraState.Type.CLOSED } }
    }

    private fun describe(bound: BoundCamera): CameraInUse {
        val quality = runCatching {
            val supported = Recorder.getVideoCapabilities(bound.camera.cameraInfo).getSupportedQualities(DynamicRange.SDR)
            QUALITIES.firstOrNull { it in supported }
        }.getOrNull()
        return CameraInUse(cameraManager.readBackLens(idOf(bound.camera.cameraInfo)), HEIGHTS_PX[quality], bound.maxFramesPerSecond)
    }

    private companion object {
        const val TAG = "BarPathCamera"
        const val PICTURE_TIMEOUT_MS = 3_000L
        const val CLOSE_TIMEOUT_MS = 2_000L

        val QUALITIES = listOf(Quality.FHD, Quality.HD, Quality.SD)
        val HEIGHTS_PX = mapOf(Quality.FHD to 1080, Quality.HD to 720, Quality.SD to 480)
        /** Only the shape: with a resolution strategy as well, the preview is no longer limited to 1080p. */
        val WIDE_PICTURE: ResolutionSelector = ResolutionSelector.Builder()
            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY)
            .build()
    }
}

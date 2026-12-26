package com.saiyanstrong.presentation.screens.barpath

import androidx.lifecycle.SavedStateHandle
import com.saiyanstrong.domain.model.ClipCamera
import com.saiyanstrong.domain.model.ClipInfo
import com.saiyanstrong.domain.model.FilmedClip
import com.saiyanstrong.domain.model.SetLog
import com.saiyanstrong.domain.repository.PendingClipRepository
import com.saiyanstrong.domain.util.BackLens
import com.saiyanstrong.domain.util.CameraInUse
import com.saiyanstrong.domain.util.GravityTimeline
import com.saiyanstrong.presentation.screens.workout.kgText
import com.saiyanstrong.util.barpath.RecordingCache
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The set of the running workout that a video belongs to. */
class WorkoutClipSet(
    /** Null = it isn't there. */
    val find: suspend () -> SetLog?,
    /** Its video that isn't analysed yet (null = none), written to the workout's file when this returns. */
    val setClip: suspend (FilmedClip?) -> Unit
)

/** The page after STOP. [problem] = why the video couldn't be kept for later. */
data class FilmedUi(val lengthMs: Long, val sizeBytes: Long, val problem: String? = null)

/** Keeps the video of a set for later, and brings it back to be analysed. */
internal class ClipOpener(
    private val session: BarPathSession,
    private val scope: CoroutineScope,
    private val savedState: SavedStateHandle,
    private val clips: PendingClipRepository,
    private val recordingCache: RecordingCache,
    private val videoLoader: BarPathVideoLoader
) {
    private val _uiState = session.uiState
    /** Null = the video isn't of a set of the running workout. */
    var workoutSet: WorkoutClipSet? = null

    /** The clip behind the page after STOP; also there when Android closed the app meanwhile. */
    private var filmedFile: String?
        get() = savedState[FILMED_FILE]
        set(value) { savedState[FILMED_FILE] = value }

    /** The recording is there. It's safe before the user has to choose. */
    fun onFilmed(path: String, filmedMs: Long, lengthMs: Long) {
        _uiState.update {
            it.copy(step = CaptureStep.FILMED, videoPath = path, isKeepingClip = true, filmed = FilmedUi(lengthMs, File(path).length()))
        }
        this.filmedMs = filmedMs
        work { keep(path) }
    }

    private var filmedMs = 0L

    private suspend fun keep(path: String): Boolean {
        val state = _uiState.value
        val set = workoutSet?.find()
        if (set == null) { // no set to keep it with: only "now" is left
            analyse(path)
            return false
        }
        val clip = clips.keep(
            path,
            ClipInfo(
                session.exerciseId, set.weightKg, set.reps, setMs = set.timestampMs, filmedMs = filmedMs,
                gravity = state.gravityTimeline?.all().orEmpty(), videoStartUptimeNs = state.videoStartUptimeNs,
                camera = state.recordedWith?.toSaved(), plateDiameterCm = state.plateCm(), lifterFacesRight = state.lifterFacesRight
            )
        )
        if (clip == null) {
            showProblem("There isn't enough space on the phone to keep this video for later. Analyse it now, or make some space and tap Later again.")
            return false
        }
        workoutSet?.setClip?.invoke(clip)
        filmedFile = clip.fileName
        _uiState.update { it.copy(videoPath = null, filmed = it.filmed?.copy(problem = null)) }
        return true
    }

    fun onLater() = work {
        val path = _uiState.value.videoPath
        if (filmedFile != null || path != null && keep(path)) close()
    }

    /** From here on it's a recording like before there were clips: it goes when the user leaves. */
    fun onAnalyseNow() = work {
        val fileName = filmedFile
        val path = if (fileName == null) _uiState.value.videoPath else clips.release(fileName)
        if (path == null) return@work showProblem(VIDEO_GONE)
        if (fileName != null) {
            workoutSet?.setClip?.invoke(null)
            filmedFile = null
        }
        analyse(path)
    }

    /** The user said yes. The set stays ticked. */
    fun onThrowAway() = work {
        val fileName = filmedFile
        if (fileName == null) recordingCache.delete(_uiState.value.videoPath)
        else {
            workoutSet?.setClip?.invoke(null)
            clips.delete(fileName)
        }
        close()
    }

    fun freeBytes(): Long = clips.freeBytes()

    /** Android closed the app on the page after STOP: the same page again. */
    suspend fun restore() {
        val opened = clips.open(filmedFile ?: return)
        if (opened == null) filmedFile = null
        else _uiState.update {
            it.with(opened.info).copy(step = CaptureStep.FILMED, filmed = FilmedUi(lengthMs = 0, clips.sizeBytes(opened.clip.fileName)))
        }
    }

    /** Opened from its chip or from Home: no camera while the video is read. */
    fun showPreparing() = _uiState.update { it.copy(step = CaptureStep.FILMED, isPreparingVideo = true, errorMessage = null) }

    /** Straight to the trim step, with everything the recording had and the trim of the last time. */
    suspend fun open() {
        val fileName = session.clipFile ?: return
        val opened = clips.open(fileName)
        if (opened == null) {
            if (session.isWorkoutSet) workoutSet?.setClip?.invoke(null)
            _uiState.update { it.copy(step = CaptureStep.ERROR, isPreparingVideo = false, errorMessage = VIDEO_GONE) }
            return
        }
        session.filmedMs = opened.clip.filmedMs
        _uiState.update {
            val state = it.with(opened.info)
            if (session.isStandalone && opened.info.weightKg > 0) state.copy(weightKgInput = opened.info.weightKg.kgText()) else state
        }
        videoLoader.loadVideo(opened.path, "Couldn't read this video.", opened.clip.trimStartMs, opened.clip.trimEndMs)
    }

    /** The next time starts with this part of the video. */
    fun onTrimmed() {
        if (session.isClip) scope.launch { withContext(NonCancellable) { saveTrim() } }
    }

    /** Back: the video and its trim stay. */
    fun onLeave() = work {
        saveTrim()
        close()
    }

    private suspend fun saveTrim() {
        val fileName = session.clipFile ?: return
        val state = _uiState.value
        if (state.videoPath == null || state.videoDurationMs <= 0) return
        if (!session.isWorkoutSet) return clips.saveTrim(fileName, state.trimStartMs, state.trimEndMs)
        val clip = workoutSet?.find()?.clip?.takeIf { it.fileName == fileName } ?: return
        workoutSet?.setClip?.invoke(clip.copy(trimStartMs = state.trimStartMs, trimEndMs = state.trimEndMs))
    }

    private fun analyse(path: String) = videoLoader.loadVideo(path, failureMessage = "Couldn't read the recorded video.")

    private fun close() = _uiState.update { it.copy(saveFinished = true) }

    private fun showProblem(text: String) = _uiState.update { it.copy(filmed = it.filmed?.copy(problem = text)) }

    /** One at a time, and to the end when the screen closes. */
    private fun work(block: suspend () -> Unit) {
        _uiState.update { it.copy(isKeepingClip = true) }
        scope.launch {
            withContext(NonCancellable) { block() }
            _uiState.update { it.copy(isKeepingClip = false) }
        }
    }

    companion object {
        private const val FILMED_FILE = "filmedFile"
        const val VIDEO_GONE = "This video isn't on the phone any more."
    }
}

/** Everything a recording had when it was filmed. */
internal fun BarPathCaptureUiState.with(info: ClipInfo) = copy(
    isImportedVideo = false, gravityTimeline = GravityTimeline(info.gravity), videoStartUptimeNs = info.videoStartUptimeNs,
    recordedWith = info.camera?.toCamera(), plateDiameterCm = info.plateDiameterCm?.let(::formatCm) ?: plateDiameterCm,
    lifterFacesRight = info.lifterFacesRight ?: lifterFacesRight
)

internal fun CameraInUse.toSaved() =
    ClipCamera(lens?.cameraId, lens?.focalMm ?: 0.0, lens?.sensorWidthMm ?: 0.0, videoHeightPx, maxFramesPerSecond)

internal fun ClipCamera.toCamera() =
    CameraInUse(lensId?.let { BackLens(it, focalMm, sensorWidthMm) }, videoHeightPx, maxFramesPerSecond)

internal fun formatCm(cm: Double): String = if (cm == Math.rint(cm)) cm.toLong().toString() else cm.toString()

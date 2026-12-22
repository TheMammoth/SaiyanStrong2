package com.saiyanstrong.presentation.screens.barpath

import com.saiyanstrong.domain.model.BarPathSample
import com.saiyanstrong.util.barpath.BarPathVideoTracker
import com.saiyanstrong.util.barpath.RepMark
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The video's plate track, built from ONE tap. Survives the capture ViewModel being cleared (the
 * runner is app-scoped), so leaving/returning keeps it. [videoPath]/dims are kept for the
 * leave-and-return restore.
 */
data class SetTrackState(
    val videoPath: String? = null,
    val videoWidthPx: Int = 0,
    val videoHeightPx: Int = 0,
    /** The tap the whole video was tracked from (its frame is the reference frame for the scale). */
    val mark: PlateMark? = null,
    /** The trim range (µs) the track was limited to. */
    val trimStartUs: Long = 0L,
    val trimEndUs: Long = Long.MAX_VALUE,
    /** The finished track of the whole video (empty until tracked). */
    val samples: List<BarPathSample> = emptyList(),
    val tracking: Boolean = false,
    val progress: Float = 0f,
    /** Frames tracked so far / frames in the video (0 = unknown). */
    val framesProcessed: Int = 0,
    val framesTotal: Int = 0,
    val failedMessage: String? = null
)

/**
 * Tracks the plate through the WHOLE video from one tap on an application-scoped coroutine, so it
 * survives the user leaving the capture screen. Reps are found later from the track
 * ([com.saiyanstrong.domain.util.VideoRepDetector]).
 */
@Singleton
class BarPathTrackingRunner @Inject constructor(
    private val videoTracker: BarPathVideoTracker
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null

    private val _state = MutableStateFlow(SetTrackState())
    val state: StateFlow<SetTrackState> = _state.asStateFlow()

    fun startClip(
        videoPath: String, videoWidthPx: Int, videoHeightPx: Int, mark: PlateMark,
        trimStartUs: Long = 0L, trimEndUs: Long = Long.MAX_VALUE
    ) {
        job?.cancel()
        _state.value = SetTrackState(
            videoPath = videoPath, videoWidthPx = videoWidthPx, videoHeightPx = videoHeightPx,
            mark = mark, trimStartUs = trimStartUs, trimEndUs = trimEndUs, tracking = true
        )
        job = scope.launch {
            val samples = try {
                videoTracker.trackClip(
                    videoPath = videoPath,
                    tap = RepMark(
                        mark.tap.xPx.toDouble(), mark.tap.yPx.toDouble(), mark.atMs,
                        plateRadiusPx = mark.selection.diameterVideo / 2.0
                    ),
                    startUs = trimStartUs,
                    endUs = trimEndUs,
                    onProgress = { p -> _state.update { it.copy(progress = p) } },
                    onFrames = { done, total -> _state.update { it.copy(framesProcessed = done, framesTotal = total) } }
                )
            } catch (e: CancellationException) {
                throw e // cancelled (Cancel / reset): never write a failure onto the cleared state
            } catch (t: Throwable) {
                emptyList()
            }
            _state.update {
                if (samples.size >= 2) {
                    it.copy(samples = samples, tracking = false, progress = 1f)
                } else {
                    it.copy(
                        tracking = false, progress = 0f,
                        failedMessage = "Lost the plate — tap the plate hub on a frame where it's sharp, " +
                            "or trim the video to the set."
                    )
                }
            }
        }
    }

    /** Discard the track (new recording / re-mark / reset / saved). */
    fun clear() {
        job?.cancel()
        _state.value = SetTrackState()
    }
}

package com.saiyanstrong.presentation.screens.barpath

import android.graphics.Bitmap
import com.saiyanstrong.domain.model.BarPathSample
import com.saiyanstrong.util.barpath.LiveTrackEvent
import kotlinx.coroutines.CompletableDeferred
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
    val failedMessage: String? = null,
    /** Live screen: the path so far on the reference frame (camera motion removed), source px,
     * sorted by time. */
    val livePath: List<LivePathPoint> = emptyList(),
    /** Live screen: the latest magnifier crop of the current frame (grayscale). */
    val magnifier: LiveTrackEvent.Magnifier? = null,
    /** Live screen: true while the last frames were LOST (ring turns red). */
    val currentlyLost: Boolean = false,
    /** Live screen: the latest tracked point on the reference frame (centre of the magnifier). */
    val currentPoint: LivePathPoint? = null,
    /** Set while tracking waits for a new tap on this frame (the plate was lost). */
    val lostFrame: Bitmap? = null,
    val lostAtMs: Long = 0L
)

/** One live path point: video time + position on the reference frame (source px). */
data class LivePathPoint(val timestampMs: Long, val xPx: Double, val yPx: Double)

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
    /** The waiting tracker's reply slot while the plate is lost. */
    private var lostReply: CompletableDeferred<Pair<Double, Double>?>? = null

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
            val tapMark = RepMark(
                mark.tap.xPx.toDouble(), mark.tap.yPx.toDouble(), mark.atMs,
                plateRadiusPx = trackerRadiusPx(mark.tap, mark.selection)
            )
            var samples: List<BarPathSample> = emptyList()
            try {
                videoTracker.trackClipLive(videoPath, tapMark, trimStartUs, trimEndUs).collect { event ->
                    when (event) {
                        is LiveTrackEvent.Point -> _state.update { st ->
                            val x = event.refXPx ?: event.xPx
                            val y = event.refYPx ?: event.yPx
                            st.copy(
                                livePath = insertSorted(st.livePath, LivePathPoint(event.timestampMs, x, y)),
                                currentPoint = LivePathPoint(event.timestampMs, x, y),
                                currentlyLost = event.lost,
                                framesProcessed = event.framesProcessed,
                                framesTotal = event.framesTotal,
                                progress = if (event.framesTotal > 0) event.framesProcessed.toFloat() / event.framesTotal else 0f
                            )
                        }
                        is LiveTrackEvent.Magnifier -> _state.update { it.copy(magnifier = event) }
                        is LiveTrackEvent.Lost -> {
                            lostReply = event.reply
                            _state.update { it.copy(lostFrame = event.frame, lostAtMs = event.timestampMs, currentlyLost = true) }
                        }
                        is LiveTrackEvent.Done -> samples = event.samples
                    }
                }
            } catch (e: CancellationException) {
                throw e // cancelled (Cancel / reset): never write a failure onto the cleared state
            } catch (t: Throwable) {
                samples = emptyList()
            }
            _state.update {
                if (samples.size >= 2) {
                    it.copy(samples = samples, tracking = false, progress = 1f, lostFrame = null)
                } else {
                    it.copy(
                        tracking = false, progress = 0f, lostFrame = null,
                        failedMessage = "Lost the plate — tap the middle of the bar end on a frame where it's sharp, " +
                            "or trim the video to the set."
                    )
                }
            }
        }
    }

    /** The plate was lost: the user tapped it again on the lost frame ([xPx],[yPx] source px). */
    fun retap(xPx: Double, yPx: Double) {
        val reply = lostReply ?: return
        lostReply = null
        _state.update { it.copy(lostFrame = null, currentlyLost = false) }
        reply.complete(xPx to yPx)
    }

    private fun insertSorted(path: List<LivePathPoint>, point: LivePathPoint): List<LivePathPoint> {
        // Forward points arrive in time order (append); backward-pass points arrive newest-first.
        if (path.isEmpty() || point.timestampMs >= path.last().timestampMs) return path + point
        val at = path.indexOfFirst { it.timestampMs > point.timestampMs }
        return path.toMutableList().apply { add(at, point) }
    }

    /** Discard the track (new recording / re-mark / reset / saved). */
    fun clear() {
        lostReply = null
        job?.cancel()
        _state.value = SetTrackState()
    }
}

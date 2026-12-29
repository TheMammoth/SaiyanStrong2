package com.zudon.app.presentation.screens.barpath

import android.graphics.Bitmap
import com.zudon.app.domain.model.BarPathSample
import com.zudon.app.domain.model.BodyPoint
import com.zudon.app.util.barpath.LiveTrackEvent
import com.zudon.app.util.barpath.PlateFrame
import com.zudon.app.util.barpath.PlateTap
import kotlinx.coroutines.CompletableDeferred
import com.zudon.app.util.barpath.BarPathVideoTracker
import com.zudon.app.util.barpath.RepMark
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
 * The video's plate track, started at one tap. Survives the capture ViewModel being cleared (the
 * runner is app-scoped), so leaving/returning keeps it. [videoPath]/dims are kept for the
 * leave-and-return restore.
 */
data class SetTrackState(
    /** Belongs to this track: the lift picked on the check screen. */
    val changedLift: ChangedLift? = null,
    val videoPath: String? = null,
    val videoWidthPx: Int = 0,
    val videoHeightPx: Int = 0,
    /** The tap the whole video was tracked from (its frame is the reference frame) and that frame's picture. */
    val mark: PlateMark? = null,
    val picture: Bitmap? = null,
    /** The plate that is followed; a tap after the plate was lost is added to it. */
    val plate: FollowedPlate? = null,
    /** A body lift: the taps, and the belt is followed. [plate] and [mark] are null then. */
    val body: BodyTaps? = null,
    /** Frames kept for the size check. */
    val frames: List<PlateFrame> = emptyList(),
    /** The trim range (µs) the track is limited to. */
    val trimStartUs: Long = 0L,
    val trimEndUs: Long = Long.MAX_VALUE,
    /** The finished track of the whole video (empty until tracked). */
    val samples: List<BarPathSample> = emptyList(),
    /** What a frame took, by stage (for the tracking report). */
    val msPerFrame: Map<String, Double> = emptyMap(),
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

/** The screen was opened with lift [openedWithId], and the user changed it to [exerciseId] for this video. */
data class ChangedLift(val openedWithId: Int, val exerciseId: Int)

/** One live path point: video time + position on the reference frame (source px). */
data class LivePathPoint(val timestampMs: Long, val xPx: Double, val yPx: Double)

/**
 * Tracks the plate through the WHOLE video on an application-scoped coroutine, so it
 * survives the user leaving the capture screen. Reps are found later from the track
 * ([com.zudon.app.domain.util.VideoRepDetector]).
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

    /** Follows [plate] from its [FollowedPlate.start]. [maskRadiusPx] = the biggest plate around it, as far as known. */
    fun startClip(
        videoPath: String, videoWidthPx: Int, videoHeightPx: Int, mark: PlateMark, picture: Bitmap?,
        plate: FollowedPlate, maskRadiusPx: Double?, trimStartUs: Long = 0L, trimEndUs: Long = Long.MAX_VALUE,
        changedLift: ChangedLift? = null
    ) {
        job?.cancel()
        _state.value = SetTrackState(
            changedLift = changedLift, videoPath = videoPath, videoWidthPx = videoWidthPx, videoHeightPx = videoHeightPx,
            mark = mark, picture = picture, plate = plate, trimStartUs = trimStartUs, trimEndUs = trimEndUs, tracking = true
        )
        // The plate's centre, never the tap: a point beside the middle moves on its own when the plate turns.
        val outline = plate.start.outline
        val centre = RepMark(
            outline.x, outline.y,
            // The frame's time was cut to whole ms; 1 ms later it's still the last frame before it.
            atMs = plate.start.tap.timestampMs + 1,
            plateRadiusPx = minOf(outline.a, outline.b), maskRadiusPx = maskRadiusPx, outline = outline,
            laterTaps = plate.tapped.filter { it.tap.timestampMs > plate.start.tap.timestampMs }
                .map { PlateTap(it.tap.timestampMs, it.outline.x, it.outline.y) }
        )
        follow(videoPath, centre, trimStartUs, trimEndUs, "Lost the plate. Tap it on a frame where it's sharp, or trim the video to the set.")
    }

    /** Follows the belt of [body] as [belt], forwards and backwards from its picture. */
    fun startBody(
        videoPath: String, videoWidthPx: Int, videoHeightPx: Int, body: BodyTaps, belt: RepMark, trimStartUs: Long, trimEndUs: Long,
        changedLift: ChangedLift?
    ) {
        job?.cancel()
        _state.value = SetTrackState(
            changedLift = changedLift, videoPath = videoPath, videoWidthPx = videoWidthPx, videoHeightPx = videoHeightPx,
            picture = body.picture, body = body, trimStartUs = trimStartUs, trimEndUs = trimEndUs, tracking = true
        )
        follow(videoPath, belt, trimStartUs, trimEndUs, "Lost your belt. Take a picture where it's sharp, or trim the video to the set.")
    }

    private fun follow(videoPath: String, mark: RepMark, trimStartUs: Long, trimEndUs: Long, lostText: String) {
        job = scope.launch {
            var samples: List<BarPathSample> = emptyList()
            var msPerFrame: Map<String, Double> = emptyMap()
            try {
                videoTracker.trackClipLive(videoPath, mark, trimStartUs, trimEndUs).collect { event ->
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
                        is LiveTrackEvent.SizeFrame -> _state.update { it.copy(frames = it.frames + event.frame) }
                        is LiveTrackEvent.Lost -> {
                            lostReply = event.reply
                            _state.update { it.copy(lostFrame = event.frame, lostAtMs = event.timestampMs, currentlyLost = true) }
                        }
                        is LiveTrackEvent.Done -> {
                            samples = event.samples
                            msPerFrame = event.msPerFrame
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e // cancelled (Cancel / reset): never write a failure onto the cleared state
            } catch (t: Throwable) {
                samples = emptyList()
            }
            _state.update {
                if (samples.size >= 2) {
                    it.copy(samples = samples, msPerFrame = msPerFrame, tracking = false, progress = 1f, lostFrame = null)
                } else {
                    it.copy(
                        tracking = false, progress = 0f, lostFrame = null,
                        failedMessage = lostText
                    )
                }
            }
        }
    }

    /** Another lift for the track that is here. */
    fun onLiftChanged(changedLift: ChangedLift?) {
        _state.update { it.copy(changedLift = changedLift) }
    }

    /** The plate was lost and the user tapped it again on the lost frame. [found] = the same plate is there. */
    fun retap(tapped: TappedPlate, found: Boolean) {
        val reply = lostReply ?: return
        lostReply = null
        _state.update {
            it.copy(
                lostFrame = null, currentlyLost = false,
                plate = it.plate?.run { copy(tapped = this.tapped + tapped, foundAtEveryTap = foundAtEveryTap && found) }
            )
        }
        reply.complete(tapped.outline.x to tapped.outline.y)
    }

    /** The belt was lost: it goes on exactly at the tapped point (video px). */
    fun retapBelt(belt: BodyPoint) {
        val reply = lostReply ?: return
        lostReply = null
        _state.update { it.copy(lostFrame = null, currentlyLost = false) }
        reply.complete(belt.xPx to belt.yPx)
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

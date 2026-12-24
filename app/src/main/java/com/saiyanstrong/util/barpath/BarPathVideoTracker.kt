package com.saiyanstrong.util.barpath

import android.graphics.Bitmap
import com.saiyanstrong.domain.model.BarPathSample
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** The point to follow, the centre of the found plate: full-res, rotation-applied video pixels + its video time.
 * [plateRadiusPx] = that plate's radius in the same px (null → tracker default). [maskRadiusPx] = the biggest plate
 * around it, which the camera correction must not take for background (null → the same plate).
 * [outline] = the found plate: its edge is followed (null → only the pattern around the point). [laterTaps] = the
 * centres found at later taps; tracking goes on from each of them. */
data class RepMark(
    val xPx: Double, val yPx: Double, val atMs: Long, val plateRadiusPx: Double? = null, val maskRadiusPx: Double? = null,
    val outline: PlateOutline? = null, val laterTaps: List<PlateTap> = emptyList(),
)

/**
 * Tracks the plate through a recorded/uploaded video. The single seam the offline pipeline depends
 * on — everything downstream (overlay, reps, metrics) consumes the returned [BarPathSample]s and
 * doesn't care which tracker produced them. Empty list = couldn't track.
 */
interface BarPathVideoTracker {
    /** Tracks the plate through the WHOLE video from one tap (forwards and backwards from the tap's
     * frame). [onFrames] reports
     * (frames processed, total frames in the video — 0 when unknown). Only frames inside
     * [startUs]..[endUs] (the trim range) are decoded and tracked. */
    suspend fun trackClip(
        videoPath: String,
        tap: RepMark,
        startUs: Long = 0L,
        endUs: Long = Long.MAX_VALUE,
        onProgress: ((Float) -> Unit)? = null,
        onSample: ((BarPathSample) -> Unit)? = null,
        onFrames: ((processed: Int, total: Int) -> Unit)? = null
    ): List<BarPathSample>

    /** [trackClip] as a stream of [LiveTrackEvent]s for the live analysis screen (ends with
     * [LiveTrackEvent.Done]). Default: no live events, just the final result. */
    fun trackClipLive(
        videoPath: String,
        tap: RepMark,
        startUs: Long = 0L,
        endUs: Long = Long.MAX_VALUE,
    ): Flow<LiveTrackEvent> = flow { emit(LiveTrackEvent.Done(trackClip(videoPath, tap, startUs, endUs))) }
}

/** What the tracker reports while it runs (see [BarPathVideoTracker.trackClipLive]). */
sealed interface LiveTrackEvent {
    /** One tracked frame, source video px. [refXPx]/[refYPx] = the same point on the reference frame
     * (camera motion removed); null when not measured. Backward-pass points arrive in reverse time. */
    data class Point(
        val timestampMs: Long,
        val xPx: Double,
        val yPx: Double,
        val refXPx: Double?,
        val refYPx: Double?,
        val lost: Boolean,
        val framesProcessed: Int,
        val framesTotal: Int,
    ) : LiveTrackEvent

    /** Grayscale crop of the current frame around the point; the point sits at ([pointFx],[pointFy])
     * as fractions of the crop. */
    class Magnifier(val crop: Bitmap, val pointFx: Float, val pointFy: Float) : LiveTrackEvent

    /** A frame kept for the size check; about [SIZE_FRAMES] spread over the clip. */
    class SizeFrame(val frame: PlateFrame) : LiveTrackEvent

    /** The plate was lost on this frame. Tracking waits for [reply]: a new tap (source px) to continue
     * from here, or null to stop. [frame] is the (grayscale, upright, possibly downscaled) frame. */
    class Lost(val timestampMs: Long, val frame: Bitmap, val reply: CompletableDeferred<Pair<Double, Double>?>) : LiveTrackEvent

    /** Tracking finished; empty = failed. [msPerFrame] = what a frame took, by stage. */
    class Done(val samples: List<BarPathSample>, val msPerFrame: Map<String, Double> = emptyMap()) : LiveTrackEvent

    companion object {
        const val SIZE_FRAMES = 12
    }
}

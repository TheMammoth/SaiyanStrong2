package com.saiyanstrong.util.barpath

import android.graphics.Bitmap
import com.saiyanstrong.domain.model.BarPathSample
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject

/** One user tap on the plate: full-res, rotation-applied video pixels + the video time it was made at.
 * [plateRadiusPx] = the plate's detected radius in the same px (null → tracker default). */
data class RepMark(val xPx: Double, val yPx: Double, val atMs: Long, val plateRadiusPx: Double? = null)

/**
 * Tracks the plate through ONE rep of an offline (recorded/uploaded) video, bounded by the user's
 * bottom and top taps. The single seam the offline pipeline depends on — everything downstream
 * (overlay, rep windows, [com.saiyanstrong.domain.usecase.AnalyzeBarPathUseCase]) consumes the
 * returned [BarPathSample]s and doesn't care which tracker produced them. Empty list = couldn't track.
 */
interface BarPathVideoTracker {
    suspend fun trackRep(
        videoPath: String,
        bottom: RepMark,
        top: RepMark,
        onProgress: ((Float) -> Unit)? = null,
        onSample: ((BarPathSample) -> Unit)? = null
    ): List<BarPathSample>

    /** Tracks the plate through the WHOLE video from one tap (forwards and backwards from the tap's
     * frame). Trackers that only support bounded reps return an empty list. [onFrames] reports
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
    ): List<BarPathSample> = emptyList()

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

    /** The plate was lost on this frame. Tracking waits for [reply]: a new tap (source px) to continue
     * from here, or null to stop. [frame] is the (grayscale, upright, possibly downscaled) frame. */
    class Lost(val timestampMs: Long, val frame: Bitmap, val reply: CompletableDeferred<Pair<Double, Double>?>) : LiveTrackEvent

    /** Tracking finished; empty = failed. */
    class Done(val samples: List<BarPathSample>) : LiveTrackEvent
}

/** The HSV plate-colour re-detection tracker (v0.68.0), behind the [BarPathVideoTracker] seam. */
class ColorPlateTracker @Inject constructor(
    private val frameTracker: BarPathFrameTracker
) : BarPathVideoTracker {
    override suspend fun trackRep(
        videoPath: String,
        bottom: RepMark,
        top: RepMark,
        onProgress: ((Float) -> Unit)?,
        onSample: ((BarPathSample) -> Unit)?
    ): List<BarPathSample> = frameTracker.trackPlateTwoMark(
        videoPath = videoPath,
        tapAX = bottom.xPx, tapAY = bottom.yPx, atAMs = bottom.atMs,
        tapBX = top.xPx, tapBY = top.yPx, atBMs = top.atMs,
        onProgress = onProgress,
        onSample = onSample
    )
}

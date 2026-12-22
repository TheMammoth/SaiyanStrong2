package com.saiyanstrong.util.barpath

import com.saiyanstrong.domain.model.BarPathSample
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

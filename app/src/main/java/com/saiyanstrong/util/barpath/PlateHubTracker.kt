package com.saiyanstrong.util.barpath

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.util.Log
import com.saiyanstrong.data.video.AnalysisFrame
import com.saiyanstrong.data.video.VideoFrameSource
import com.saiyanstrong.domain.model.BarPathSample
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import org.opencv.android.Utils
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.Rect
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * One tracked frame, in analysis-image pixels ([AnalysisFrame] space).
 * [confidence] is the TM_CCOEFF_NORMED peak; below [PlateHubTracker.MIN_CONFIDENCE] the point is
 * LOST: it sits at the last good position and must be interpolated, never used for velocity peaks.
 * [xRef]/[yRef] = the same point mapped into the reference frame (camera motion removed) — the one
 * the velocity maths uses. [lowStability] = too few background inliers; the last good camera
 * homography was reused.
 */
data class TrackPoint(
    val timestampUs: Long,
    val xImg: Double,
    val yImg: Double,
    val confidence: Double,
    val xRef: Double = xImg,
    val yRef: Double = yImg,
    val lowStability: Boolean = false,
    /** Camera homography current → reference frame, in WORKING (downscaled) frame px. */
    val homography: DoubleArray? = null,
    /** RANSAC inliers of this frame's own homography estimate; null = not measured. */
    val inliers: Int? = null,
    /** Whether this frame's own homography passed [homographyAcceptable]; null = not measured. */
    val homographyAccepted: Boolean? = null,
) {
    val isLost: Boolean get() = confidence < PlateHubTracker.MIN_CONFIDENCE
}

/** The user's tap on the plate centre, in upright SOURCE video pixels, at video time [timestampUs]. */
data class ReferenceTap(val timestampUs: Long, val xSrc: Double, val ySrc: Double)

sealed interface HubTrackResult {
    /** [points] sorted by time; [scale] maps image px back to source px (`x / scale`). */
    data class Success(val points: List<TrackPoint>, val scale: Double) : HubTrackResult
    data class Failure(val reason: String, val atTimestampUs: Long?) : HubTrackResult
}

/**
 * Markerless plate-hub tracker: one fixed template, cut from the reference frame around the tap,
 * matched in every other frame, with hand-held camera motion removed by [CameraMotionCompensator].
 * Replaces [MarkerlessPlateTracker] behind [BarPathVideoTracker].
 *
 *  1. Reference frame = the last frame at or before the tap time (what the paused player shows).
 *     GaussianBlur 5x5, then a (2r+1)² template centred on the tap, r = 0.65 · plateRadiusPx
 *     (default plateRadiusPx = 0.09 · frame width).
 *  2. Each frame is blurred the same way and searched only in a window of half-size
 *     r + searchMargin around the previous point; searchMargin = 0.9 · plateRadiusPx at 30 fps,
 *     scaled by the real frame interval. TM_CCOEFF_NORMED + minMaxLoc, then a parabola through the
 *     peak and its neighbours, separately in x and y, for sub-pixel position.
 *  3. The ORIGINAL template is never updated (no drift). A score below [MIN_CONFIDENCE] marks the
 *     point LOST (held at the last good position) and doubles the search margin for the next frame;
 *     [MAX_LOST_FRAMES] consecutive lost frames stop tracking with a failure.
 *
 * Both passes start at the reference: forwards to the end, backwards to the start. The backward
 * pass runs as soon as the reference is known (it needs the earlier frames, which are buffered
 * until then), so they can be released before the rest of the video decodes. The passes are
 * independent, so the order doesn't change the result.
 */
class PlateHubTracker @Inject constructor(
    private val frameSource: VideoFrameSource,
) : BarPathVideoTracker {

    /**
     * Adapter for the two-tap-per-rep flow: the BOTTOM tap is the reference and only the rep
     * window (between the two taps) is decoded. LOST points are linearly interpolated and flagged
     * [BarPathSample.interpolated]. Failure (incl. OpenCV/codec errors) returns an empty list.
     */
    override suspend fun trackRep(
        videoPath: String,
        bottom: RepMark,
        top: RepMark,
        onProgress: ((Float) -> Unit)?,
        onSample: ((BarPathSample) -> Unit)?,
    ): List<BarPathSample> {
        val loUs = min(bottom.atMs, top.atMs) * 1000
        val hiUs = max(bottom.atMs, top.atMs) * 1000
        return track(
            frames = frameSource.frames(videoPath, startUs = loUs, endUs = hiUs),
            tap = bottom, spanUs = hiUs - loUs, onProgress = onProgress, onSample = onSample, label = "rep",
        )
    }

    /** The whole video from one tap: forward and backward from the tap's frame. */
    override suspend fun trackClip(
        videoPath: String,
        tap: RepMark,
        startUs: Long,
        endUs: Long,
        onProgress: ((Float) -> Unit)?,
        onSample: ((BarPathSample) -> Unit)?,
        onFrames: ((processed: Int, total: Int) -> Unit)?,
    ): List<BarPathSample> {
        val range = clipRange(videoPath, startUs, endUs)
        var processed = 0
        return track(
            frames = frameSource.frames(videoPath, startUs = range.loUs, endUs = range.hiUs),
            tap = tap, spanUs = range.spanUs, onProgress = onProgress, onSample = onSample, label = "clip",
            onPoint = { processed++; onFrames?.invoke(processed, maxOf(range.totalFrames, processed)) },
        )
    }

    /**
     * [trackClip] as a stream for the live analysis screen: every point (raw + camera-compensated,
     * source px), a magnifier crop of the current frame at most every [MAGNIFIER_INTERVAL_MS], and a
     * [LiveTrackEvent.Lost] when the plate is lost (tracking waits for its reply — a new tap — and
     * continues from that frame). Ends with [LiveTrackEvent.Done]. Runs on [Dispatchers.Default].
     */
    override fun trackClipLive(
        videoPath: String,
        tap: RepMark,
        startUs: Long,
        endUs: Long,
    ): Flow<LiveTrackEvent> = channelFlow {
        val range = clipRange(videoPath, startUs, endUs)
        var processed = 0
        var lastMagnifierNanos = 0L
        val samples = track(
            frames = frameSource.frames(videoPath, startUs = range.loUs, endUs = range.hiUs),
            tap = tap, spanUs = range.spanUs, onProgress = null, onSample = null, label = "clip",
            onFrame = { p, ref, gray, scale ->
                processed++
                trySend(
                    LiveTrackEvent.Point(
                        timestampMs = p.timestampUs / 1000,
                        xPx = p.xImg / scale, yPx = p.yImg / scale,
                        refXPx = ref?.first?.div(scale), refYPx = ref?.second?.div(scale),
                        lost = p.isLost,
                        framesProcessed = processed, framesTotal = maxOf(range.totalFrames, processed),
                    )
                )
                val now = System.nanoTime()
                if (now - lastMagnifierNanos >= MAGNIFIER_INTERVAL_MS * 1_000_000) {
                    lastMagnifierNanos = now
                    magnifierCrop(gray, p.xImg, p.yImg)?.let { trySend(it) }
                }
            },
            onLost = { ts, gray, scale ->
                val frame = grayToBitmap(gray)
                val reply = CompletableDeferred<Pair<Double, Double>?>()
                send(LiveTrackEvent.Lost(ts / 1000, frame, reply))
                reply.await()?.let { (x, y) -> ReferenceTap(ts, x, y) }
            },
        )
        send(LiveTrackEvent.Done(samples))
    }.buffer(Channel.UNLIMITED).flowOn(Dispatchers.Default)

    /** The trim window clamped to the video, its length, and its estimated frame count (0 = unknown). */
    private data class ClipRange(val loUs: Long, val hiUs: Long, val spanUs: Long, val totalFrames: Int)

    private fun clipRange(videoPath: String, startUs: Long, endUs: Long): ClipRange {
        val durationUs = videoDurationUs(videoPath)
        val loUs = startUs.coerceAtLeast(0L)
        val hiUs = if (durationUs > 0) min(endUs, durationUs) else endUs
        val spanUs = if (hiUs == Long.MAX_VALUE) durationUs else hiUs - loUs
        // Frames in the trim range, estimated from the container's count.
        val total = videoFrameCount(videoPath).let { all ->
            if (all > 0 && durationUs > 0 && spanUs in 1 until durationUs) (all * spanUs.toDouble() / durationUs).toInt() else all
        }
        return ClipRange(loUs, hiUs, spanUs, total)
    }

    /** Square crop of the working frame around the point (side = [MAGNIFIER_SIDE_FRACTION] · width). */
    private fun magnifierCrop(gray: Mat, x: Double, y: Double): LiveTrackEvent.Magnifier? = runCatching {
        val side = (MAGNIFIER_SIDE_FRACTION * gray.cols()).roundToInt().coerceIn(8, min(gray.cols(), gray.rows()))
        val x0 = (x - side / 2.0).roundToInt().coerceIn(0, gray.cols() - side)
        val y0 = (y - side / 2.0).roundToInt().coerceIn(0, gray.rows() - side)
        val roi = gray.submat(Rect(x0, y0, side, side))
        try {
            LiveTrackEvent.Magnifier(grayToBitmap(roi), ((x - x0) / side).toFloat(), ((y - y0) / side).toFloat())
        } finally {
            roi.release()
        }
    }.getOrNull()

    private fun grayToBitmap(gray: Mat): Bitmap {
        val rgba = Mat()
        try {
            Imgproc.cvtColor(gray, rgba, Imgproc.COLOR_GRAY2RGBA)
            val bitmap = Bitmap.createBitmap(rgba.cols(), rgba.rows(), Bitmap.Config.ARGB_8888)
            Utils.matToBitmap(rgba, bitmap)
            return bitmap
        } finally {
            rgba.release()
        }
    }

    /** Shared adapter: runs [trackHub], logs timing, maps the result to samples (empty on failure). */
    private suspend fun track(
        frames: Flow<AnalysisFrame>,
        tap: RepMark,
        spanUs: Long,
        onProgress: ((Float) -> Unit)?,
        onSample: ((BarPathSample) -> Unit)?,
        label: String,
        onPoint: (() -> Unit)? = null,
        onFrame: ((point: TrackPoint, refPoint: Pair<Double, Double>?, gray: Mat, scale: Double) -> Unit)? = null,
        onLost: (suspend (timestampUs: Long, gray: Mat, scale: Double) -> ReferenceTap?)? = null,
    ): List<BarPathSample> {
        val refUs = tap.atMs * 1000
        val span = spanUs.coerceAtLeast(1).toFloat()
        var earliest = refUs
        var latest = refUs
        val timings = StageTimings()
        val startNanos = System.nanoTime()
        val result = try {
            trackHub(
                frames = frames,
                reference = ReferenceTap(refUs, tap.xPx, tap.yPx),
                plateRadiusPx = tap.plateRadiusPx,
                orbStride = ORB_FRAME_STRIDE,
                timings = timings,
                onPoint = { p ->
                    earliest = min(earliest, p.timestampUs)
                    latest = max(latest, p.timestampUs)
                    onProgress?.invoke(((latest - earliest) / span).coerceIn(0f, 1f))
                    onPoint?.invoke()
                },
                onFrame = onFrame,
                onLost = onLost,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            HubTrackResult.Failure("${t.javaClass.simpleName}: ${t.message}", null)
        }
        Log.i(TAG, "$label timing: " + timings.summary((System.nanoTime() - startNanos) / 1_000_000))
        return when (result) {
            is HubTrackResult.Failure -> {
                Log.w(TAG, "$label tracking failed: ${result.reason} at ${result.atTimestampUs} us")
                emptyList()
            }
            is HubTrackResult.Success -> toSamples(result).also { samples -> samples.forEach { onSample?.invoke(it) } }
        }
    }

    /** Frame count from the container (API 28+); 0 when unknown — the caller then shows a count only. */
    private fun videoFrameCount(videoPath: String): Int = runCatching {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.P) return 0
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(videoPath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)?.toIntOrNull() ?: 0
        } finally {
            retriever.release()
        }
    }.getOrDefault(0)

    private fun videoDurationUs(videoPath: String): Long = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(videoPath)
            (retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L) * 1000
        } finally {
            retriever.release()
        }
    }.getOrDefault(0L)

    companion object {
        const val MIN_CONFIDENCE = 0.55
        const val MAX_LOST_FRAMES = 5
        /** Live screen: magnifier updates at most ~15 per second; crop side as a fraction of width. */
        const val MAGNIFIER_INTERVAL_MS = 66L
        const val MAGNIFIER_SIDE_FRACTION = 0.16
        const val DEFAULT_PLATE_RADIUS_WIDTH_FRACTION = 0.09
        const val TEMPLATE_RADIUS_FACTOR = 0.65
        const val SEARCH_MARGIN_FACTOR = 0.9
        const val REFERENCE_INTERVAL_US = 33_333.0

        /**
         * Run ORB on every n-th frame, interpolating the camera homography in between. 1 = every
         * frame. Raise to 2 if the logged timing for a 20 s clip exceeds ~30 s on the target phone.
         */
        const val ORB_FRAME_STRIDE = 1

        /** Template side as a fraction of frame width with the default plate radius (for the tap circle). */
        const val DEFAULT_TEMPLATE_SIDE_WIDTH_FRACTION = 2 * TEMPLATE_RADIUS_FACTOR * DEFAULT_PLATE_RADIUS_WIDTH_FRACTION
        private const val TAG = "PlateHubTracker"
    }
}

/**
 * Image px → source px. Raw position → [BarPathSample.xPx]/[yPx] (the overlay sits on the moving
 * video); camera-compensated position → [BarPathSample.stableXPx]/[stableYPx] (velocity maths).
 * LOST points are linearly interpolated between good neighbours (ends clamped) and flagged.
 */
internal fun toSamples(result: HubTrackResult.Success): List<BarPathSample> {
    val raw = fillGaps(result.points.map { if (it.isLost) null else it.xImg to it.yImg })
    val stable = fillGaps(result.points.map { if (it.isLost) null else it.xRef to it.yRef })
    return result.points.mapIndexed { i, p ->
        BarPathSample(
            timestampMs = p.timestampUs / 1000,
            xPx = raw[i].first / result.scale,
            yPx = raw[i].second / result.scale,
            stableXPx = stable[i].first / result.scale,
            stableYPx = stable[i].second / result.scale,
            interpolated = p.isLost,
            lowStability = p.lowStability,
            homography = p.homography?.let { toSourcePx(it, result.scale) },
            confidence = p.confidence,
            inliers = p.inliers,
            homographyAccepted = p.homographyAccepted,
        )
    }
}

/** Re-expresses a working-frame homography in source px: H_src = S⁻¹·H·S with S = diag(s, s, 1). */
internal fun toSourcePx(h: DoubleArray, scale: Double): DoubleArray = doubleArrayOf(
    h[0], h[1], h[2] / scale,
    h[3], h[4], h[5] / scale,
    h[6] * scale, h[7] * scale, h[8],
)

private class TrackingFailed(val failure: HubTrackResult.Failure) : Exception(failure.reason)

/**
 * The tracker core (see [PlateHubTracker]). Does not release the frames' Mats — the source owns
 * them. Buffers copies of frames before the reference until the reference is known.
 *
 * Camera motion ([CameraMotionCompensator]) runs in the same frame loop: after the template match,
 * ORB on the background (band around the matched plate x masked out) gives the homography to the
 * reference frame. Every point gets [TrackPoint.xRef]/[TrackPoint.yRef] = its position mapped into
 * the reference frame. With [orbStride] > 1, ORB runs only every n-th frame of each pass and the
 * frames in between get homographies interpolated in time. [motion] = false skips all of it.
 *
 * @param plateRadiusPx plate radius in SOURCE px (like the tap); null → [PlateHubTracker.DEFAULT_PLATE_RADIUS_WIDTH_FRACTION] · width.
 * @param onPoint called for every point as it's produced (backward-pass points arrive in reverse time
 * order; [TrackPoint.xRef]/[yRef] are only final in the returned result).
 */
internal suspend fun trackHub(
    frames: Flow<AnalysisFrame>,
    reference: ReferenceTap,
    plateRadiusPx: Double? = null,
    motion: Boolean = true,
    orbStride: Int = 1,
    timings: StageTimings? = null,
    onPoint: ((TrackPoint) -> Unit)? = null,
    onFrame: ((point: TrackPoint, refPoint: Pair<Double, Double>?, gray: Mat, scale: Double) -> Unit)? = null,
    onLost: (suspend (timestampUs: Long, gray: Mat, scale: Double) -> ReferenceTap?)? = null,
): HubTrackResult {
    val pending = ArrayList<Pair<Long, Mat>>()  // raw frames up to the reference
    var session: HubSession? = null
    var scale = 1.0
    val tracked = ArrayList<Tracked>()
    fun record(t: Tracked, gray: Mat) {
        tracked += t
        timings?.frameDone()
        onPoint?.invoke(t.point)
        onFrame?.invoke(t.point, t.homography?.let { Homography.apply(it, t.point.xImg, t.point.yImg) }, gray, scale)
    }

    // [MAX_LOST_FRAMES] lost in a row: ask for a new tap on this frame and continue, or fail.
    suspend fun handleLost(pass: HubSession.Pass, gray: Mat, timestampUs: Long) {
        if (!pass.isLost) return
        val failure = HubTrackResult.Failure("lost the plate for ${PlateHubTracker.MAX_LOST_FRAMES} frames", timestampUs)
        val tap = onLost?.invoke(timestampUs, gray, scale) ?: throw TrackingFailed(failure)
        if (!pass.retemplate(gray, tap.xSrc * scale, tap.ySrc * scale)) throw TrackingFailed(failure)
    }

    // Starts tracking from the last buffered frame, then runs the backward pass over the rest.
    suspend fun startFromPending(frameWidth: Int) {
        val (refTs, refGray) = pending.removeAt(pending.lastIndex)
        try {
            val radius = plateRadiusPx?.times(scale) ?: (PlateHubTracker.DEFAULT_PLATE_RADIUS_WIDTH_FRACTION * frameWidth)
            val s = HubSession.create(refGray, refTs, reference, scale, radius, motion, orbStride, timings)
                ?: throw TrackingFailed(HubTrackResult.Failure("tap too close to the frame edge for the template", refTs))
            session = s
            record(Tracked(TrackPoint(refTs, s.refX, s.refY, 1.0, homographyAccepted = true), Homography.IDENTITY), refGray)
            val back = s.newPass(refTs)
            for (i in pending.indices.reversed()) {
                val (ts, gray) = pending[i]
                record(back.step(gray, ts), gray)
                handleLost(back, gray, ts)
            }
        } finally {
            refGray.release()
            pending.forEach { it.second.release() }
            pending.clear()
        }
    }

    var forward: HubSession.Pass? = null
    var waitStart = System.nanoTime()
    return try {
        frames.collect { frame ->
            timings?.add(Stage.DECODE_WAIT, System.nanoTime() - waitStart)
            scale = frame.scale
            if (session == null) {
                if (frame.timestampUs <= reference.timestampUs || pending.isEmpty()) {
                    pending += frame.timestampUs to frame.gray.clone()
                    // A frame already past the tap with nothing buffered is itself the reference.
                    if (frame.timestampUs > reference.timestampUs) startFromPending(frame.width)
                    waitStart = System.nanoTime()
                    return@collect
                }
                startFromPending(frame.width)
            }
            val s = session!!
            val pass = forward ?: s.newPass(s.refTimestampUs).also { forward = it }
            record(pass.step(frame.gray, frame.timestampUs), frame.gray)
            handleLost(pass, frame.gray, frame.timestampUs)
            waitStart = System.nanoTime()
        }
        if (session == null) {
            if (pending.isEmpty()) return HubTrackResult.Failure("no frames decoded", null)
            startFromPending(pending.last().second.cols())
        }
        HubTrackResult.Success(compensated(tracked), scale)
    } catch (e: TrackingFailed) {
        e.failure
    } finally {
        pending.forEach { it.second.release() }
        session?.release()
    }
}

/** A point plus its homography to the reference frame (null = ORB skipped, interpolate later). */
private class Tracked(val point: TrackPoint, val homography: DoubleArray?)

/** Sorts by time, fills skipped homographies, and maps every point into reference coordinates. */
private fun compensated(tracked: List<Tracked>): List<TrackPoint> {
    val sorted = tracked.sortedBy { it.point.timestampUs }
    val homographies = interpolateHomographies(sorted.map { it.point.timestampUs }, sorted.map { it.homography })
    return sorted.mapIndexed { i, t ->
        val (xRef, yRef) = Homography.apply(homographies[i], t.point.xImg, t.point.yImg)
        t.point.copy(xRef = xRef, yRef = yRef, homography = homographies[i])
    }
}

/** Reference template + tracking parameters; each [Pass] tracks one direction from the reference. */
private class HubSession(
    val template: Mat,
    val r: Int,
    val plateRadiusPx: Double,
    val refX: Double,
    val refY: Double,
    val refTimestampUs: Long,
    /** Sub-pixel offset of the tap from the template's centre pixel, re-applied to every match. */
    val offsetX: Double,
    val offsetY: Double,
    val compensator: CameraMotionCompensator?,
    val orbStride: Int,
    val timings: StageTimings?,
) {
    private val blurScratch = Mat()
    /** Templates cut from re-taps (released with the session). */
    private val extraTemplates = ArrayList<Mat>()

    fun release() {
        template.release()
        extraTemplates.forEach { it.release() }
        blurScratch.release()
        compensator?.close()
    }

    fun newPass(startTimestampUs: Long) = Pass(startTimestampUs)

    inner class Pass(private var lastTimestampUs: Long) {
        private var x = refX
        private var y = refY
        // A re-tap replaces the template for THIS pass only (the other pass keeps the reference one).
        private var passTemplate = template
        private var passOffsetX = offsetX
        private var passOffsetY = offsetY
        private var lostStreak = 0

        /** True after [PlateHubTracker.MAX_LOST_FRAMES] lost frames in a row, until [retemplate]. */
        val isLost: Boolean get() = lostStreak >= PlateHubTracker.MAX_LOST_FRAMES

        /** New template cut from [gray] around ([tapX],[tapY]) (working px); continues from there.
         * False when the tap is too close to the frame edge. */
        fun retemplate(gray: Mat, tapX: Double, tapY: Double): Boolean {
            val cx = tapX.roundToInt()
            val cy = tapY.roundToInt()
            if (cx - r < 0 || cy - r < 0 || cx + r >= gray.cols() || cy + r >= gray.rows()) return false
            val frameBlurred = blurred(gray, Mat())
            val roi = frameBlurred.submat(Rect(cx - r, cy - r, 2 * r + 1, 2 * r + 1))
            passTemplate = roi.clone().also { extraTemplates += it }
            roi.release()
            frameBlurred.release()
            passOffsetX = tapX - cx
            passOffsetY = tapY - cy
            x = tapX
            y = tapY
            lostStreak = 0
            return true
        }
        private var framesInPass = 0
        private var lastGoodHomography = Homography.IDENTITY

        fun step(gray: Mat, timestampUs: Long): Tracked {
            val interval = abs(timestampUs - lastTimestampUs)
            lastTimestampUs = timestampUs
            val margin = searchMarginPx(plateRadiusPx, interval, lostStreak)
            val blurredFrame = timed(Stage.BLUR) { blurred(gray, blurScratch) }
            val match = timed(Stage.TEMPLATE) { matchInWindow(blurredFrame, passTemplate, r, x - passOffsetX, y - passOffsetY, margin) }
            val score = match?.score ?: -1.0
            if (match != null && score >= PlateHubTracker.MIN_CONFIDENCE) {
                x = match.x + passOffsetX
                y = match.y + passOffsetY
                lostStreak = 0
            } else {
                // The caller checks [isLost] after recording this frame (re-tap or fail).
                lostStreak++
            }
            // Lost frames keep the last good position (also used to centre the background mask).
            val point = TrackPoint(timestampUs, x, y, score)
            framesInPass++
            if (compensator == null) return Tracked(point, Homography.IDENTITY)
            if (framesInPass % orbStride != 0) return Tracked(point, null)
            val estimate = compensator.estimate(gray, x)
            val h = estimate.homography
            val accepted = h != null && homographyAcceptable(
                lastGoodHomography, h, estimate.inliers, estimate.matches, gray.cols(), gray.rows(),
            )
            val measured = point.copy(inliers = estimate.inliers, homographyAccepted = accepted)
            // Rejected (or no estimate) → reuse the last good homography; the frame counts as low stability.
            if (!accepted) return Tracked(measured.copy(lowStability = true), lastGoodHomography)
            lastGoodHomography = h!!
            return Tracked(measured, h)
        }
    }

    private inline fun <T> timed(stage: Stage, block: () -> T): T {
        val start = System.nanoTime()
        try {
            return block()
        } finally {
            timings?.add(stage, System.nanoTime() - start)
        }
    }

    companion object {
        fun create(
            refGray: Mat,
            refTimestampUs: Long,
            tap: ReferenceTap,
            scale: Double,
            plateRadiusPx: Double,
            motion: Boolean,
            orbStride: Int,
            timings: StageTimings?,
        ): HubSession? {
            val tapX = tap.xSrc * scale
            val tapY = tap.ySrc * scale
            val r = max(2, (PlateHubTracker.TEMPLATE_RADIUS_FACTOR * plateRadiusPx).roundToInt())
            val cx = tapX.roundToInt()
            val cy = tapY.roundToInt()
            if (cx - r < 0 || cy - r < 0 || cx + r >= refGray.cols() || cy + r >= refGray.rows()) return null
            val refBlurred = blurred(refGray, Mat())
            val roi = refBlurred.submat(Rect(cx - r, cy - r, 2 * r + 1, 2 * r + 1))
            val template = roi.clone()
            roi.release()
            refBlurred.release()
            val compensator = if (motion) CameraMotionCompensator(refGray, tapX, plateRadiusPx, timings) else null
            return HubSession(
                template, r, plateRadiusPx, tapX, tapY, refTimestampUs, tapX - cx, tapY - cy,
                compensator, orbStride.coerceAtLeast(1), timings,
            )
        }
    }
}

private fun blurred(src: Mat, dst: Mat): Mat {
    Imgproc.GaussianBlur(src, dst, Size(5.0, 5.0), 0.0)
    return dst
}

internal data class HubMatch(val x: Double, val y: Double, val score: Double)

/**
 * TM_CCOEFF_NORMED of [template] (side 2r+1) in a window of half-size r + [marginPx] around
 * ([cx], [cy]), clamped to the image; returns the sub-pixel CENTRE of the best match. Null if the
 * clamped window can't hold the template.
 */
internal fun matchInWindow(image: Mat, template: Mat, r: Int, cx: Double, cy: Double, marginPx: Double): HubMatch? {
    val half = r + marginPx
    val x0 = max(0, floor(cx - half).toInt())
    val y0 = max(0, floor(cy - half).toInt())
    val x1 = min(image.cols(), floor(cx + half).toInt() + 1)
    val y1 = min(image.rows(), floor(cy + half).toInt() + 1)
    if (x1 - x0 < template.cols() || y1 - y0 < template.rows()) return null
    val window = image.submat(Rect(x0, y0, x1 - x0, y1 - y0))
    val result = Mat()
    try {
        Imgproc.matchTemplate(window, template, result, Imgproc.TM_CCOEFF_NORMED)
        val mm = Core.minMaxLoc(result)
        val px = mm.maxLoc.x.toInt()
        val py = mm.maxLoc.y.toInt()
        fun at(x: Int, y: Int) = result.get(y, x)[0]
        val dx = if (px in 1 until result.cols() - 1) parabolaPeakOffset(at(px - 1, py), mm.maxVal, at(px + 1, py)) else 0.0
        val dy = if (py in 1 until result.rows() - 1) parabolaPeakOffset(at(px, py - 1), mm.maxVal, at(px, py + 1)) else 0.0
        return HubMatch(x0 + px + dx + r, y0 + py + dy + r, mm.maxVal)
    } finally {
        result.release()
        window.release()
    }
}

/**
 * Vertex of the parabola through (-1, [left]), (0, [center]), (1, [right]), as an offset from 0.
 * Clamped to ±0.5; 0 when the three points aren't a peak (flat or curving up).
 */
internal fun parabolaPeakOffset(left: Double, center: Double, right: Double): Double {
    val denominator = left - 2 * center + right
    if (denominator >= 0.0) return 0.0
    return ((left - right) / (2 * denominator)).coerceIn(-0.5, 0.5)
}

/** 0.9 · plateRadius per 30 fps frame, scaled by the real interval; doubled per consecutive lost frame. */
internal fun searchMarginPx(plateRadiusPx: Double, intervalUs: Long, lostStreak: Int): Double {
    val interval = if (intervalUs > 0) intervalUs.toDouble() else PlateHubTracker.REFERENCE_INTERVAL_US
    val base = PlateHubTracker.SEARCH_MARGIN_FACTOR * plateRadiusPx * (interval / PlateHubTracker.REFERENCE_INTERVAL_US)
    return base * (1 shl lostStreak.coerceIn(0, 16))
}

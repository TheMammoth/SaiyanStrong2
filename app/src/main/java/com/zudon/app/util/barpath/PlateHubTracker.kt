package com.zudon.app.util.barpath

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.util.Log
import com.zudon.app.data.video.AnalysisFrame
import com.zudon.app.data.video.VideoFrameSource
import com.zudon.app.domain.model.BarPathSample
import com.zudon.app.domain.model.CameraModel
import javax.inject.Inject
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import org.opencv.android.Utils
import org.opencv.core.Mat
import org.opencv.core.Rect
import org.opencv.imgproc.Imgproc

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
    /** The estimate's model and the picture quarters its inliers cover; null = not measured or no trusted fit. */
    val cameraModel: CameraModel? = null,
    val inlierQuarters: Int? = null,
    /** The plate's edge on the same frame ([PlateEdgeTracker]); null = no outline to follow. */
    val edge: EdgePoint? = null,
    /** [xImg]/[yImg] are the edge's place and not the template's. */
    val byEdge: Boolean = false,
    /** Where the way that isn't used had the plate; null = it didn't see it. */
    val other: Pair<Double, Double>? = null,
    /** Which template found it: every new tap cuts a new one, on another point of the plate. */
    val templateNumber: Int = 0,
) {
    val isLost: Boolean get() = if (byEdge && edge != null) edge.lost else confidence < PlateHubTracker.MIN_CONFIDENCE

    /** This template-match point as a result: at the plate's edge, or where it is, with the other place beside it. */
    fun chosen(atEdge: Boolean): TrackPoint = when {
        edge == null -> this
        atEdge -> copy(xImg = edge.x, yImg = edge.y, byEdge = true, other = if (isLost) null else xImg to yImg)
        else -> copy(other = if (edge.lost) null else edge.x to edge.y)
    }
}

/** The plate's centre on the frame of the user's tap, in upright SOURCE video pixels, at video time [timestampUs]. */
data class ReferenceTap(val timestampUs: Long, val xSrc: Double, val ySrc: Double)

sealed interface HubTrackResult {
    /** [points] sorted by time; [scale] maps image px back to source px (`x / scale`). */
    data class Success(val points: List<TrackPoint>, val scale: Double) : HubTrackResult
    data class Failure(val reason: String, val atTimestampUs: Long?) : HubTrackResult
}

/**
 * Markerless plate-hub tracker: one fixed template, cut from the reference frame around the found plate's
 * centre ([PlateFinder], never the tap itself), matched in every other frame, with hand-held camera motion removed by [CameraMotionCompensator].
 *
 *  1. Reference frame = the last frame at or before the tap time (what the paused player shows).
 *     GaussianBlur 5x5, then a (2r+1)² template around the centre, r = 0.65 · plateRadiusPx
 *     (default plateRadiusPx = 0.09 · frame width).
 *  2. Each frame is blurred the same way and searched only in a window of half-size
 *     r + searchMargin around the previous point; searchMargin = 0.9 · plateRadiusPx at 30 fps,
 *     scaled by the real frame interval. TM_CCOEFF_NORMED + minMaxLoc, then a parabola through the
 *     peak and its neighbours, separately in x and y, for sub-pixel position.
 *  3. The ORIGINAL template is never updated (no drift). A score below [MIN_CONFIDENCE] marks the
 *     point LOST (held at the last good position) and doubles the search margin for the next frame;
 *     [MAX_LOST_FRAMES] consecutive lost frames over at least [MIN_LOST_US] stop tracking with a failure.
 *  4. With the plate's outline known, [PlateEdgeTracker] follows its edge in the same frames, and that is the result.
 *     The template match is then the reserve: the whole clip uses it when the edge isn't clear enough.
 *
 * Both passes start at the reference: forwards to the end, backwards to the start. The backward
 * pass runs as soon as the reference is known (it needs the earlier frames, which are buffered
 * until then), so they can be released before the rest of the video decodes. The passes are
 * independent, so the order doesn't change the result.
 */
class PlateHubTracker @Inject constructor(
    private val frameSource: VideoFrameSource,
) : BarPathVideoTracker {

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
        val sizeSlots = HashSet<Long>()
        val timings = StageTimings()
        val samples = track(
            frames = frameSource.frames(videoPath, startUs = range.loUs, endUs = range.hiUs),
            tap = tap, spanUs = range.spanUs, onProgress = null, onSample = null, label = "clip", timings = timings,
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
                // The first good frame of every twelfth of the clip is kept for the size check.
                if (!p.isLost && range.spanUs > 0) {
                    val slot = (p.timestampUs - range.loUs) * LiveTrackEvent.SIZE_FRAMES / range.spanUs
                    if (sizeSlots.add(slot)) {
                        trySend(LiveTrackEvent.SizeFrame(plateFrame(gray, p.timestampUs / 1000, scale).around(p.xImg, p.yImg)))
                    }
                }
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
        send(LiveTrackEvent.Done(samples, timings.perFrame()))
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
        timings: StageTimings = StageTimings(),
        onPoint: (() -> Unit)? = null,
        onFrame: ((point: TrackPoint, refPoint: Pair<Double, Double>?, gray: Mat, scale: Double) -> Unit)? = null,
        onLost: (suspend (timestampUs: Long, gray: Mat, scale: Double) -> ReferenceTap?)? = null,
    ): List<BarPathSample> {
        val refUs = tap.atMs * 1000
        val span = spanUs.coerceAtLeast(1).toFloat()
        var earliest = refUs
        var latest = refUs
        val startNanos = System.nanoTime()
        val result = try {
            trackHub(
                frames = frames,
                reference = ReferenceTap(refUs, tap.xPx, tap.yPx),
                plateRadiusPx = tap.plateRadiusPx,
                maskRadiusPx = tap.maskRadiusPx,
                outline = tap.outline,
                laterTaps = tap.laterTaps.map { ReferenceTap(it.timestampMs * 1000, it.xPx, it.yPx) }.sortedBy { it.timestampUs },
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
        /** … which is 5 frames at 30 fps, and 10 at 60. */
        const val MIN_LOST_US = 160_000L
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
            cameraModel = p.cameraModel,
            inlierQuarters = p.inlierQuarters,
            edgeScore = p.edge?.score,
            byEdge = p.byEdge,
            otherXPx = p.other?.first?.div(result.scale),
            otherYPx = p.other?.second?.div(result.scale),
            timestampUs = p.timestampUs,
            templateNumber = p.templateNumber,
        )
    }
}

/** Re-expresses a working-frame homography in source px: H_src = S⁻¹·H·S with S = diag(s, s, 1). */
internal fun toSourcePx(h: DoubleArray, scale: Double): DoubleArray = doubleArrayOf(
    h[0], h[1], h[2] / scale,
    h[3], h[4], h[5] / scale,
    h[6] * scale, h[7] * scale, h[8],
)

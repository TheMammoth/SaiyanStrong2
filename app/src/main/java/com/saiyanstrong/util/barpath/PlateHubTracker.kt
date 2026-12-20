package com.saiyanstrong.util.barpath

import android.util.Log
import com.saiyanstrong.data.video.AnalysisFrame
import com.saiyanstrong.data.video.VideoFrameSource
import com.saiyanstrong.domain.model.BarPathSample
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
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
 */
data class TrackPoint(val timestampUs: Long, val xImg: Double, val yImg: Double, val confidence: Double) {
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
 * matched in every other frame. Replaces [MarkerlessPlateTracker] behind [BarPathVideoTracker].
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
        val refUs = bottom.atMs * 1000
        val span = (hiUs - loUs).coerceAtLeast(1).toFloat()
        var earliest = refUs
        var latest = refUs
        val result = try {
            trackHub(
                frames = frameSource.frames(videoPath, startUs = loUs, endUs = hiUs),
                reference = ReferenceTap(refUs, bottom.xPx, bottom.yPx),
                onPoint = { p ->
                    earliest = min(earliest, p.timestampUs)
                    latest = max(latest, p.timestampUs)
                    onProgress?.invoke(((latest - earliest) / span).coerceIn(0f, 1f))
                },
            )
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            HubTrackResult.Failure("${t.javaClass.simpleName}: ${t.message}", null)
        }
        return when (result) {
            is HubTrackResult.Failure -> {
                Log.w(TAG, "rep tracking failed: ${result.reason} at ${result.atTimestampUs} us")
                emptyList()
            }
            is HubTrackResult.Success -> toSamples(result).also { samples -> samples.forEach { onSample?.invoke(it) } }
        }
    }

    companion object {
        const val MIN_CONFIDENCE = 0.55
        const val MAX_LOST_FRAMES = 5
        const val DEFAULT_PLATE_RADIUS_WIDTH_FRACTION = 0.09
        const val TEMPLATE_RADIUS_FACTOR = 0.65
        const val SEARCH_MARGIN_FACTOR = 0.9
        const val REFERENCE_INTERVAL_US = 33_333.0

        /** Template side as a fraction of frame width with the default plate radius (for the tap circle). */
        const val DEFAULT_TEMPLATE_SIDE_WIDTH_FRACTION = 2 * TEMPLATE_RADIUS_FACTOR * DEFAULT_PLATE_RADIUS_WIDTH_FRACTION
        private const val TAG = "PlateHubTracker"
    }
}

/** LOST points → linear interpolation between good neighbours (ends clamped), flagged; px → source. */
internal fun toSamples(result: HubTrackResult.Success): List<BarPathSample> {
    val filled = fillGaps(result.points.map { if (it.isLost) null else it.xImg to it.yImg })
    return result.points.mapIndexed { i, p ->
        BarPathSample(
            timestampMs = p.timestampUs / 1000,
            xPx = filled[i].first / result.scale,
            yPx = filled[i].second / result.scale,
            interpolated = p.isLost,
        )
    }
}

private class TrackingFailed(val failure: HubTrackResult.Failure) : Exception(failure.reason)

/**
 * The tracker core (see [PlateHubTracker]). Does not release the frames' Mats — the source owns
 * them. Buffers blurred copies of frames before the reference until the reference is known.
 *
 * @param plateRadiusPx plate radius in IMAGE px; null → [PlateHubTracker.DEFAULT_PLATE_RADIUS_WIDTH_FRACTION] · width.
 * @param onPoint called for every point as it's produced (backward-pass points arrive in reverse time order).
 */
internal suspend fun trackHub(
    frames: Flow<AnalysisFrame>,
    reference: ReferenceTap,
    plateRadiusPx: Double? = null,
    onPoint: ((TrackPoint) -> Unit)? = null,
): HubTrackResult {
    val pending = ArrayList<Pair<Long, Mat>>()  // blurred frames up to the reference
    val scratch = Mat()
    var session: HubSession? = null
    var scale = 1.0
    val points = ArrayList<TrackPoint>()
    fun record(p: TrackPoint) {
        points += p
        onPoint?.invoke(p)
    }

    // Starts tracking from the last buffered frame, then runs the backward pass over the rest.
    fun startFromPending(frameWidth: Int) {
        val (refTs, refBlurred) = pending.removeAt(pending.lastIndex)
        try {
            val s = HubSession.create(refBlurred, refTs, reference, scale, plateRadiusPx ?: PlateHubTracker.DEFAULT_PLATE_RADIUS_WIDTH_FRACTION * frameWidth)
                ?: throw TrackingFailed(HubTrackResult.Failure("tap too close to the frame edge for the template", refTs))
            session = s
            record(TrackPoint(refTs, s.refX, s.refY, 1.0))
            val back = s.newPass(refTs)
            for (i in pending.indices.reversed()) {
                val (ts, blurred) = pending[i]
                record(back.step(blurred, ts))
            }
        } finally {
            refBlurred.release()
            pending.forEach { it.second.release() }
            pending.clear()
        }
    }

    var forward: HubSession.Pass? = null
    return try {
        frames.collect { frame ->
            scale = frame.scale
            val active = session
            if (active == null) {
                if (frame.timestampUs <= reference.timestampUs || pending.isEmpty()) {
                    pending += frame.timestampUs to blurred(frame.gray, Mat())
                    if (frame.timestampUs <= reference.timestampUs) return@collect
                    // First frame is already past the tap: it is the reference.
                    startFromPending(frame.width)
                    return@collect
                }
                startFromPending(frame.width)
            }
            val s = session!!
            val pass = forward ?: s.newPass(s.refTimestampUs).also { forward = it }
            record(pass.step(blurred(frame.gray, scratch), frame.timestampUs))
        }
        if (session == null) {
            if (pending.isEmpty()) return HubTrackResult.Failure("no frames decoded", null)
            startFromPending(pending.last().let { (_, m) -> m.cols() })
        }
        HubTrackResult.Success(points.sortedBy { it.timestampUs }, scale)
    } catch (e: TrackingFailed) {
        e.failure
    } finally {
        pending.forEach { it.second.release() }
        scratch.release()
        session?.release()
    }
}

private fun blurred(src: Mat, dst: Mat): Mat {
    Imgproc.GaussianBlur(src, dst, Size(5.0, 5.0), 0.0)
    return dst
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
) {
    fun release() = template.release()

    fun newPass(startTimestampUs: Long) = Pass(startTimestampUs)

    inner class Pass(private var lastTimestampUs: Long) {
        private var x = refX
        private var y = refY
        private var lostStreak = 0

        fun step(blurredFrame: Mat, timestampUs: Long): TrackPoint {
            val interval = abs(timestampUs - lastTimestampUs)
            lastTimestampUs = timestampUs
            val margin = searchMarginPx(plateRadiusPx, interval, lostStreak)
            val match = matchInWindow(blurredFrame, template, r, x - offsetX, y - offsetY, margin)
            val score = match?.score ?: -1.0
            if (match != null && score >= PlateHubTracker.MIN_CONFIDENCE) {
                x = match.x + offsetX
                y = match.y + offsetY
                lostStreak = 0
                return TrackPoint(timestampUs, x, y, score)
            }
            lostStreak++
            if (lostStreak >= PlateHubTracker.MAX_LOST_FRAMES) {
                throw TrackingFailed(
                    HubTrackResult.Failure("lost the plate for ${PlateHubTracker.MAX_LOST_FRAMES} frames", timestampUs),
                )
            }
            return TrackPoint(timestampUs, x, y, score)
        }
    }

    companion object {
        fun create(blurredRef: Mat, refTimestampUs: Long, tap: ReferenceTap, scale: Double, plateRadiusPx: Double): HubSession? {
            val tapX = tap.xSrc * scale
            val tapY = tap.ySrc * scale
            val r = max(2, (PlateHubTracker.TEMPLATE_RADIUS_FACTOR * plateRadiusPx).roundToInt())
            val cx = tapX.roundToInt()
            val cy = tapY.roundToInt()
            if (cx - r < 0 || cy - r < 0 || cx + r >= blurredRef.cols() || cy + r >= blurredRef.rows()) return null
            val roi = blurredRef.submat(Rect(cx - r, cy - r, 2 * r + 1, 2 * r + 1))
            val template = roi.clone()
            roi.release()
            return HubSession(template, r, plateRadiusPx, tapX, tapY, refTimestampUs, tapX - cx, tapY - cy)
        }
    }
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

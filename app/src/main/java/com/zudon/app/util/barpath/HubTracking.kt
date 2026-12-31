package com.zudon.app.util.barpath

import com.zudon.app.data.video.AnalysisFrame
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.Flow
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.Rect
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc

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
 * @param maskRadiusPx radius (SOURCE px) that sizes the band left out of the camera correction; null → [plateRadiusPx].
 * @param outline the plate at [reference] (SOURCE px): its edge is followed too ([PlateEdgeTracker]). The result comes
 * from one of the two for the whole clip, never from a mix.
 * @param laterTaps the same plate's centre at later taps, sorted by time: both go on from there.
 * @param onPoint called for every point as it's produced (backward-pass points arrive in reverse time
 * order; [TrackPoint.xRef]/[yRef] are only final in the returned result).
 */
internal suspend fun trackHub(
    frames: Flow<AnalysisFrame>,
    reference: ReferenceTap,
    plateRadiusPx: Double? = null,
    maskRadiusPx: Double? = null,
    outline: PlateOutline? = null,
    laterTaps: List<ReferenceTap> = emptyList(),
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
        val point = t.point.chosen(atEdge = session?.edgeLeads == true)
        onPoint?.invoke(point)
        onFrame?.invoke(point, t.homography?.let { Homography.apply(it, point.xImg, point.yImg) }, gray, scale)
    }

    // Lost for too long ([HubSession.Pass.isLost]): ask for a new tap on this frame and continue, or fail.
    suspend fun handleLost(pass: HubSession.Pass, gray: Mat, timestampUs: Long) {
        if (!pass.isLost) return
        val failure = HubTrackResult.Failure("lost the plate", timestampUs)
        val tap = onLost?.invoke(timestampUs, gray, scale) ?: throw TrackingFailed(failure)
        if (!pass.goOnFrom(gray, tap.xSrc * scale, tap.ySrc * scale)) throw TrackingFailed(failure)
    }

    // Starts tracking from the last buffered frame, then runs the backward pass over the rest.
    suspend fun startFromPending(frameWidth: Int) {
        val (refTs, refGray) = pending.removeAt(pending.lastIndex)
        try {
            val radius = plateRadiusPx?.times(scale) ?: (PlateHubTracker.DEFAULT_PLATE_RADIUS_WIDTH_FRACTION * frameWidth)
            val maskRadius = maskRadiusPx?.times(scale) ?: radius
            val s = HubSession.create(refGray, refTs, reference, scale, radius, maskRadius, outline?.scaled(scale), motion, orbStride, timings)
                ?: throw TrackingFailed(HubTrackResult.Failure("tap too close to the frame edge for the template", refTs))
            session = s
            val edge = s.edgeTracker?.start(refGray, refTs)
            record(Tracked(TrackPoint(refTs, s.refX, s.refY, 1.0, homographyAccepted = true, edge = edge), Homography.IDENTITY), refGray)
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
    var nextTap = 0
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
            while (nextTap < laterTaps.size && frame.timestampUs >= laterTaps[nextTap].timestampUs) {
                val tap = laterTaps[nextTap++]
                pass.goOnFrom(frame.gray, tap.xSrc * scale, tap.ySrc * scale)
            }
            record(pass.step(frame.gray, frame.timestampUs), frame.gray)
            handleLost(pass, frame.gray, frame.timestampUs)
            waitStart = System.nanoTime()
        }
        if (session == null) {
            if (pending.isEmpty()) return HubTrackResult.Failure("no frames decoded", null)
            startFromPending(pending.last().second.cols())
        }
        val atEdge = session?.edgeLeads == true
        HubTrackResult.Success(compensated(tracked.map { Tracked(it.point.chosen(atEdge), it.homography) }), scale)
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
    val edgeTracker: PlateEdgeTracker?,
    val orbStride: Int,
    val timings: StageTimings?,
) {
    /** The result comes from the plate's edge, as far as the clip has been tracked. */
    val edgeLeads: Boolean get() = edgeTracker?.leads == true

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
        private var templateNumber = 0
        private var lostStreak = 0
        private var lostUs = 0L
        private val edge = edgeTracker?.newPass()

        /** The template is gone after [PlateHubTracker.MAX_LOST_FRAMES] lost frames in a row that took
         * [PlateHubTracker.MIN_LOST_US], until [retemplate] or until the edge shows where the plate is. */
        private val isTemplateLost: Boolean
            get() = lostStreak >= PlateHubTracker.MAX_LOST_FRAMES && lostUs >= PlateHubTracker.MIN_LOST_US

        /** The user has to tap the plate again. */
        val isLost: Boolean get() = if (edge != null && edgeLeads) edge.isLost else isTemplateLost

        /** Goes on from the plate's centre at ([tapX],[tapY]) (working px). False when that can't work. */
        fun goOnFrom(gray: Mat, tapX: Double, tapY: Double): Boolean {
            edge?.moveTo(tapX, tapY)
            return retemplate(gray, tapX, tapY) || edge != null && edgeLeads
        }

        /** New template cut from [gray] around ([tapX],[tapY]) (working px); continues from there.
         * False when the tap is too close to the frame edge. */
        private fun retemplate(gray: Mat, tapX: Double, tapY: Double): Boolean {
            val cx = tapX.roundToInt()
            val cy = tapY.roundToInt()
            if (cx - r < 0 || cy - r < 0 || cx + r >= gray.cols() || cy + r >= gray.rows()) return false
            val frameBlurred = blurred(gray, Mat())
            val roi = frameBlurred.submat(Rect(cx - r, cy - r, 2 * r + 1, 2 * r + 1))
            passTemplate = roi.clone().also { extraTemplates += it }
            templateNumber = extraTemplates.size
            roi.release()
            frameBlurred.release()
            passOffsetX = tapX - cx
            passOffsetY = tapY - cy
            x = tapX
            y = tapY
            lostStreak = 0
            lostUs = 0L
            return true
        }
        private var framesInPass = 0
        private var lastGoodHomography = Homography.IDENTITY
        private var rejectedInARow = 0

        fun step(gray: Mat, timestampUs: Long): Tracked {
            val interval = abs(timestampUs - lastTimestampUs)
            lastTimestampUs = timestampUs
            val score = if (isTemplateLost) -1.0 else matchTemplate(gray, interval)
            val seesPlate = score >= PlateHubTracker.MIN_CONFIDENCE
            val edgePoint = edge?.let { timed(Stage.EDGE) { it.step(gray, timestampUs, interval, if (seesPlate) x to y else null) } }
            edgePoint?.let { edgeTracker?.count(it, templateSeesPlate = seesPlate) }
            // Lost frames keep the last good position (also used to centre the background mask).
            val point = TrackPoint(timestampUs, x, y, score, edge = edgePoint, templateNumber = templateNumber)
            if (!seesPlate && edgeLeads && edgePoint?.lost == false) {
                // The edge shows where the plate is, so the template isn't looked for all over the picture.
                x = edgePoint.x
                y = edgePoint.y
                lostStreak = 0
                lostUs = 0L
            }
            return withCamera(gray, point)
        }

        /** Moves to the best match in the window around the last place and returns its score. */
        private fun matchTemplate(gray: Mat, interval: Long): Double {
            val margin = searchMarginPx(plateRadiusPx, interval, lostStreak)
            val blurredFrame = timed(Stage.BLUR) { blurred(gray, blurScratch) }
            val match = timed(Stage.TEMPLATE) { matchInWindow(blurredFrame, passTemplate, r, x - passOffsetX, y - passOffsetY, margin) }
            val score = match?.score ?: -1.0
            if (match != null && score >= PlateHubTracker.MIN_CONFIDENCE) {
                x = match.x + passOffsetX
                y = match.y + passOffsetY
                lostStreak = 0
                lostUs = 0L
            } else {
                // The caller checks [isLost] after recording this frame (re-tap or fail).
                lostStreak++
                lostUs += interval
            }
            return score
        }

        private fun withCamera(gray: Mat, point: TrackPoint): Tracked {
            framesInPass++
            if (compensator == null) return Tracked(point, Homography.IDENTITY)
            if (framesInPass % orbStride != 0) return Tracked(point, null)
            val estimate = compensator.estimate(gray, point.chosen(edgeLeads).xImg)
            val h = estimate.homography
            // Wider limits only for a match spread over the picture: one in a small part may be the lifter, not the camera.
            val widening = if (estimate.quarters >= CameraMotionCompensator.MIN_HOMOGRAPHY_QUARTERS) rejectedInARow else 0
            val accepted = h != null && homographyAcceptable(
                lastGoodHomography, h, estimate.inliers, estimate.matches, gray.cols(), gray.rows(), widening,
            )
            val measured = point.copy(
                inliers = estimate.inliers, homographyAccepted = accepted,
                cameraModel = estimate.model, inlierQuarters = estimate.quarters,
            )
            rejectedInARow = if (accepted) 0 else rejectedInARow + 1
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
            maskRadiusPx: Double,
            outline: PlateOutline?,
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
            val compensator = if (motion) CameraMotionCompensator(refGray, tapX, maskRadiusPx, timings) else null
            return HubSession(
                template, r, plateRadiusPx, tapX, tapY, refTimestampUs, tapX - cx, tapY - cy,
                compensator, outline?.let { PlateEdgeTracker(it) }, orbStride.coerceAtLeast(1), timings,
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

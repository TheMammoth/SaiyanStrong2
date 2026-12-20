package com.saiyanstrong.util.barpath

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import com.saiyanstrong.domain.model.BarPathSample
import org.opencv.android.Utils
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfByte
import org.opencv.core.MatOfFloat
import org.opencv.core.MatOfPoint
import org.opencv.core.MatOfPoint2f
import org.opencv.core.MatOfDouble
import org.opencv.core.Point
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import org.opencv.video.Video
import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Hub template side as a fraction of the video's shorter side (hub + a ring of plate). */
const val HUB_PATCH_FRACTION = 0.08

/**
 * Markerless plate tracker for offline (recorded/uploaded) videos — no coloured marker needed.
 *
 * Per rep (bottom tap → top tap), at half resolution, grayscale:
 *  - **Templates**: a patch around the plate hub at EACH tap (two fixed anchors, so the lit bottom
 *    and the often-backlit top both match), plus a running template refreshed on strong matches
 *    that an anchor confirms (follows gradual appearance change without drifting onto the body).
 *  - **Camera motion**: background corners (a vertical band around the bar — the lifter — is masked
 *    out) tracked with pyramidal Lucas-Kanade, fitted to a similarity transform with RANSAC
 *    ([estimateSimilarityRansac]). It predicts where to search next frame, and is accumulated into a
 *    frame→first-frame map so the physics gets shake-free [BarPathSample.stableXPx]/[stableYPx].
 *  - **Matching**: TM_CCOEFF_NORMED in a window around the prediction; below [ACCEPT_SCORE] the frame
 *    is a gap (position coasts on the camera-motion prediction, window widens via [searchRadii]); gaps
 *    are filled by interpolation ([fillGaps]) and the last frame is anchored to the top tap.
 *
 * Frames come from [BarPathVideoDecoder.decodeGrayFrames] (sequential, real timestamps); if that
 * fails it reruns via MediaMetadataRetriever. If markerless tracking fails outright (OpenCV missing,
 * featureless tap, too few confident frames) it falls back to the colour tracker.
 */
class MarkerlessPlateTracker @Inject constructor(
    private val frameTracker: BarPathFrameTracker,
    private val decoder: BarPathVideoDecoder,
    private val colorFallback: ColorPlateTracker
) : BarPathVideoTracker {

    override suspend fun trackRep(
        videoPath: String,
        bottom: RepMark,
        top: RepMark,
        onProgress: ((Float) -> Unit)?,
        onSample: ((BarPathSample) -> Unit)?
    ): List<BarPathSample> {
        val markerless = runCatching { trackMarkerless(videoPath, bottom, top, onProgress, onSample) }.getOrNull()
        if (markerless != null && markerless.size >= 2) return markerless
        onProgress?.invoke(0f)
        return colorFallback.trackRep(videoPath, bottom, top, onProgress, onSample)
    }

    private class Setup(
        val videoPath: String,
        val early: RepMark,
        val late: RepMark,
        val loMs: Long,
        val hiMs: Long,
        val intervalMs: Long,
        val videoW: Int,
        val videoH: Int,
        val rotation: Int,
        val patch: Int,
        val anchors: List<Mat>
    )

    private fun trackMarkerless(
        videoPath: String,
        bottom: RepMark,
        top: RepMark,
        onProgress: ((Float) -> Unit)?,
        onSample: ((BarPathSample) -> Unit)?
    ): List<BarPathSample>? {
        if (!OpenCvInitializer.ensureInitialized()) return null
        val (early, late) = if (bottom.atMs <= top.atMs) bottom to top else top to bottom
        val (videoW, videoH) = frameTracker.videoDimensions(videoPath)
        if (videoW <= 0 || videoH <= 0) return null
        val (rawIntervalMs, durationMs) = frameTracker.readTiming(videoPath, null)
        if (durationMs <= 0L) return null
        val loMs = early.atMs.coerceIn(0L, durationMs)
        val hiMs = late.atMs.coerceIn(0L, durationMs)
        val intervalMs = maxOf(rawIntervalMs, (hiMs - loMs).coerceAtLeast(1L) / MAX_SAMPLES)
            .coerceAtLeast(MIN_INTERVAL_MS)
        val patch = (min(videoW, videoH) * HUB_PATCH_FRACTION * SCALE).roundToInt().coerceAtLeast(MIN_PATCH)

        val anchorEarly = anchorPatch(videoPath, early, patch) ?: return null
        if (!hasTexture(anchorEarly)) { anchorEarly.release(); return null }
        val anchorLate = anchorPatch(videoPath, late, patch)?.let { m ->
            if (hasTexture(m)) m else { m.release(); null }
        }
        val anchors = listOfNotNull(anchorEarly, anchorLate)
        val setup = Setup(
            videoPath, early, late, loMs, hiMs, intervalMs, videoW, videoH,
            readRotation(videoPath), patch, anchors
        )
        return try {
            try {
                runPass(setup, streaming = true, onProgress, onSample)
            } catch (sourceFailure: Throwable) {
                runPass(setup, streaming = false, onProgress, onSample)
            }
        } finally {
            anchors.forEach { it.release() }
        }
    }

    /** One tracking pass over the rep. Throws if the frame source fails (caller retries other source). */
    private fun runPass(
        setup: Setup,
        streaming: Boolean,
        onProgress: ((Float) -> Unit)?,
        onSample: ((BarPathSample) -> Unit)?
    ): List<BarPathSample>? {
        val patch = setup.patch
        val baseRx = (patch * 0.6).roundToInt().coerceAtLeast(8)
        val baseRy = (patch * 1.5).roundToInt().coerceAtLeast(16)
        val bandHalf = max(3.0 * patch, 0.12 * setup.videoW * SCALE)
        val expected = ((setup.hiMs - setup.loMs) / setup.intervalMs + 1).toFloat()

        val timestamps = ArrayList<Long>()
        val detections = ArrayList<Pair<Double, Double>?>()
        val toRefs = ArrayList<SimilarityTransform>()
        var prev: Mat? = null
        var running: Mat? = null
        var pos = setup.early.xPx * SCALE to setup.early.yPx * SCALE
        var toRef = SimilarityTransform.IDENTITY
        var miss = 0

        try {
            val frames = forEachGrayFrame(setup, streaming) { gray, ts ->
                val previous = prev
                if (previous == null) {
                    detections.add(pos) // first frame = the early tap itself
                } else {
                    val motion = estimateCameraMotion(previous, gray, pos.first, bandHalf)
                    val predicted = motion.apply(pos.first, pos.second)
                    toRef = toRef.after(motion.inverse() ?: SimilarityTransform.IDENTITY)
                    val (rx, ry) = searchRadii(baseRx, baseRy, miss)
                    val anchorBest = setup.anchors.mapNotNull { matchInWindow(gray, it, predicted, rx, ry) }
                        .maxByOrNull { it.third }
                    val runningBest = running?.let { matchInWindow(gray, it, predicted, rx, ry) }
                    val best = listOfNotNull(anchorBest, runningBest).maxByOrNull { it.third }
                    if (best != null && best.third >= ACCEPT_SCORE) {
                        pos = best.first to best.second
                        miss = 0
                        detections.add(pos)
                        // Refresh the running template only when an anchor also agrees this is the plate.
                        if (best.third >= UPDATE_SCORE && (anchorBest?.third ?: 0.0) >= ACCEPT_SCORE) {
                            cropPatch(gray, pos.first, pos.second, patch)?.let { fresh ->
                                running?.release()
                                running = fresh
                            }
                        }
                    } else {
                        pos = predicted
                        miss++
                        detections.add(null)
                    }
                    previous.release()
                }
                prev = gray.clone()
                timestamps.add(ts)
                toRefs.add(toRef)
                onSample?.invoke(BarPathSample(ts, pos.first / SCALE, pos.second / SCALE))
                onProgress?.invoke((timestamps.size / expected).coerceIn(0f, 1f))
            }
            if (frames == 0) throw IllegalStateException("frame source produced no frames")
        } finally {
            prev?.release()
            running?.release()
        }

        if (timestamps.size < 2) return null
        // The top tap is ground truth on the frame it was made on.
        if (abs(timestamps.last() - setup.late.atMs) <= setup.intervalMs) {
            detections[detections.lastIndex] = setup.late.xPx * SCALE to setup.late.yPx * SCALE
        }
        val detectedFraction = detections.count { it != null }.toDouble() / detections.size
        if (detectedFraction < MIN_DETECTED_FRACTION) return null

        val filled = fillGaps(detections)
        return timestamps.indices.map { i ->
            val (x, y) = filled[i]
            val (sx, sy) = toRefs[i].apply(x, y)
            BarPathSample(
                timestampMs = timestamps[i],
                xPx = x / SCALE, yPx = y / SCALE,
                stableXPx = sx / SCALE, stableYPx = sy / SCALE
            )
        }
    }

    /**
     * Emits half-res, rotation-applied grayscale frames over the rep window; returns the frame count.
     * The [Mat] is only valid during [onGray].
     */
    private fun forEachGrayFrame(setup: Setup, streaming: Boolean, onGray: (Mat, Long) -> Unit): Int {
        if (streaming) {
            return decoder.decodeGrayFrames(setup.videoPath, setup.loMs, setup.hiMs, setup.intervalMs) { luma, w, h, ts ->
                val raw = Mat(h, w, CvType.CV_8UC1)
                raw.put(0, 0, luma)
                val rotated = rotate(raw, setup.rotation)
                if (rotated !== raw) raw.release()
                if (rotated.cols() != setup.videoW || rotated.rows() != setup.videoH) {
                    rotated.release()
                    throw IllegalStateException("decoded ${rotated.cols()}x${rotated.rows()} != video ${setup.videoW}x${setup.videoH}")
                }
                val half = Mat()
                Imgproc.resize(rotated, half, Size(), SCALE, SCALE, Imgproc.INTER_AREA)
                rotated.release()
                try { onGray(half, ts) } finally { half.release() }
            }
        }
        var count = 0
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(setup.videoPath)
            var ts = setup.loMs
            while (ts <= setup.hiMs) {
                val bitmap = retriever.getFrameAtTime(ts * 1000, MediaMetadataRetriever.OPTION_CLOSEST)
                if (bitmap != null) {
                    val half = bitmapToGrayHalf(bitmap)
                    bitmap.recycle()
                    try { onGray(half, ts) } finally { half.release() }
                    count++
                }
                ts += setup.intervalMs
            }
        } finally {
            retriever.release()
        }
        return count
    }

    /** Half-res grayscale patch around a tap, from the frame the tap was made on. */
    private fun anchorPatch(videoPath: String, mark: RepMark, patch: Int): Mat? {
        val bitmap = frameTracker.extractFrameAt(videoPath, mark.atMs) ?: return null
        val gray = bitmapToGrayHalf(bitmap)
        bitmap.recycle()
        return try { cropPatch(gray, mark.xPx * SCALE, mark.yPx * SCALE, patch) } finally { gray.release() }
    }

    private fun bitmapToGrayHalf(bitmap: Bitmap): Mat {
        val rgba = Mat()
        Utils.bitmapToMat(bitmap, rgba)
        val gray = Mat()
        Imgproc.cvtColor(rgba, gray, Imgproc.COLOR_RGBA2GRAY)
        rgba.release()
        val half = Mat()
        Imgproc.resize(gray, half, Size(), SCALE, SCALE, Imgproc.INTER_AREA)
        gray.release()
        return half
    }

    /** A copy of the [patch]×[patch] square centred on (cx, cy); null if it doesn't fit in the frame. */
    private fun cropPatch(gray: Mat, cx: Double, cy: Double, patch: Int): Mat? {
        val x0 = (cx - patch / 2.0).roundToInt()
        val y0 = (cy - patch / 2.0).roundToInt()
        if (x0 < 0 || y0 < 0 || x0 + patch > gray.cols() || y0 + patch > gray.rows()) return null
        val view = gray.submat(y0, y0 + patch, x0, x0 + patch)
        val copy = view.clone()
        view.release()
        return copy
    }

    private fun hasTexture(patch: Mat): Boolean {
        val mean = MatOfDouble()
        val std = MatOfDouble()
        Core.meanStdDev(patch, mean, std)
        val sd = std.toArray().firstOrNull() ?: 0.0
        mean.release()
        std.release()
        return sd >= MIN_TEXTURE_STD
    }

    /** Best normalised-correlation match of [template] near [predicted]: (centreX, centreY, score). */
    private fun matchInWindow(
        gray: Mat,
        template: Mat,
        predicted: Pair<Double, Double>,
        rx: Int,
        ry: Int
    ): Triple<Double, Double, Double>? {
        val tw = template.cols()
        val th = template.rows()
        val x0 = (predicted.first - rx - tw / 2.0).roundToInt().coerceAtLeast(0)
        val y0 = (predicted.second - ry - th / 2.0).roundToInt().coerceAtLeast(0)
        val x1 = (predicted.first + rx + tw / 2.0).roundToInt().coerceAtMost(gray.cols())
        val y1 = (predicted.second + ry + th / 2.0).roundToInt().coerceAtMost(gray.rows())
        if (x1 - x0 < tw || y1 - y0 < th) return null
        val roi = gray.submat(y0, y1, x0, x1)
        val result = Mat()
        try {
            Imgproc.matchTemplate(roi, template, result, Imgproc.TM_CCOEFF_NORMED)
            val mm = Core.minMaxLoc(result)
            if (mm.maxVal.isNaN()) return null
            return Triple(x0 + mm.maxLoc.x + tw / 2.0, y0 + mm.maxLoc.y + th / 2.0, mm.maxVal)
        } finally {
            roi.release()
            result.release()
        }
    }

    /**
     * Camera motion prev→curr from background features: Shi-Tomasi corners outside a vertical band
     * around the bar ([excludeX] ± [bandHalf], where the lifter is), LK optical flow, RANSAC
     * similarity. Identity when the background is too featureless to tell.
     */
    private fun estimateCameraMotion(prev: Mat, curr: Mat, excludeX: Double, bandHalf: Double): SimilarityTransform {
        val mask = Mat(prev.rows(), prev.cols(), CvType.CV_8UC1, Scalar(255.0))
        Imgproc.rectangle(
            mask, Point(excludeX - bandHalf, 0.0), Point(excludeX + bandHalf, prev.rows().toDouble()),
            Scalar(0.0), -1
        )
        val corners = MatOfPoint()
        Imgproc.goodFeaturesToTrack(prev, corners, MAX_CORNERS, CORNER_QUALITY, MIN_CORNER_DISTANCE, mask)
        mask.release()
        val points = corners.toArray()
        corners.release()
        if (points.size < MIN_BACKGROUND_POINTS) return SimilarityTransform.IDENTITY

        val prevPts = MatOfPoint2f(*points)
        val nextPts = MatOfPoint2f()
        val status = MatOfByte()
        val err = MatOfFloat()
        try {
            Video.calcOpticalFlowPyrLK(prev, curr, prevPts, nextPts, status, err)
            val ok = status.toArray()
            val next = nextPts.toArray()
            val src = ArrayList<Pair<Double, Double>>()
            val dst = ArrayList<Pair<Double, Double>>()
            for (i in points.indices) {
                if (i < ok.size && i < next.size && ok[i].toInt() == 1) {
                    src.add(points[i].x to points[i].y)
                    dst.add(next[i].x to next[i].y)
                }
            }
            return estimateSimilarityRansac(src, dst) ?: SimilarityTransform.IDENTITY
        } finally {
            prevPts.release()
            nextPts.release()
            status.release()
            err.release()
        }
    }

    /** Codec output is in the stored orientation; rotate it to display orientation like getFrameAtTime. */
    private fun rotate(src: Mat, degrees: Int): Mat {
        val code = when (((degrees % 360) + 360) % 360) {
            90 -> Core.ROTATE_90_CLOCKWISE
            180 -> Core.ROTATE_180
            270 -> Core.ROTATE_90_COUNTERCLOCKWISE
            else -> return src
        }
        val out = Mat()
        Core.rotate(src, out, code)
        return out
    }

    private fun readRotation(videoPath: String): Int {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(videoPath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
        } finally {
            retriever.release()
        }
    }

    private companion object {
        const val SCALE = 0.5                  // work at half resolution
        const val MIN_PATCH = 16
        const val MIN_TEXTURE_STD = 8.0        // a flat patch can't be matched — use the colour tracker
        const val ACCEPT_SCORE = 0.5           // TM_CCOEFF_NORMED; below = gap
        const val UPDATE_SCORE = 0.8           // refresh the running template
        const val MIN_DETECTED_FRACTION = 0.4  // fewer confident frames than this = give up
        const val MAX_SAMPLES = 150L
        const val MIN_INTERVAL_MS = 5L
        const val MAX_CORNERS = 150
        const val CORNER_QUALITY = 0.01
        const val MIN_CORNER_DISTANCE = 8.0
        const val MIN_BACKGROUND_POINTS = 8
    }
}

package com.saiyanstrong.util.barpath

import com.saiyanstrong.domain.model.CameraModel
import org.opencv.calib3d.Calib3d
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.DMatch
import org.opencv.core.Mat
import org.opencv.core.MatOfDMatch
import org.opencv.core.MatOfKeyPoint
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.core.Rect
import org.opencv.core.Scalar
import org.opencv.features2d.BFMatcher
import org.opencv.features2d.ORB
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Removes hand-held camera motion: estimates, per frame, the homography mapping that frame onto
 * the REFERENCE frame, from background features only, so the hub point can be expressed in the
 * reference frame's coordinates (shake no longer reads as bar speed).
 *
 * Background = everything outside a full-height vertical band centred on the plate's x, 2 plate
 * diameters wide (the lifter and the bar move; the rack, walls, floor and ceiling don't). ORB
 * (2000 features) inside that mask; reference features are computed once. Each frame is matched
 * straight to the reference (BFMatcher Hamming + cross-check, best 500), not to the previous frame,
 * so errors don't accumulate. RANSAC homography; when its inliers sit in only one part of the picture it
 * bends freely at the plate, so a similarity (move, turn, zoom) is used instead. 3 px first, and 5 px when
 * nothing could be trusted at 3 (a shaking phone bends the picture). No trusted fit → no estimate, and the
 * caller falls back to the last good one and flags the frame LOW_STABILITY.
 */
class CameraMotionCompensator(
    reference: Mat,
    referencePlateX: Double,
    private val plateRadiusPx: Double,
    private val timings: StageTimings? = null,
) : AutoCloseable {

    private val orb = ORB.create(N_FEATURES)
    private val matcher = BFMatcher.create(Core.NORM_HAMMING, true)
    private val refKeypoints = MatOfKeyPoint()
    private val refDescriptors = Mat()
    private val refPoints: Array<Point>

    init {
        detect(reference, referencePlateX, refKeypoints, refDescriptors)
        refPoints = refKeypoints.toArray().map { it.pt }.toTypedArray()
    }

    val referenceFeatureCount: Int get() = refPoints.size

    /** Homography current → reference, or null (with the inlier count) when it can't be trusted. */
    fun estimate(gray: Mat, plateX: Double): MotionEstimate {
        val keypoints = MatOfKeyPoint()
        val descriptors = Mat()
        val matches = MatOfDMatch()
        try {
            timed(Stage.ORB) { detect(gray, plateX, keypoints, descriptors) }
            if (descriptors.empty() || refDescriptors.empty()) return MotionEstimate(null, 0, 0)
            val best = timed(Stage.MATCH) {
                matcher.match(descriptors, refDescriptors, matches)
                matches.toArray().sortedBy { it.distance }.take(MAX_MATCHES)
            }
            if (best.size < MIN_INLIERS) return MotionEstimate(null, 0, best.size)
            return timed(Stage.HOMOGRAPHY) { fitMotion(keypoints, best, gray.cols(), gray.rows()) }
        } finally {
            keypoints.release()
            descriptors.release()
            matches.release()
        }
    }

    private fun fitMotion(keypoints: MatOfKeyPoint, best: List<DMatch>, width: Int, height: Int): MotionEstimate {
        val current = keypoints.toArray()
        val from = best.map { current[it.queryIdx].pt }
        val src = MatOfPoint2f(*from.toTypedArray())
        val dst = MatOfPoint2f(*best.map { refPoints[it.trainIdx] }.toTypedArray())
        fun fit(model: CameraModel, thresholdPx: Double): MotionEstimate {
            val inlierMask = Mat()
            val m = when (model) {
                CameraModel.HOMOGRAPHY -> Calib3d.findHomography(src, dst, Calib3d.RANSAC, thresholdPx, inlierMask)
                CameraModel.SIMILARITY -> Calib3d.estimateAffinePartial2D(src, dst, inlierMask, Calib3d.RANSAC, thresholdPx)
            }
            try {
                if (m.empty()) return MotionEstimate(null, 0, best.size)
                val inliers = from.filterIndexed { i, _ -> inlierMask.get(i, 0)[0] != 0.0 }
                val quarters = quartersCovered(inliers, width, height)
                val trusted = inliers.size >= MIN_INLIERS && inliers.size >= MIN_INLIER_RATIO * best.size
                if (!trusted) return MotionEstimate(null, inliers.size, best.size, quarters = quarters)
                // A similarity has two rows; the third is 0 0 1.
                val values = DoubleArray(9) { if (it / 3 < m.rows()) m.get(it / 3, it % 3)[0] else if (it == 8) 1.0 else 0.0 }
                return MotionEstimate(Homography.normalize(values), inliers.size, best.size, model, quarters)
            } finally {
                m.release()
                inlierMask.release()
            }
        }
        try {
            var failed = MotionEstimate(null, 0, best.size)
            for (thresholdPx in RANSAC_THRESHOLDS_PX) {
                val homography = fit(CameraModel.HOMOGRAPHY, thresholdPx)
                if (homography.homography != null && homography.quarters >= MIN_HOMOGRAPHY_QUARTERS) return homography
                val similarity = fit(CameraModel.SIMILARITY, thresholdPx)
                if (similarity.homography != null) return similarity
                // Half the picture is still enough for a homography; one corner is not.
                if (homography.homography != null && homography.quarters == MIN_HOMOGRAPHY_QUARTERS - 1) return homography
                failed = MotionEstimate(null, maxOf(homography.inliers, similarity.inliers), best.size, quarters = homography.quarters)
            }
            return failed
        } finally {
            src.release()
            dst.release()
        }
    }

    private fun detect(gray: Mat, plateX: Double, keypoints: MatOfKeyPoint, descriptors: Mat) {
        val mask = backgroundMask(gray.cols(), gray.rows(), plateX)
        try {
            orb.detectAndCompute(gray, mask, keypoints, descriptors)
        } finally {
            mask.release()
        }
    }

    /** 255 = background (usable), 0 = the band around the plate where the lifter and bar move. */
    private fun backgroundMask(width: Int, height: Int, plateX: Double): Mat {
        val mask = Mat(height, width, CvType.CV_8UC1, Scalar(255.0))
        val (x0, x1) = maskBand(width, plateX, plateRadiusPx)
        if (x1 > x0) {
            val band = mask.submat(Rect(x0, 0, x1 - x0, height))
            band.setTo(Scalar(0.0))
            band.release()
        }
        return mask
    }

    private inline fun <T> timed(stage: Stage, block: () -> T): T {
        val start = System.nanoTime()
        try {
            return block()
        } finally {
            timings?.add(stage, System.nanoTime() - start)
        }
    }

    override fun close() {
        refKeypoints.release()
        refDescriptors.release()
    }

    companion object {
        const val N_FEATURES = 2000
        const val MAX_MATCHES = 500
        const val MIN_INLIERS = 30
        val RANSAC_THRESHOLDS_PX = doubleArrayOf(3.0, 5.0)
        /** A homography needs background points in at least this many quarters of the picture … */
        const val MIN_HOMOGRAPHY_QUARTERS = 3
        /** … and a quarter counts from this many points. */
        const val MIN_POINTS_PER_QUARTER = 5
        const val BAND_PLATE_DIAMETERS = 2.0
    }
}

/** [homography] (row-major 3×3, h[8] = 1) maps current-frame px → reference-frame px; null = untrusted.
 * [matches] = matches RANSAC was given (the inlier ratio's denominator). [quarters] = quarters of the picture
 * with inliers in them. */
class MotionEstimate(
    val homography: DoubleArray?,
    val inliers: Int,
    val matches: Int = 0,
    val model: CameraModel? = null,
    val quarters: Int = 0,
)

/** How many of the picture's four quarters hold at least [CameraMotionCompensator.MIN_POINTS_PER_QUARTER] of [points]. */
internal fun quartersCovered(points: List<Point>, width: Int, height: Int): Int = points
    .groupingBy { (it.x > width / 2.0) to (it.y > height / 2.0) }.eachCount()
    .count { it.value >= CameraMotionCompensator.MIN_POINTS_PER_QUARTER }

/** A homography may move the frame centre at most this fraction of the frame width from the last good one. */
const val MAX_HOMOGRAPHY_SHIFT_FRACTION = 0.05
/** … change its scale by at most this fraction … */
const val MAX_HOMOGRAPHY_SCALE_CHANGE = 0.03
/** … and its rotation by at most this many degrees. */
const val MAX_HOMOGRAPHY_ROTATION_DEG = 2.0
/** At least this fraction of the matches must be RANSAC inliers. */
const val MIN_INLIER_RATIO = 0.25
/** After rejected frames the phone may have moved further: the three limits grow up to this many times. */
const val MAX_LIMIT_GROWTH = 3

/**
 * Sanity check of a new camera homography [next] against the previous GOOD one [previous] (both
 * current → reference). Rejected if, between them, the frame centre moves more than 5% of the frame
 * width, the scale changes more than 3% or the rotation more than 2°, or fewer than 25% of the
 * matches are inliers. A rejected frame reuses [previous]; each one in a row ([rejectedInARow]) widens the
 * movement limits by one step, or a phone that moved on would be rejected for the rest of the video. Pure.
 */
internal fun homographyAcceptable(
    previous: DoubleArray,
    next: DoubleArray,
    inliers: Int,
    matches: Int,
    frameWidth: Int,
    frameHeight: Int,
    rejectedInARow: Int = 0,
): Boolean {
    val growth = min(1 + rejectedInARow, MAX_LIMIT_GROWTH)
    if (matches <= 0 || inliers.toDouble() / matches < MIN_INLIER_RATIO) return false
    val cx = frameWidth / 2.0
    val cy = frameHeight / 2.0
    val (px, py) = Homography.apply(previous, cx, cy)
    val (nx, ny) = Homography.apply(next, cx, cy)
    if (Math.hypot(nx - px, ny - py) > growth * MAX_HOMOGRAPHY_SHIFT_FRACTION * frameWidth) return false
    val prevScale = Homography.scale(previous)
    val nextScale = Homography.scale(next)
    if (prevScale <= 0.0 || nextScale <= 0.0 || abs(nextScale / prevScale - 1.0) > growth * MAX_HOMOGRAPHY_SCALE_CHANGE) return false
    var rotation = Math.toDegrees(Homography.rotation(next) - Homography.rotation(previous))
    while (rotation > 180) rotation -= 360
    while (rotation < -180) rotation += 360
    return abs(rotation) <= growth * MAX_HOMOGRAPHY_ROTATION_DEG
}

/** The masked band covers at most this fraction of the frame width. */
internal const val MAX_BAND_WIDTH_FRACTION = 0.6

/**
 * Column range [x0, x1) of the masked-out band: 2 plate diameters wide, centred on [plateX], clamped,
 * but never wider than [MAX_BAND_WIDTH_FRACTION] of the frame — a big plate close to the camera (a
 * 45 cm bumper filling a third of the frame) would otherwise mask the whole picture, leave no
 * background features and flag every frame as camera movement.
 */
internal fun maskBand(width: Int, plateX: Double, plateRadiusPx: Double): Pair<Int, Int> {
    val half = min(CameraMotionCompensator.BAND_PLATE_DIAMETERS * plateRadiusPx, MAX_BAND_WIDTH_FRACTION * width / 2.0)
    val x0 = (plateX - half).roundToInt().coerceIn(0, width)
    val x1 = (plateX + half).roundToInt().coerceIn(0, width)
    return x0 to x1
}

/** Row-major 3×3 homography helpers (pure; same math as Core.perspectiveTransform for one point). */
internal object Homography {
    val IDENTITY = doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0)

    fun normalize(h: DoubleArray): DoubleArray = if (h[8] == 0.0) h.copyOf() else DoubleArray(9) { h[it] / h[8] }

    /** Uniform scale of the linear part: √|det|. */
    fun scale(h: DoubleArray): Double {
        val n = normalize(h)
        return Math.sqrt(abs(n[0] * n[4] - n[1] * n[3]))
    }

    /** In-plane rotation of the linear part (radians). */
    fun rotation(h: DoubleArray): Double {
        val n = normalize(h)
        return Math.atan2(n[3] - n[1], n[0] + n[4])
    }

    fun apply(h: DoubleArray, x: Double, y: Double): Pair<Double, Double> {
        val w = h[6] * x + h[7] * y + h[8]
        return (h[0] * x + h[1] * y + h[2]) / w to (h[3] * x + h[4] * y + h[5]) / w
    }

    /** Element-wise blend of two normalised homographies — fine for the small frame-to-frame change. */
    fun lerp(a: DoubleArray, b: DoubleArray, t: Double): DoubleArray {
        val na = normalize(a)
        val nb = normalize(b)
        return DoubleArray(9) { na[it] + (nb[it] - na[it]) * t }
    }
}

/**
 * Fills the homographies of frames that skipped ORB (null) by interpolating between the nearest
 * computed neighbours in time; frames before the first / after the last computed one take its value.
 * [timestamps] must be sorted. All-null input → identity everywhere.
 */
internal fun interpolateHomographies(timestamps: List<Long>, homographies: List<DoubleArray?>): List<DoubleArray> {
    val known = homographies.indices.filter { homographies[it] != null }
    if (known.isEmpty()) return homographies.map { Homography.IDENTITY.copyOf() }
    return homographies.indices.map { i ->
        homographies[i]?.let { return@map it }
        val before = known.lastOrNull { it < i }
        val after = known.firstOrNull { it > i }
        when {
            before == null -> homographies[after!!]!!
            after == null -> homographies[before]!!
            else -> {
                val span = (timestamps[after] - timestamps[before]).toDouble()
                val t = if (span > 0) (timestamps[i] - timestamps[before]) / span else 0.0
                Homography.lerp(homographies[before]!!, homographies[after]!!, t)
            }
        }
    }
}

enum class Stage { DECODE_WAIT, BLUR, TEMPLATE, EDGE, ORB, MATCH, HOMOGRAPHY }

/** Accumulated wall time per pipeline stage, for the on-device timing log. Not thread-safe. */
class StageTimings {
    private val nanos = LongArray(Stage.entries.size)
    var frames = 0
        private set
    var orbFrames = 0
        private set

    fun add(stage: Stage, elapsedNanos: Long) {
        nanos[stage.ordinal] += elapsedNanos
        if (stage == Stage.ORB) orbFrames++
    }

    fun frameDone() {
        frames++
    }

    fun millis(stage: Stage): Double = nanos[stage.ordinal] / 1e6

    /** Milliseconds per frame of every stage and their "total", for the tracking report. */
    fun perFrame(): Map<String, Double> {
        if (frames == 0) return emptyMap()
        val stages = Stage.entries.associate { it.name.lowercase() to millis(it) / frames }
        return stages + ("total" to stages.values.sum())
    }

    fun summary(totalMillis: Long): String = buildString {
        append("frames=$frames orbFrames=$orbFrames total=${totalMillis}ms")
        Stage.entries.forEach { s ->
            val ms = millis(s)
            val perFrame = if (frames > 0) ms / frames else 0.0
            append(" ${s.name.lowercase()}=${ms.roundToInt()}ms (${"%.1f".format(perFrame)}/f)")
        }
    }
}

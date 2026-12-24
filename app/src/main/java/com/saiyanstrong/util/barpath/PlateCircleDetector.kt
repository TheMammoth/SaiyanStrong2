package com.saiyanstrong.util.barpath

import android.graphics.Bitmap
import org.opencv.android.Utils
import org.opencv.core.Mat
import org.opencv.core.Rect
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import java.util.Locale
import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The plate found around a tap, in source (video) px. [ellipse] is its outer rim, whose longest axis is the
 * true size; null when it could not be fitted, and then [radiusPx] (the HORIZONTAL radius) sets the scale.
 * [detected] = false → nothing was found and the circle is a default-size guess at the tap for the user to
 * drag into place.
 */
data class PlateCircle(
    val centerX: Double, val centerY: Double, val radiusPx: Double, val detected: Boolean, val ellipse: PlateEllipse? = null,
)

/** A raw Hough result (any px space). */
internal data class CircleCandidate(val x: Double, val y: Double, val radius: Double)

/** Finds a weight plate around a tap with [Imgproc.HoughCircles]. */
class PlateCircleDetector @Inject constructor() {

    /**
     * Detects on a decoded video frame (display orientation). The tap and the result are in VIDEO px
     * ([videoWidthPx] wide) — the same space the tracker and the metres conversion use. The decoded
     * [frame] may be smaller than the video (some decoders scale large 4K frames down), so the tap is
     * mapped into frame px and the circle back out. Never throws.
     */
    fun detect(frame: Bitmap, tapX: Double, tapY: Double, videoWidthPx: Int = frame.width): PlateCircle =
        withGray(frame, videoWidthPx) { gray, toFrame -> detectPlateCircle(gray, tapX * toFrame, tapY * toFrame).toVideo(toFrame) }
            ?: PlateCircle(tapX, tapY, DEFAULT_RADIUS_WIDTH_FRACTION * (if (videoWidthPx > 0) videoWidthPx else frame.width), detected = false)

    /**
     * The other plates of the stack the tap is in and every other plate-sized circle in the frame (VIDEO px),
     * shown dashed on the confirm screen so the user can pick another one with one tap. The stack comes first
     * (looked for around the tap, where small plates are sharper), then the rest; at most [MAX_CANDIDATES] of
     * each. Near-duplicates are merged. Never throws (empty on failure).
     */
    fun detectAll(frame: Bitmap, tapX: Double, tapY: Double, videoWidthPx: Int = frame.width): List<PlateCircle> =
        withGray(frame, videoWidthPx) { gray, toFrame ->
            val w = gray.cols()
            val stack = plateStack(circlesAround(gray, tapX * toFrame, tapY * toFrame), tapX * toFrame, tapY * toFrame)
            val frameWide = mergeCandidates(
                houghCandidates(gray, 0, 0, w, gray.rows(), MIN_RADIUS_WIDTH_FRACTION * w, MAX_RADIUS_WIDTH_FRACTION * w)
            )
            val others = frameWide.filter { c -> stack.none { sameCircle(it, c) } }
            (stack.take(MAX_CANDIDATES) + others.take(MAX_CANDIDATES)).map {
                PlateCircle(it.x, it.y, it.radius, detected = true, ellipse = fitOrNull(gray, it)).toVideo(toFrame)
            }
        } ?: emptyList()

    /** Runs [block] on the gray frame with the frame / video px ratio; null when OpenCV or the block fails. */
    private fun <T> withGray(frame: Bitmap, videoWidthPx: Int, block: (Mat, Double) -> T): T? {
        if (!OpenCvInitializer.ensureInitialized()) return null
        val toFrame = if (videoWidthPx > 0) frame.width.toDouble() / videoWidthPx else 1.0
        return runCatching {
            val rgba = Mat()
            val gray = Mat()
            try {
                val bitmap = if (frame.config == Bitmap.Config.ARGB_8888) frame else frame.copy(Bitmap.Config.ARGB_8888, false)
                Utils.bitmapToMat(bitmap, rgba)
                Imgproc.cvtColor(rgba, gray, Imgproc.COLOR_RGBA2GRAY)
                block(gray, toFrame)
            } finally {
                rgba.release()
                gray.release()
            }
        }.getOrNull()
    }

    private fun PlateCircle.toVideo(toFrame: Double) =
        PlateCircle(centerX / toFrame, centerY / toFrame, radiusPx / toFrame, detected, ellipse?.scaled(1 / toFrame))

    companion object {
        const val MAX_CANDIDATES = 8
        const val MIN_RADIUS_WIDTH_FRACTION = 0.08
        const val MAX_RADIUS_WIDTH_FRACTION = 0.30
        /** No circle found → this radius (the tracker's old default plate size). */
        const val DEFAULT_RADIUS_WIDTH_FRACTION = PlateHubTracker.DEFAULT_PLATE_RADIUS_WIDTH_FRACTION
    }
}

/**
 * HoughCircles in a square region around the tap (big enough to hold the largest allowed plate),
 * radius range 0.08–0.30 of the frame width, run in overlapping radius bands: HOUGH_GRADIENT gives
 * each centre ONE radius (its strongest), so a single pass over the whole range returns only the
 * inner plate of a stack (e.g. a bright 10 kg plate in front of a 45 cm bumper) and never the outer
 * one. Picks the LARGEST circle of the stack the tap is in ([plateStack]) — the outer plate,
 * whose 45 cm diameter is the scale — then measures its horizontal radius. Returns the default-size
 * fallback when nothing qualifies.
 */
internal fun detectPlateCircle(gray: Mat, tapX: Double, tapY: Double): PlateCircle {
    val width = gray.cols()
    val height = gray.rows()
    val fallback = PlateCircle(tapX, tapY, PlateCircleDetector.DEFAULT_RADIUS_WIDTH_FRACTION * width, detected = false)
    val best = plateStack(circlesAround(gray, tapX, tapY), tapX, tapY).firstOrNull() ?: return fallback

    // Horizontal radius from the edge strength along the rows through the centre.
    val cy = best.y.roundToInt().coerceIn(0, height - 1)
    val r0 = max(0, cy - PROFILE_HALF_ROWS)
    val r1 = min(height - 1, cy + PROFILE_HALF_ROWS)
    val rows = ByteArray(width * (r1 - r0 + 1))
    gray.submat(r0, r1 + 1, 0, width).let { strip ->
        val packed = strip.clone()
        packed.get(0, 0, rows)
        packed.release()
        strip.release()
    }
    val pixels = IntArray(rows.size) { rows[it].toInt() and 0xFF }
    val radius = horizontalRadius(pixels, width, r1 - r0 + 1, best.x, best.radius) ?: best.radius
    return PlateCircle(best.x, best.y, radius, detected = true, ellipse = fitOrNull(gray, best))
}

/** Every raw circle in the square region around the tap, big enough to hold the largest allowed plate. */
private fun circlesAround(gray: Mat, tapX: Double, tapY: Double): List<CircleCandidate> {
    val width = gray.cols()
    val height = gray.rows()
    val maxR = PlateCircleDetector.MAX_RADIUS_WIDTH_FRACTION * width
    val half = (maxR * 1.15).roundToInt()
    val x0 = (tapX.roundToInt() - half).coerceIn(0, width - 1)
    val y0 = (tapY.roundToInt() - half).coerceIn(0, height - 1)
    val x1 = (tapX.roundToInt() + half).coerceIn(x0 + 1, width)
    val y1 = (tapY.roundToInt() + half).coerceIn(y0 + 1, height)
    return houghCandidates(gray, x0, y0, x1, y1, PlateCircleDetector.MIN_RADIUS_WIDTH_FRACTION * width, maxR)
}

/** A failed fit never costs the circle that was found. */
private fun fitOrNull(gray: Mat, circle: CircleCandidate): PlateEllipse? =
    runCatching { fitPlateEllipse(gray, circle.x, circle.y, circle.radius) }.getOrNull()

/** HoughCircles (radius bands) on the region [x0,x1)×[y0,y1) scaled to ≤ 480 px; circles in [gray] px. */
internal fun houghCandidates(gray: Mat, x0: Int, y0: Int, x1: Int, y1: Int, minR: Double, maxR: Double): List<CircleCandidate> {
    val roi = gray.submat(Rect(x0, y0, x1 - x0, y1 - y0))
    val small = Mat()
    val circles = Mat()
    return try {
        val s = min(1.0, MAX_HOUGH_SIDE / max(roi.cols(), roi.rows()))
        Imgproc.resize(roi, small, Size(roi.cols() * s, roi.rows() * s), 0.0, 0.0, Imgproc.INTER_AREA)
        Imgproc.GaussianBlur(small, small, Size(5.0, 5.0), 1.5)
        houghRadiusBands(minR * s, maxR * s).flatMap { (bandMin, bandMax) ->
            Imgproc.HoughCircles(
                small, circles, Imgproc.HOUGH_GRADIENT, 1.0, max(4.0, bandMin * 0.5),
                100.0, 30.0, bandMin.toInt(), bandMax.roundToInt(),
            )
            (0 until circles.cols()).map { i ->
                val c = circles.get(0, i)
                CircleCandidate(x0 + c[0] / s, y0 + c[1] / s, c[2] / s)
            }
        }
    } finally {
        roi.release()
        small.release()
        circles.release()
    }
}

/** Merges near-duplicates (centre within 15% and radius within 15% of the bigger), biggest first. */
internal fun mergeCandidates(candidates: List<CircleCandidate>): List<CircleCandidate> {
    val kept = ArrayList<CircleCandidate>()
    for (c in candidates.sortedByDescending { it.radius }) {
        if (kept.none { sameCircle(it, c) }) kept += c
    }
    return kept
}

private fun sameCircle(a: CircleCandidate, b: CircleCandidate): Boolean {
    val radius = max(a.radius, b.radius)
    return hypot(a.x - b.x, a.y - b.y) <= 0.15 * radius && abs(a.radius - b.radius) <= 0.15 * radius
}

private const val PROFILE_HALF_ROWS = 2

/** Hough runs on the region around the tap scaled so its side is at most this. */
private const val MAX_HOUGH_SIDE = 480.0

/**
 * The tap belongs to a plate when the plate's centre is within this fraction of its radius. Loose, because the
 * plates of a stack seen a little from above or the side don't line up, and taps land beside the hub.
 */
const val MAX_CENTRE_OFFSET_FRACTION = 0.45

/**
 * The plates the tap is in, LARGEST first — not the strongest: smaller plates in front are often clearer, but
 * the scale comes from the biggest one. A plate standing next to the tapped one doesn't contain the tap.
 */
internal fun plateStack(candidates: List<CircleCandidate>, tapX: Double, tapY: Double): List<CircleCandidate> =
    mergeCandidates(candidates.filter { hypot(it.x - tapX, it.y - tapY) <= MAX_CENTRE_OFFSET_FRACTION * it.radius })

/** Overlapping radius bands (each ×1.4 wide, starting ×1.3 apart) covering [minR]..[maxR]. */
internal fun houghRadiusBands(minR: Double, maxR: Double): List<Pair<Double, Double>> {
    val bands = ArrayList<Pair<Double, Double>>()
    var lo = minR
    while (lo < maxR) {
        bands += lo to min(maxR, lo * 1.4)
        lo *= 1.3
    }
    return bands
}

/**
 * Horizontal radius of a plate centred near [centerX] with approximate radius [radius]: the
 * strongest horizontal edge (|I(x+1) − I(x−1)|, summed over the [rows] given — a few rows through
 * the centre) within ±30% of the radius on each side. Both sides found → half their distance (no
 * centre bias); one side off-frame → that side's distance to the centre; none → null.
 *
 * @param gray row-major gray values, [width] × [rows].
 */
internal fun horizontalRadius(gray: IntArray, width: Int, rows: Int, centerX: Double, radius: Double): Double? {
    fun strength(x: Int): Int {
        var sum = 0
        for (row in 0 until rows) {
            val base = row * width
            sum += abs(gray[base + x + 1] - gray[base + x - 1])
        }
        return sum
    }
    fun strongestEdge(from: Double, to: Double): Int? {
        val lo = max(1, from.roundToInt())
        val hi = min(width - 2, to.roundToInt())
        if (lo > hi) return null
        var bestX = -1
        var bestStrength = 0
        for (x in lo..hi) {
            val s = strength(x)
            if (s > bestStrength) {
                bestStrength = s
                bestX = x
            }
        }
        return bestX.takeIf { bestStrength >= MIN_EDGE_STEP * rows }
    }
    val left = strongestEdge(centerX - 1.3 * radius, centerX - 0.7 * radius)
    val right = strongestEdge(centerX + 0.7 * radius, centerX + 1.3 * radius)
    return when {
        left != null && right != null -> (right - left) / 2.0
        left != null -> centerX - left
        right != null -> right - centerX
        else -> null
    }
}

/** An edge must change brightness by at least this much (0–255, central difference) per row. */
private const val MIN_EDGE_STEP = 12

/** Metres per source pixel from the plate's real diameter and its longest diameter in px. */
fun metersPerPixel(plateDiameterMeters: Double, diameterPx: Double): Double = plateDiameterMeters / diameterPx

/** Debug label for the scale, e.g. "1 px = 1.2 mm". */
fun scaleLabel(metersPerPixel: Double): String = String.format(Locale.US, "1 px = %.1f mm", metersPerPixel * 1000.0)

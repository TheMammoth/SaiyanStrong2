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
 * The plate found around a tap, in source (video) px. [radiusPx] is the HORIZONTAL radius: the
 * camera usually sits a little above the bar, so the plate looks slightly oval (shorter vertically)
 * and only its horizontal diameter is the true size. [detected] = false → nothing was found and the
 * circle is a default-size guess at the tap for the user to drag into place.
 */
data class PlateCircle(val centerX: Double, val centerY: Double, val radiusPx: Double, val detected: Boolean)

/** A raw Hough result (any px space). */
internal data class CircleCandidate(val x: Double, val y: Double, val radius: Double)

/** Finds a weight plate around a tap with [Imgproc.HoughCircles]. */
class PlateCircleDetector @Inject constructor() {

    /** Detects on a decoded video frame (display orientation, source px). Never throws. */
    fun detect(frame: Bitmap, tapX: Double, tapY: Double): PlateCircle {
        val fallback = PlateCircle(tapX, tapY, DEFAULT_RADIUS_WIDTH_FRACTION * frame.width, detected = false)
        if (!OpenCvInitializer.ensureInitialized()) return fallback
        return runCatching {
            val rgba = Mat()
            val gray = Mat()
            try {
                val bitmap = if (frame.config == Bitmap.Config.ARGB_8888) frame else frame.copy(Bitmap.Config.ARGB_8888, false)
                Utils.bitmapToMat(bitmap, rgba)
                Imgproc.cvtColor(rgba, gray, Imgproc.COLOR_RGBA2GRAY)
                detectPlateCircle(gray, tapX, tapY)
            } finally {
                rgba.release()
                gray.release()
            }
        }.getOrNull() ?: fallback
    }

    companion object {
        const val MIN_RADIUS_WIDTH_FRACTION = 0.08
        const val MAX_RADIUS_WIDTH_FRACTION = 0.30
        /** No circle found → this radius (the tracker's old default plate size). */
        const val DEFAULT_RADIUS_WIDTH_FRACTION = PlateHubTracker.DEFAULT_PLATE_RADIUS_WIDTH_FRACTION
    }
}

/**
 * HoughCircles in a square region around the tap (big enough to hold the largest allowed plate),
 * radius range 0.08–0.30 of the frame width; picks the circle whose centre is closest to the tap
 * (and that contains the tap), then measures its horizontal radius. Returns the default-size
 * fallback when nothing qualifies.
 */
internal fun detectPlateCircle(gray: Mat, tapX: Double, tapY: Double): PlateCircle {
    val width = gray.cols()
    val height = gray.rows()
    val minR = PlateCircleDetector.MIN_RADIUS_WIDTH_FRACTION * width
    val maxR = PlateCircleDetector.MAX_RADIUS_WIDTH_FRACTION * width
    val fallback = PlateCircle(tapX, tapY, PlateCircleDetector.DEFAULT_RADIUS_WIDTH_FRACTION * width, detected = false)

    val half = (maxR * 1.15).roundToInt()
    val x0 = (tapX.roundToInt() - half).coerceIn(0, width - 1)
    val y0 = (tapY.roundToInt() - half).coerceIn(0, height - 1)
    val x1 = (tapX.roundToInt() + half).coerceIn(x0 + 1, width)
    val y1 = (tapY.roundToInt() + half).coerceIn(y0 + 1, height)
    val roi = gray.submat(Rect(x0, y0, x1 - x0, y1 - y0))
    val small = Mat()
    val circles = Mat()
    val candidates = try {
        val s = min(1.0, MAX_HOUGH_SIDE / max(roi.cols(), roi.rows()))
        Imgproc.resize(roi, small, Size(roi.cols() * s, roi.rows() * s), 0.0, 0.0, Imgproc.INTER_AREA)
        Imgproc.GaussianBlur(small, small, Size(5.0, 5.0), 1.5)
        Imgproc.HoughCircles(
            small, circles, Imgproc.HOUGH_GRADIENT, 1.0, max(4.0, minR * s * 0.5),
            100.0, 30.0, (minR * s).toInt(), (maxR * s).roundToInt(),
        )
        (0 until circles.cols()).map { i ->
            val c = circles.get(0, i)
            CircleCandidate(x0 + c[0] / s, y0 + c[1] / s, c[2] / s)
        }
    } finally {
        roi.release()
        small.release()
        circles.release()
    }
    val best = closestCircle(candidates, tapX, tapY) ?: return fallback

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
    return PlateCircle(best.x, best.y, radius, detected = true)
}

private const val PROFILE_HALF_ROWS = 2

/** Hough runs on the region around the tap scaled so its side is at most this. */
private const val MAX_HOUGH_SIDE = 480.0

/** The candidate whose centre is closest to the tap, among those containing the tap. */
internal fun closestCircle(candidates: List<CircleCandidate>, tapX: Double, tapY: Double): CircleCandidate? =
    candidates
        .filter { hypot(it.x - tapX, it.y - tapY) <= it.radius }
        .minByOrNull { hypot(it.x - tapX, it.y - tapY) }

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

/** Metres per source pixel from the plate's real diameter and its horizontal diameter in px. */
fun metersPerPixel(plateDiameterMeters: Double, diameterPx: Double): Double = plateDiameterMeters / diameterPx

/** Debug label for the scale, e.g. "1 px = 1.2 mm". */
fun scaleLabel(metersPerPixel: Double): String = String.format(Locale.US, "1 px = %.1f mm", metersPerPixel * 1000.0)

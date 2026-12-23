package com.saiyanstrong.util.barpath

import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.core.Rect
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The plate's rim as an ellipse. [width] is the axis nearest to horizontal, turned by [rotationDeg]
 * (−45..45, clockwise on screen). The longer axis is the plate's true size. [support] = share of the
 * outline with a real edge running along it (0..1).
 */
data class PlateEllipse(
    val centerX: Double,
    val centerY: Double,
    val width: Double,
    val height: Double,
    val rotationDeg: Double,
    val support: Double,
) {
    val longest: Double get() = max(width, height)

    internal fun scaled(factor: Double, offsetX: Double = 0.0, offsetY: Double = 0.0) = copy(
        centerX = centerX * factor + offsetX, centerY = centerY * factor + offsetY,
        width = width * factor, height = height * factor,
    )

    companion object {
        /** The camera angle is only believed when at least this much of the rim is visible. */
        const val MIN_ANGLE_SUPPORT = 0.85
    }
}

/**
 * Fits the OUTER rim of the plate near a Hough circle ([centerX], [centerY], [radius], all in [gray] px):
 * ellipses through random edge points, the best of each size class refined on its edge points, then nudged
 * while more of the outline lies on an edge. Of the well-supported ones the largest wins, because plates have
 * rings inside the rim. Null when no outline is at least half visible: use the circle then.
 */
internal fun fitPlateEllipse(gray: Mat, centerX: Double, centerY: Double, radius: Double): PlateEllipse? {
    val reach = (MAX_SIZE + 0.05) * radius
    val x0 = max(0, (centerX - reach).toInt())
    val y0 = max(0, (centerY - reach).toInt())
    val x1 = min(gray.cols(), (centerX + reach).toInt() + 1)
    val y1 = min(gray.rows(), (centerY + reach).toInt() + 1)
    if (x1 - x0 < 10 || y1 - y0 < 10) return null
    val scale = min(1.0, MAX_FIT_RADIUS / radius)
    val roi = gray.submat(Rect(x0, y0, x1 - x0, y1 - y0))
    val small = Mat()
    val edges = Mat()
    val gradientX = Mat()
    val gradientY = Mat()
    return try {
        Imgproc.resize(roi, small, Size(), scale, scale, Imgproc.INTER_AREA)
        Imgproc.GaussianBlur(small, small, Size(0.0, 0.0), 1.8)
        Imgproc.Canny(small, edges, 20.0, 60.0)
        Imgproc.Sobel(small, gradientX, CvType.CV_32F, 1, 0, 3, 0.125)
        Imgproc.Sobel(small, gradientY, CvType.CV_32F, 0, 1, 3, 0.125)
        val size = small.cols() * small.rows()
        val edgePixels = ByteArray(size).also { edges.get(0, 0, it) }
        val gx = FloatArray(size).also { gradientX.get(0, 0, it) }
        val gy = FloatArray(size).also { gradientY.get(0, 0, it) }
        RimSearch(
            edgePixels, gx, gy, small.cols(), small.rows(),
            (centerX - x0) * scale, (centerY - y0) * scale, radius * scale,
        ).run()?.scaled(1.0 / scale, x0.toDouble(), y0.toDouble())
    } finally {
        listOf(roi, small, edges, gradientX, gradientY).forEach { it.release() }
    }
}

private class RimSearch(
    private val edges: ByteArray,
    private val gx: FloatArray,
    private val gy: FloatArray,
    private val cols: Int,
    private val rows: Int,
    private val cx: Double,
    private val cy: Double,
    private val r: Double,
) {
    private val tolerance = max(1.2, 0.008 * r)
    private val points = rimPoints()

    fun run(): PlateEllipse? {
        if (points.size < 30) return null
        // One point per 60° sector keeps each random ellipse well spread around the plate.
        val sectors = points.groupBy { (((atan2(it.y - cy, it.x - cx) + PI) / (2 * PI)) * 6).toInt() % 6 }.values.toList()
        if (sectors.size < 5) return null
        val random = Random(7)
        val found = (0 until ITERATIONS).mapNotNull {
            val sample = sectors.mapTo(ArrayList(6)) { it[random.nextInt(it.size)] }
            if (sample.size < 6) sample += points[random.nextInt(points.size)]
            fit(sample)
        }
        // The best few of every size, so an inner ring can't crowd out the rim.
        val refined = found.groupBy { (it.longest / (2 * r) / 0.04).toInt() }.values
            .flatMap { sameSize -> sameSize.sortedByDescending { it.support }.take(5) }
            .mapNotNull { refine(it) }
            .sortedByDescending { it.support }.take(10)
            .map { polish(it) }
        val best = refined.maxOfOrNull { it.support } ?: return null
        if (best < MIN_SUPPORT) return null
        val good = refined.filter { it.support >= max(MIN_SUPPORT, 0.8 * best) }
        val largest = good.maxOf { it.longest }
        return good.filter { it.longest >= 0.97 * largest }.maxByOrNull { it.support }
    }

    /** Edge points in the ring where the rim can be, whose brightness changes towards / away from the centre. */
    private fun rimPoints(): List<Point> {
        val result = ArrayList<Point>()
        for (y in 0 until rows) for (x in 0 until cols) {
            val i = y * cols + x
            if (edges[i].toInt() == 0) continue
            val dx = x - cx
            val dy = y - cy
            val distance = hypot(dx, dy)
            if (distance < (MIN_SIZE - 0.15) * r || distance > (MAX_SIZE + 0.05) * r) continue
            val strength = hypot(gx[i].toDouble(), gy[i].toDouble())
            if (abs(gx[i] * dx + gy[i] * dy) > 0.9 * strength * distance) result += Point(x.toDouble(), y.toDouble())
        }
        return result
    }

    private fun fit(sample: List<Point>): PlateEllipse? {
        val mat = MatOfPoint2f(*sample.toTypedArray())
        val box = try {
            Imgproc.fitEllipseDirect(mat)
        } finally {
            mat.release()
        }
        return upright(box.center.x, box.center.y, box.size.width, box.size.height, box.angle)
            .takeIf { isPlausible(it) }?.let { it.copy(support = support(it)) }
    }

    private fun isPlausible(e: PlateEllipse): Boolean {
        val shortest = min(e.width, e.height)
        return (e.longest + shortest + e.centerX + e.centerY).isFinite() &&
            shortest >= MIN_RATIO * e.longest && e.longest in (MIN_SIZE * 2 * r)..(MAX_SIZE * 2 * r) &&
            hypot(e.centerX - cx, e.centerY - cy) <= 0.15 * r
    }

    /** Fits again on the edge points close to [start], a few times. */
    private fun refine(start: PlateEllipse): PlateEllipse? {
        var e = start
        repeat(4) {
            val near = points.filter { distanceTo(e, it) < tolerance }
            if (near.size < 20) return null
            e = fit(near) ?: return null
        }
        return e
    }

    private fun distanceTo(e: PlateEllipse, p: Point): Double {
        val turn = Math.toRadians(e.rotationDeg)
        val dx = p.x - e.centerX
        val dy = p.y - e.centerY
        val x = (dx * cos(turn) + dy * sin(turn)) / (e.width / 2)
        val y = (-dx * sin(turn) + dy * cos(turn)) / (e.height / 2)
        val rho = hypot(x, y)
        return if (rho < 1e-9) Double.MAX_VALUE else abs(rho - 1) * hypot(dx, dy) / rho
    }

    /** Small steps on the centre, axes and rotation while more of the outline lies on an edge. */
    private fun polish(start: PlateEllipse): PlateEllipse {
        var best = start
        val steps = doubleArrayOf(0.02 * r, 0.02 * r, 0.04 * r, 0.04 * r, 8.0)
        repeat(10) {
            var moved = false
            for (i in steps.indices) for (sign in intArrayOf(1, -1)) {
                val d = sign * steps[i]
                val next = when (i) {
                    0 -> best.copy(centerX = best.centerX + d)
                    1 -> best.copy(centerY = best.centerY + d)
                    2 -> best.copy(width = best.width + d)
                    3 -> best.copy(height = best.height + d)
                    else -> best.copy(rotationDeg = best.rotationDeg + d)
                }
                val value = support(next)
                if (value > best.support + 1e-6 && isPlausible(next)) {
                    best = next.copy(support = value)
                    moved = true
                }
            }
            if (!moved) for (i in steps.indices) steps[i] /= 2.0
        }
        return upright(best.centerX, best.centerY, best.width, best.height, best.rotationDeg).copy(support = best.support)
    }

    /** Share of the outline (every 2°) with an edge within 1 px that runs along it. */
    private fun support(e: PlateEllipse): Double {
        val turn = Math.toRadians(e.rotationDeg)
        val c = cos(turn)
        val s = sin(turn)
        var hits = 0
        for (k in 0 until OUTLINE_SAMPLES) {
            val t = 2 * PI * k / OUTLINE_SAMPLES
            val u = cos(t) * e.width / 2
            val v = sin(t) * e.height / 2
            val nu = cos(t) / (e.width / 2)
            val nv = sin(t) / (e.height / 2)
            val length = hypot(nu, nv)
            val normalX = (nu * c - nv * s) / length
            val normalY = (nu * s + nv * c) / length
            val onEdge = (-1..1).any { offset ->
                val x = (e.centerX + u * c - v * s + offset * normalX).roundToInt()
                val y = (e.centerY + u * s + v * c + offset * normalY).roundToInt()
                if (x !in 0 until cols || y !in 0 until rows) return@any false
                val a = gx[y * cols + x].toDouble()
                val b = gy[y * cols + x].toDouble()
                val strength = hypot(a, b)
                strength > MIN_EDGE && abs(a * normalX + b * normalY) > 0.92 * strength
            }
            if (onEdge) hits++
        }
        return hits.toDouble() / OUTLINE_SAMPLES
    }

    /** Names the axis nearest to horizontal "width", so the rotation is within −45..45°. */
    private fun upright(x: Double, y: Double, width: Double, height: Double, angleDeg: Double): PlateEllipse {
        var w = width
        var h = height
        var angle = angleDeg
        if (angle.isFinite()) {
            while (angle > 45) { angle -= 90; val old = w; w = h; h = old }
            while (angle <= -45) { angle += 90; val old = w; w = h; h = old }
        }
        return PlateEllipse(x, y, w, h, angle, support = 0.0)
    }
}

/** The rim's longest axis relative to the Hough circle, and its smallest shortest/longest ratio (about 45°). */
private const val MIN_SIZE = 0.85
private const val MAX_SIZE = 1.3
private const val MIN_RATIO = 0.7

/** At least half the outline must lie on an edge. */
private const val MIN_SUPPORT = 0.5
private const val ITERATIONS = 300
private const val OUTLINE_SAMPLES = 180
private const val MIN_EDGE = 6.0

/** Bigger plates (4K video) are scaled down to this radius before fitting. */
private const val MAX_FIT_RADIUS = 180.0

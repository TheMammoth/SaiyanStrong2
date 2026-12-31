package com.zudon.app.util.barpath

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sin

/**
 * A plate's outline: centre ([x],[y]), half axes [a] and [b], turned by [rotation] (radians, clockwise on
 * screen). In the px of the picture it was found in, or in video px outside [PlateFinder].
 */
data class PlateOutline(val x: Double, val y: Double, val a: Double, val b: Double, val rotation: Double = 0.0) {
    /** Half the longest axis: the plate's true radius, also when it's seen at an angle. */
    val radius: Double get() = max(a, b)
    val shortestToLongest: Double get() = min(a, b) / max(a, b)

    fun scaled(factor: Double) = PlateOutline(x * factor, y * factor, a * factor, b * factor, rotation)

    /** The outline touches or leaves a picture of [width] × [height]. */
    fun leavesPicture(width: Int, height: Int): Boolean {
        val reachX = hypot(a * cos(rotation), b * sin(rotation))
        val reachY = hypot(a * sin(rotation), b * cos(rotation))
        return x - reachX <= 1.0 || y - reachY <= 1.0 || x + reachX >= width - 2.0 || y + reachY >= height - 2.0
    }
}

/** An outline and its edge score (0..1). */
data class ScoredOutline(val outline: PlateOutline, val score: Double)

/**
 * How fast the brightness changes in x and y at every pixel, for a whole picture or the part of it that starts
 * at ([left],[top]). Positions are always those of the whole picture; outside this part there are no edges.
 */
class EdgeMap(
    internal val gx: FloatArray,
    internal val gy: FloatArray,
    val width: Int,
    val height: Int,
    val left: Int = 0,
    val top: Int = 0,
) {
    /** Calls [use] with the change in x and y at ([px],[py]), read between the four pixels around it. */
    internal inline fun at(px: Float, py: Float, use: (Float, Float) -> Float): Float {
        val x = px - left
        val y = py - top
        if (x < 0f || y < 0f) return 0f
        val x0 = x.toInt()
        val y0 = y.toInt()
        if (x0 >= width - 1 || y0 >= height - 1) return 0f
        val fx = x - x0
        val fy = y - y0
        val i = y0 * width + x0
        val w00 = (1 - fx) * (1 - fy)
        val w10 = fx * (1 - fy)
        val w01 = (1 - fx) * fy
        val w11 = fx * fy
        return use(
            w00 * gx[i] + w10 * gx[i + 1] + w01 * gx[i + width] + w11 * gx[i + width + 1],
            w00 * gy[i] + w10 * gy[i + 1] + w01 * gy[i + width] + w11 * gy[i + width + 1],
        )
    }

    /** The square of [half] px each way around ([x],[y]), as its own small map. */
    fun around(x: Double, y: Double, half: Double): EdgeMap {
        val x0 = floor(x - half).toInt().coerceIn(left, left + width - 2)
        val y0 = floor(y - half).toInt().coerceIn(top, top + height - 2)
        val x1 = floor(x + half).toInt().coerceIn(x0 + 2, left + width)
        val y1 = floor(y + half).toInt().coerceIn(y0 + 2, top + height)
        val w = x1 - x0
        val h = y1 - y0
        fun part(from: FloatArray) = FloatArray(w * h).also { to ->
            for (row in 0 until h) {
                val start = (y0 - top + row) * width + (x0 - left)
                from.copyInto(to, row * w, start, start + w)
            }
        }
        return EdgeMap(part(gx), part(gy), w, h, x0, y0)
    }
}

/**
 * How clear the edge is (0..1) at the top, the bottom, the left and the right of an outline: a quarter of it each. A
 * quarter without an edge is behind something, or black on black.
 */
internal class Quarters(val top: Double, val bottom: Double, val left: Double, val right: Double) {
    private val isLeftThere: Boolean get() = left >= MIN_EDGE
    private val isRightThere: Boolean get() = right >= MIN_EDGE

    /** Top and bottom are there, so the height and the centre can be measured. */
    private val isHeightThere: Boolean get() = top >= MIN_EDGE && bottom >= MIN_EDGE

    /** The left or the right side is covered (rack post, arm, leg) and the rest is there: fine, but see [OutlineShape.score]. */
    val oneSideCovered: Boolean get() = isHeightThere && isLeftThere != isRightThere
    val isLeftCovered: Boolean get() = oneSideCovered && !isLeftThere

    /** Too much is missing to measure the plate. */
    val hidden: Boolean get() = !isHeightThere || !isLeftThere && !isRightThere

    companion object {
        const val MIN_EDGE = 0.15
    }
}

/**
 * The 180 points of an outline around its centre, with the direction across the line at each of them.
 * [sideCovered] = one side of the plate can't be seen: the score then comes mostly from the top and the bottom.
 * [length] = how far the two halves are pulled apart along [a], with straight lines between them ([PlateStack]).
 */
internal class OutlineShape(a: Double, b: Double, rotation: Double, private val sideCovered: Boolean = false, length: Double = 0.0) {
    private val dx = FloatArray(POINTS)
    private val dy = FloatArray(POINTS)
    private val nx = FloatArray(POINTS)
    private val ny = FloatArray(POINTS)

    constructor(outline: PlateOutline, sideCovered: Boolean = false, length: Double = 0.0) :
        this(outline.a, outline.b, outline.rotation, sideCovered, length)

    init {
        val c = cos(rotation)
        val s = sin(rotation)
        for (i in 0 until POINTS) {
            val u = COS[i] * a + sign(COS[i]) * length / 2
            val v = SIN[i] * b
            val nu = COS[i] / a
            val nv = SIN[i] / b
            val length = hypot(nu, nv)
            dx[i] = (u * c - v * s).toFloat()
            dy[i] = (u * s + v * c).toFloat()
            nx[i] = ((nu * c - nv * s) / length).toFloat()
            ny[i] = ((nu * s + nv * c) / length).toFloat()
        }
    }

    /**
     * The edge score with the centre at ([x],[y]): the mean brightness change across the line, capped so that a
     * white shirt can't outweigh a dark plate in front of a dark wall.
     */
    fun score(edges: EdgeMap, x: Double, y: Double): Double {
        if (sideCovered) return scoreBySide(edges, x, y)
        val cx = x.toFloat()
        val cy = y.toFloat()
        var sum = 0f
        for (i in 0 until POINTS) {
            val across = edges.at(cx + dx[i], cy + dy[i]) { gx, gy -> gx * nx[i] + gy * ny[i] }
            sum += min(abs(across), EDGE_CAP)
        }
        return (sum / (POINTS * EDGE_CAP)).toDouble()
    }

    /**
     * [score] with a small extra for the sharpest edge. The cap makes the score of a very clear edge the same for a few px
     * around the right place; this finds the middle of them.
     */
    fun fineScore(edges: EdgeMap, x: Double, y: Double): Double {
        var sum = 0f
        for (i in 0 until POINTS) {
            val across = edges.at(x.toFloat() + dx[i], y.toFloat() + dy[i]) { gx, gy -> gx * nx[i] + gy * ny[i] }
            sum += min(abs(across), SHARPEST_EDGE)
        }
        return score(edges, x, y) + FINE_WEIGHT * sum / (POINTS * SHARPEST_EDGE)
    }

    /** With the normal score a covered side pulls the outline to something else, and the height comes out up to 5% too small. */
    private fun scoreBySide(edges: EdgeMap, x: Double, y: Double): Double {
        val q = quarters(
            FloatArray(POINTS) { i ->
                val across = edges.at(x.toFloat() + dx[i], y.toFloat() + dy[i]) { gx, gy -> gx * nx[i] + gy * ny[i] }
                min(abs(across), EDGE_CAP) / EDGE_CAP
            }
        )
        return TOP_WEIGHT * q.top + BOTTOM_WEIGHT * q.bottom +
            BETTER_SIDE_WEIGHT * max(q.left, q.right) + WORSE_SIDE_WEIGHT * min(q.left, q.right)
    }

    /** The mean of [perPoint] over each quarter: the points where the line's direction is within 45° of it. */
    fun quarters(perPoint: FloatArray): Quarters {
        val sums = FloatArray(4)
        val counts = IntArray(4)
        fun add(quarter: Int, point: Int) {
            sums[quarter] += perPoint[point]
            counts[quarter]++
        }
        for (i in 0 until POINTS) {
            if (ny[i] < -QUARTER) add(0, i) else if (ny[i] > QUARTER) add(1, i)
            if (isLeft(i)) add(2, i) else if (isRight(i)) add(3, i)
        }
        fun mean(quarter: Int) = (sums[quarter] / max(1, counts[quarter])).toDouble()
        return Quarters(top = mean(0), bottom = mean(1), left = mean(2), right = mean(3))
    }

    fun isLeft(point: Int): Boolean = nx[point] < -QUARTER
    fun isRight(point: Int): Boolean = nx[point] > QUARTER

    /** Per point 0..1: how clear the edge is that runs along the line there (within 1.5 px). */
    fun edgePerPoint(edges: EdgeMap, x: Double, y: Double): FloatArray = FloatArray(POINTS) { i ->
        var best = 0f
        for (offset in OFFSETS) {
            val px = x.toFloat() + dx[i] + offset * nx[i]
            val py = y.toFloat() + dy[i] + offset * ny[i]
            val clear = edges.at(px, py) { gx, gy ->
                val across = abs(gx * nx[i] + gy * ny[i])
                if (across > ALONG_LINE * hypot(gx, gy)) min(across, CLEAR_EDGE) / CLEAR_EDGE else 0f
            }
            best = max(best, clear)
        }
        best
    }

    companion object {
        const val POINTS = 180
        private const val EDGE_CAP = 8f
        private const val SHARPEST_EDGE = 60f
        private const val FINE_WEIGHT = 0.02
        private const val CLEAR_EDGE = 6f
        private const val ALONG_LINE = 0.9f
        private const val QUARTER = 0.7f
        private const val TOP_WEIGHT = 0.35
        private const val BOTTOM_WEIGHT = 0.35
        private const val BETTER_SIDE_WEIGHT = 0.22
        private const val WORSE_SIDE_WEIGHT = 0.08
        private val OFFSETS = floatArrayOf(-1.5f, 0f, 1.5f)
        private val COS = DoubleArray(POINTS) { cos(2 * PI * it / POINTS) }
        private val SIN = DoubleArray(POINTS) { sin(2 * PI * it / POINTS) }
    }
}

/**
 * Moves the centre in finer and finer steps, from [firstStep] px, while the score rises. The size stays. [fine] = by
 * [OutlineShape.fineScore]. [within] keeps the centre that close to where it started. [length] as in [OutlineShape].
 */
internal fun refinePosition(
    edges: EdgeMap, start: PlateOutline, sideCovered: Boolean = false, fine: Boolean = false,
    firstStep: Double = FIRST_STEP_PX, within: Double = Double.MAX_VALUE, length: Double = 0.0,
): ScoredOutline {
    val shape = OutlineShape(start, sideCovered, length)
    fun scoreAt(x: Double, y: Double) = if (fine) shape.fineScore(edges, x, y) else shape.score(edges, x, y)
    var x = start.x
    var y = start.y
    var score = scoreAt(x, y)
    var step = firstStep
    var rounds = 0
    while (step > LAST_STEP_PX && rounds++ < MAX_ROUNDS) {
        var bestX = x
        var bestY = y
        var bestScore = score
        for ((mx, my) in POSITION_MOVES) {
            if (hypot(x + mx * step - start.x, y + my * step - start.y) > within) continue
            val value = scoreAt(x + mx * step, y + my * step)
            if (value > bestScore) {
                bestScore = value
                bestX = x + mx * step
                bestY = y + my * step
            }
        }
        if (bestScore > score) {
            x = bestX
            y = bestY
            score = bestScore
        } else {
            step /= 2
        }
    }
    return ScoredOutline(start.copy(x = x, y = y), if (fine) shape.score(edges, x, y) else score)
}

/** Moves the centre, both axes and the rotation in finer and finer steps while the score rises. */
internal fun refineOutline(edges: EdgeMap, start: PlateOutline, sideCovered: Boolean = false): ScoredOutline {
    var best = ScoredOutline(start, OutlineShape(start, sideCovered).score(edges, start.x, start.y))
    var step = FIRST_STEP_PX
    var rounds = 0
    while (step > LAST_STEP_PX && rounds++ < MAX_ROUNDS) {
        val from = best.outline
        val axis = step * AXIS_STEP
        val turn = step * TURN_STEP
        val moves = POSITION_MOVES.map { (mx, my) -> from.copy(x = from.x + mx * step, y = from.y + my * step) } +
            STEPS.flatMap { q ->
                listOf(from.copy(a = from.a + q * axis), from.copy(b = from.b + q * axis), from.copy(rotation = from.rotation + q * turn))
            }.filter { it.a > MIN_AXIS_PX && it.b > MIN_AXIS_PX }
        val next = moves.map { ScoredOutline(it, OutlineShape(it, sideCovered).score(edges, it.x, it.y)) }.maxBy { it.score }
        if (next.score > best.score) best = next else step /= 2
    }
    return best
}

/**
 * The same size looked for around [outline]'s centre: a grid of [reach] px each way, the best spot refined.
 * [within] keeps the centre inside a circle.
 */
internal fun findNear(
    edges: EdgeMap, outline: PlateOutline, reach: Double = 10.0, step: Double = 5.0, within: Double = Double.MAX_VALUE,
    sideCovered: Boolean = false, fine: Boolean = false, length: Double = 0.0,
): ScoredOutline =
    refinePosition(edges, bestOnGrid(edges, outline, reach, step, within, sideCovered, length).outline, sideCovered, fine, length = length)

/** The best spot of a grid around [outline]'s centre, not refined. */
internal fun bestOnGrid(
    edges: EdgeMap, outline: PlateOutline, reach: Double, step: Double, within: Double = Double.MAX_VALUE,
    sideCovered: Boolean = false, length: Double = 0.0, shape: OutlineShape = OutlineShape(outline, sideCovered, length),
): ScoredOutline {
    var best = ScoredOutline(outline, shape.score(edges, outline.x, outline.y))
    forEachStep(reach, step) { dx ->
        forEachStep(reach, step) { dy ->
            if (hypot(dx, dy) <= within) {
                val value = shape.score(edges, outline.x + dx, outline.y + dy)
                if (value > best.score) best = ScoredOutline(outline.copy(x = outline.x + dx, y = outline.y + dy), value)
            }
        }
    }
    return best
}

/** −[reach], −[reach] + [step], … up to [reach]. */
internal inline fun forEachStep(reach: Double, step: Double, block: (Double) -> Unit) {
    var value = -reach
    while (value <= reach + 1e-9) {
        block(value)
        value += step
    }
}

private const val FIRST_STEP_PX = 8.0
private const val LAST_STEP_PX = 0.05
/** An axis moves 6 px, the rotation 0.15 radians, when the centre moves 8 px. */
private const val AXIS_STEP = 6.0 / 8.0
private const val TURN_STEP = 0.15 / 8.0
private const val MIN_AXIS_PX = 4.0
/** The score only rises, so this is just a stop for tiny gains that go on and on. */
private const val MAX_ROUNDS = 400
private val STEPS = listOf(-2.0, -1.0, 1.0, 2.0)
private val POSITION_MOVES: List<Pair<Double, Double>> =
    STEPS.map { it to 0.0 } + STEPS.map { 0.0 to it } + listOf(-1.0 to -1.0, -1.0 to 1.0, 1.0 to -1.0, 1.0 to 1.0)

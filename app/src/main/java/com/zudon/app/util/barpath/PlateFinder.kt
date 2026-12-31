package com.zudon.app.util.barpath

import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

/** One tap on the plate: the frame's time in the clip and the spot (video px). It only says "this bar". */
data class PlateTap(val timestampMs: Long, val xPx: Double, val yPx: Double)

/** The clearest plate at the taps, one outline per tap (video px). Often a small one in front of the biggest. */
data class ClearestPlate(
    val outlines: List<PlateOutline>,
    /** The lowest of its edge scores. */
    val score: Double,
    /** False when one of the taps fits another size much better: the taps don't agree. */
    val foundAtEveryTap: Boolean,
)

/** The biggest plate on the bar, one size for the whole clip (video px). */
data class BiggestPlate(
    /** From the followed plate's centre to this one's. */
    val offsetX: Double,
    val offsetY: Double,
    val a: Double,
    val b: Double,
    val rotation: Double,
    /** Share of the outline with an edge in at least half of the frames, without the side that's covered. */
    val seenAllRound: Double,
    /** The top, the bottom or both sides have no edge in most frames: something is in front of the plate. */
    val partHidden: Boolean,
    /** Only the left or the right side is behind something. That's no problem. */
    val sideCovered: Boolean = false,
    /** Several plates seen at an angle: this sets the size then, its centre is an offset like [offsetX]. The camera's angle stays the oval's. */
    val stack: PlateStack? = null,
) {
    fun outlineAt(followedX: Double, followedY: Double) = centredAt(followedX + offsetX to followedY + offsetY)

    fun centredAt(centre: Pair<Double, Double>) = PlateOutline(centre.first, centre.second, a, b, rotation)

    /** The [stack] in a frame where this plate's centre is at [centre]; null without one. */
    fun stackAt(centre: Pair<Double, Double>): PlateStack? =
        stack?.let { it.copy(x = centre.first + it.x - offsetX, y = centre.second + it.y - offsetY) }

    /** [line], drawn by hand where the followed centre was at ([followedX],[followedY]): from now on it counts, as a plain oval. */
    fun drawnByHand(line: PlateOutline, followedX: Double, followedY: Double) = copy(
        offsetX = line.x - followedX, offsetY = line.y - followedY, a = line.a, b = line.b, rotation = line.rotation, stack = null
    )
}

/**
 * Finds the plate on the bar (docs/plate_tracking_spec.md section 3, tested in docs/plate_tracking/reference.py):
 * [clearestAt] = step 1, the clearest plate at each tap; [biggestAround] = step 3, the biggest plate that moves
 * with it, and [toSharpestEdge]. All numbers in [Companion] were tuned on three videos. Pictures in, video px out.
 */
class PlateFinder @Inject constructor() {

    /** The outline of one size that fits best at every tap; null when there's no plate at one of them. */
    fun clearestAt(taps: List<Pair<PlateFrame, PlateTap>>): ClearestPlate? {
        val scale = taps.firstOrNull()?.first?.scale ?: return null
        val found = taps.map { (frame, tap) -> platesAt(frame, tap.xPx * scale, tap.yPx * scale) }
        if (found.any { it.isEmpty() }) return null
        var best: Pair<List<ScoredOutline>, Double>? = null
        found.forEachIndexed { own, plates ->
            for (plate in plates) {
                val fits = taps.indices.map { at ->
                    if (at == own) plate
                    else found[at].take(OTHER_TAP_SPOTS).map { spot ->
                        findNear(taps[at].first.edges, plate.outline.copy(x = spot.outline.x, y = spot.outline.y), reach = 8.0, step = 4.0)
                    }.maxBy { it.score }
                }
                val lowest = fits.minOf { it.score }
                if (lowest > (best?.second ?: 0.0)) best = fits to lowest
            }
        }
        val (fits, score) = best ?: return null
        if (score < MIN_SCORE) return null
        val agree = fits.indices.all { i -> fits[i].score >= SAME_PLATE_SCORE * found[i].maxOf { it.score } }
        return ClearestPlate(fits.map { it.outline.scaled(1 / scale) }, score, agree)
    }

    /** [outline] (video px) looked for again around its centre in [frame], [reach] px each way: only the position. [length] = that of a stack. */
    fun fitPosition(
        frame: PlateFrame, outline: PlateOutline, reach: Double, within: Double = Double.MAX_VALUE, sideCovered: Boolean = false,
        length: Double = 0.0,
    ): ScoredOutline {
        val scale = frame.scale
        val fit = findNear(frame.edges, outline.scaled(scale), reach * scale, GRID_STEP_PX, within * scale, sideCovered, length = length * scale)
        return ScoredOutline(fit.outline.scaled(1 / scale), fit.score)
    }

    /**
     * Step 4, from the [followed] plate's centre to the [biggest] one's on every frame, from the [frames] where the
     * biggest is seen well ([centres] as in [biggestAround]). One plate, or a bar that hardly moves: only the distance
     * between the two.
     */
    fun lineTo(biggest: BiggestPlate, followed: PlateOutline, frames: List<PlateFrame>, centres: List<Pair<Double, Double>>): PlateLine {
        val distance = PlateLine(1.0, biggest.offsetX, biggest.offsetY)
        val radius = max(biggest.a, biggest.b)
        val isSamePlate = min(radius, followed.radius) > SAME_SIZE * max(radius, followed.radius) &&
            hypot(biggest.offsetX, biggest.offsetY) < (1 - SAME_SIZE) * radius
        if (isSamePlate || frames.isEmpty()) return distance
        val fits = frames.indices.map { i ->
            centres[i] to fitPosition(
                frames[i], biggest.outlineAt(centres[i].first, centres[i].second), LINE_REACH * radius, sideCovered = biggest.sideCovered,
            )
        }
        val usual = median(fits.map { it.second.score })
        val pairs = fits.filter { (_, fit) -> fit.score >= SEEN_WELL * usual }
            .map { (centre, fit) -> PlatePair(centre, fit.outline.x to fit.outline.y) }
        return fitPlateLine(pairs, minSpread = LINE_SPREAD * radius) ?: distance
    }

    /**
     * The biggest plate around the followed one. [centres] = where the followed plate's centre was in each of
     * [frames] (video px); [taps] = taps in frames that are in the list. Null without frames.
     * With enough frames also the stack of plates it may be a part of ([findStack]); [log] gets a line about that.
     */
    suspend fun biggestAround(
        followed: PlateOutline, frames: List<PlateFrame>, centres: List<Pair<Double, Double>>, taps: List<PlateTap>,
        log: (String) -> Unit = {},
    ): BiggestPlate? = coroutineScope {
        val scale = frames.firstOrNull()?.scale ?: return@coroutineScope null
        val shorterSide = frames.first().shorterSide
        val views = frames.indices.map { PlateView(frames[it].edges, centres[it].first * scale, centres[it].second * scale) }
        val base = followed.scaled(scale).copy(x = 0.0, y = 0.0)
        val tapped = taps.mapNotNull { tap ->
            frames.indexOfFirst { it.timestampMs == tap.timestampMs }.takeIf { it >= 0 }
                ?.let { Triple(views[it], tap.xPx * scale, tap.yPx * scale) }
        }

        val lookIn = (tapped.map { it.first } + views[views.size / 2]).distinct()
        val rough = lookIn.map { view -> async(Dispatchers.Default) { biggerAround(view, base, shorterSide) } }.awaitAll().flatten()
        val different = ArrayList<PlateOutline>()
        for (outline in listOf(base) + rough) {
            if (outline != base && outline.shortestToLongest <= MIN_RATIO) continue
            if (different.none { isSame(it, outline) }) different += outline
        }
        val rings = different.map { async(Dispatchers.Default) { Ring(it, seen(views, it)) } }.awaitAll()

        // The two best of every size, each one size for all frames together.
        val chosen = ArrayList<Ring>()
        var upTo = rings.maxOf { it.outline.radius }
        while (upTo > 0.95 * base.radius) {
            chosen += rings.filter { it.outline.radius > SIZE_BAND * upTo && it.outline.radius <= upTo }
                .sortedByDescending { it.seen.share }.take(2).filter { it.seen.share > MIN_SEEN_TO_TRY }
            upTo *= SIZE_BAND
        }
        val refined = chosen.map { ring ->
            async(Dispatchers.Default) {
                val fit = refineTogether(views, ring.outline, ring.seen.sideCovered)
                Ring(fit.outline, seen(views, fit.outline), fit.score)
            }
        }.awaitAll()
        val withTaps = refined.filter { ring -> tapped.all { (view, x, y) -> ring.holds(x - view.x, y - view.y) } }.ifEmpty { refined }
        val clearest = refined.sortedByDescending { it.score }.take(STACK_STARTS).map { it.outline }
        if (withTaps.isEmpty()) {
            return@coroutineScope withStack(Ring(base, seen(views, base)).toPlate(scale), views, base, clearest, scale, shorterSide, log)
        }

        // With a side missing there's less to go by, so the rest must be clearer.
        val good = withTaps
            .filter { it.seen.shareInView >= (if (it.seen.sideCovered) SURE_SEEN else PLATE_SEEN) && it.seen.weakestPart > MIN_PART }
        val plates = good.ifEmpty { listOf(withTaps.maxBy { it.seen.share }) }
        val biggest = plates.maxOf { it.outline.radius }
        val picked = plates.filter { it.outline.radius > SAME_SIZE * biggest }.maxBy { it.score }
        val sharpest = withContext(Dispatchers.Default) { toSharpestEdge(views, picked.outline, picked.score, picked.seen.sideCovered) }
        val plate = (if (sharpest == picked.outline) picked else Ring(sharpest, seen(views, sharpest), picked.score)).toPlate(scale)
        // Not good enough: a wrong outline can lie on the edges of what covers the plate, the followed one shows what's missing.
        val checked = if (good.isEmpty() && isHidden(views, base)) plate.copy(partHidden = true) else plate
        withStack(checked, views, sharpest, clearest, scale, shorterSide, log)
    }

    /** [plate] with the stack around it, if there is one. [picked] = the same plate in frame px. */
    private suspend fun withStack(
        plate: BiggestPlate, views: List<PlateView>, picked: PlateOutline, others: List<PlateOutline>, scale: Double, shorterSide: Int,
        log: (String) -> Unit,
    ): BiggestPlate {
        if (views.size < MIN_STACK_FRAMES || !plate.maybeStack()) return plate
        val stack = findStack(views, picked, others, shorterSide, log) ?: return plate
        val isHidden = stack.shape().quarters(usualEdge(edgesOf(views, stack))).hidden
        return plate.copy(stack = stack.scaled(1 / scale), partHidden = plate.partHidden || isHidden)
    }

    /** Both sides, the top or the bottom of [outline] are missing, exactly where it was followed: any play would find other edges. */
    private fun isHidden(views: List<PlateView>, outline: PlateOutline): Boolean {
        val shape = OutlineShape(outline)
        return shape.quarters(usualEdge(views.map { shape.edgePerPoint(it.edges, it.x + outline.x, it.y + outline.y) })).hidden
    }

    /** Per point of an outline, how clear its edge is in at least half of the frames. */
    private fun usualEdge(perFrame: List<FloatArray>) = FloatArray(OutlineShape.POINTS) { i -> median(perFrame.map { it[i] }) }

    /** Step 1 in one picture: a coarse grid of circles that hold the tap, the best ones refined to ellipses, then [secondLook]. */
    private fun platesAt(frame: PlateFrame, tapX: Double, tapY: Double): List<ScoredOutline> {
        val edges = frame.edges
        val side = frame.shorterSide
        val circles = ArrayList<ScoredOutline>()
        var radius = MIN_RADIUS * side
        while (radius < MAX_RADIUS * side) {
            val shape = OutlineShape(radius, radius, 0.0)
            forEachStep(TAP_REACH * radius, COARSE_CENTRE_STEP_PX) { dx ->
                forEachStep(TAP_REACH * radius, COARSE_CENTRE_STEP_PX) { dy ->
                    if (hypot(dx, dy) < TAP_INSIDE * radius) {
                        val score = shape.score(edges, tapX + dx, tapY + dy)
                        circles += ScoredOutline(PlateOutline(tapX + dx, tapY + dy, radius, radius), score)
                    }
                }
            }
            radius += COARSE_RADIUS_STEP_PX
        }
        fun refined(starts: List<PlateOutline>) = starts.map { refineOutline(edges, it) }.filter { (outline, _) ->
            outline.shortestToLongest > MIN_RATIO && outline.radius < MAX_REFINED_RADIUS * side &&
                hypot(outline.x - tapX, outline.y - tapY) < 1.02 * outline.radius
        }
        val first = refined(bestDifferent(circles, DIFFERENT_CIRCLE_PX, CIRCLES_TO_REFINE)).sortedByDescending { it.score }
        return (first + refined(first.take(SECOND_LOOKS).flatMap { secondLook(edges, it.outline) })).sortedByDescending { it.score }
    }

    /**
     * The best circles close to [found], a little smaller up to a little bigger, on a finer grid: the first search can stop
     * on a wrong hill, up to 18% too big (docs/plate_tracking/second_look.py).
     */
    private fun secondLook(edges: EdgeMap, found: PlateOutline): List<PlateOutline> {
        val circles = ArrayList<ScoredOutline>()
        var radius = SECOND_SMALLEST * found.radius
        while (radius < SECOND_BIGGEST * found.radius) {
            val shape = OutlineShape(radius, radius, 0.0)
            forEachStep(SECOND_REACH_PX, SECOND_CENTRE_STEP_PX) { dx ->
                forEachStep(SECOND_REACH_PX, SECOND_CENTRE_STEP_PX) { dy ->
                    val x = found.x + dx
                    val y = found.y + dy
                    circles += ScoredOutline(PlateOutline(x, y, radius, radius), shape.score(edges, x, y))
                }
            }
            radius += SECOND_RADIUS_STEP_PX
        }
        return bestDifferent(circles, SECOND_DIFFERENT_PX, SECOND_CIRCLES)
    }

    /** The [count] best of [circles] that are more than [apartPx] apart (distance of the centres + difference of the radii). */
    private fun bestDifferent(circles: List<ScoredOutline>, apartPx: Double, count: Int): List<PlateOutline> {
        val best = ArrayList<PlateOutline>()
        for ((circle, _) in circles.sortedByDescending { it.score }) {
            if (best.all { hypot(circle.x - it.x, circle.y - it.y) + abs(circle.a - it.a) > apartPx }) best += circle
            if (best.size == count) break
        }
        return best
    }

    /** The best outline of every size from 0.9 to 2.4 × [base] in one frame, as offsets from the followed centre. */
    private fun biggerAround(view: PlateView, base: PlateOutline, shorterSide: Int): List<PlateOutline> {
        val r0 = base.radius
        val best = arrayOfNulls<ScoredOutline>(((BIGGEST_FACTOR - SMALLEST_FACTOR) / SIZE_CLASS).toInt() + 1)
        var radius = SMALLEST_FACTOR * r0
        while (radius < min(BIGGEST_FACTOR * r0, MAX_BIGGEST_RADIUS * shorterSide)) {
            val sizeClass = ((radius / r0 - SMALLEST_FACTOR) / SIZE_CLASS).toInt().coerceIn(best.indices)
            // As flat as the followed plate, and round.
            val shapes = listOf(PlateOutline(0.0, 0.0, radius, radius, base.rotation), base.scaled(radius / r0)).distinct()
            for (shape in shapes) {
                val points = OutlineShape(shape)
                forEachStep(0.25 * radius, BIGGER_CENTRE_STEP_PX) { dx ->
                    forEachStep(0.25 * radius, BIGGER_CENTRE_STEP_PX) { dy ->
                        val score = points.score(view.edges, view.x + dx, view.y + dy)
                        if (score > (best[sizeClass]?.score ?: 0.0)) {
                            best[sizeClass] = ScoredOutline(shape.copy(x = view.x + dx, y = view.y + dy), score)
                        }
                    }
                }
            }
            radius += BIGGER_RADIUS_STEP_PX
        }
        return best.filterNotNull().map { refineOutline(view.edges, it.outline).outline }
            .map { it.copy(x = it.x - view.x, y = it.y - view.y) }
    }

    /** How much of [outline] has an edge along it, in at least half of the frames. */
    private fun seen(views: List<PlateView>, outline: PlateOutline): Seen {
        val shape = OutlineShape(outline)
        val usual = usualEdge(views.map { view ->
            val at = bestOnGrid(view.edges, outline.movedBy(view), reach = 6.0, step = 3.0).outline
            shape.edgePerPoint(view.edges, at.x, at.y)
        })
        val quarters = shape.quarters(usual)
        fun inView(point: Int) =
            !quarters.oneSideCovered || !(if (quarters.isLeftCovered) shape.isLeft(point) else shape.isRight(point))
        val pointsInView = usual.indices.filter(::inView)
        val parts = (0 until PARTS).map { part -> (part * PART_POINTS until (part + 1) * PART_POINTS) }.filter { it.all(::inView) }
        return Seen(
            share = usual.count { it > EDGE_SEEN }.toDouble() / usual.size,
            shareInView = pointsInView.count { usual[it] > EDGE_SEEN }.toDouble() / pointsInView.size,
            weakestPart = parts.minOfOrNull { part -> part.map { usual[it] }.average() } ?: 0.0,
            quarters = quarters,
        )
    }

    /** The edge score over all frames, each with a few px of play. */
    private fun scoreTogether(views: List<PlateView>, outline: PlateOutline, sideCovered: Boolean): Double =
        views.sumOf { bestOnGrid(it.edges, outline.movedBy(it), reach = 8.0, step = 2.0, sideCovered = sideCovered).score } / views.size

    /** Small steps on the size and centre while the score over all frames rises. */
    private fun refineTogether(views: List<PlateView>, start: PlateOutline, sideCovered: Boolean): ScoredOutline {
        var best = ScoredOutline(start, scoreTogether(views, start, sideCovered))
        for (step in listOf(4.0, 2.0, 1.0)) {
            for (round in 0 until 5) {
                var moved = false
                for (move in TOGETHER_MOVES) {
                    val next = move(best.outline, step)
                    val score = scoreTogether(views, next, sideCovered)
                    if (score > best.score + 1e-4) {
                        best = ScoredOutline(next, score)
                        moved = true
                    }
                }
                if (!moved) break
            }
        }
        return best
    }

    /** [share] of the whole outline has an edge; [shareInView] and [weakestPart] leave out a covered side. */
    private class Seen(val share: Double, val shareInView: Double, val weakestPart: Double, val quarters: Quarters) {
        val sideCovered: Boolean get() = quarters.oneSideCovered
    }

    /** One plate-like outline around the followed plate; its centre is an offset. */
    private class Ring(val outline: PlateOutline, val seen: Seen, val score: Double = 0.0) {
        fun holds(tapX: Double, tapY: Double) = hypot(tapX - outline.x, tapY - outline.y) <= 1.04 * outline.radius

        fun toPlate(scale: Double) = outline.scaled(1 / scale).let {
            BiggestPlate(it.x, it.y, it.a, it.b, it.rotation, seen.shareInView, seen.quarters.hidden, seen.sideCovered)
        }
    }

    private fun isSame(p: PlateOutline, q: PlateOutline) = abs(p.x - q.x) + abs(p.y - q.y) + abs(p.a - q.a) + abs(p.b - q.b) <= 5.0

    companion object {
        /** Sure = this much of the outline is seen, or more. In clear videos every wrong pick was under 0.80. */
        const val SURE_SEEN = 0.85
        /** Two sizes or centres closer than this share of the radius belong to the same plate. */
        const val SAME_SIZE = 0.96
        /** A tapped plate must reach this edge score, and at every tap most of the best one there. */
        const val MIN_SCORE = 0.4
        const val SAME_PLATE_SCORE = 0.8

        // Radii as a share of the picture's shorter side.
        private const val MIN_RADIUS = 0.08
        private const val MAX_RADIUS = 0.30
        private const val MAX_REFINED_RADIUS = 0.32
        private const val MAX_BIGGEST_RADIUS = 0.31

        // Step 1. The tap is inside the plate, up to 0.9 of its radius from the centre.
        private const val TAP_INSIDE = 0.9
        private const val TAP_REACH = 0.85
        private const val COARSE_RADIUS_STEP_PX = 5.0
        private const val COARSE_CENTRE_STEP_PX = 8.0
        private const val DIFFERENT_CIRCLE_PX = 12.0
        private const val CIRCLES_TO_REFINE = 14
        private const val GRID_STEP_PX = 4.0
        /** Shortest / longest side of a plate seen at an angle (about 44°). */
        private const val MIN_RATIO = 0.72

        // Step 1, the second look: around the best outlines, radii as a share of theirs, the best circles of each refined.
        private const val SECOND_LOOKS = 3
        private const val SECOND_CIRCLES = 3
        private const val SECOND_SMALLEST = 0.82
        private const val SECOND_BIGGEST = 1.06
        private const val SECOND_RADIUS_STEP_PX = 2.5
        private const val SECOND_REACH_PX = 12.0
        private const val SECOND_CENTRE_STEP_PX = 4.0
        private const val SECOND_DIFFERENT_PX = 8.0
        /** 8 different places, and room for what the second look adds close to the best of them. */
        private const val OTHER_TAP_SPOTS = 8 + SECOND_LOOKS * SECOND_CIRCLES

        // Step 3.
        private const val SMALLEST_FACTOR = 0.9
        private const val BIGGEST_FACTOR = 2.4
        private const val SIZE_CLASS = 0.06
        private const val BIGGER_RADIUS_STEP_PX = 2.5
        private const val BIGGER_CENTRE_STEP_PX = 5.0
        private const val SIZE_BAND = 0.93
        private const val MIN_SEEN_TO_TRY = 0.45
        private const val PLATE_SEEN = 0.77
        private const val EDGE_SEEN = 0.35f
        /** The outline in 12 parts of 30°; a part under [MIN_PART] has no edge. */
        private const val PARTS = 12
        private const val PART_POINTS = OutlineShape.POINTS / PARTS
        private const val MIN_PART = 0.15

        /** With one frame a stack is often wrong; it was tested with 12. */
        private const val MIN_STACK_FRAMES = 6
        /** So many of the best outlines are starts for a stack. */
        private const val STACK_STARTS = 3

        // Step 4, shares of the biggest plate's radius: how far it's looked for around its expected place, and how much
        // the bar must move for a line. Seen well = this share of its usual score.
        private const val LINE_REACH = 0.1
        private const val LINE_SPREAD = 0.2
        private const val SEEN_WELL = 0.8

        private val TOGETHER_MOVES: List<(PlateOutline, Double) -> PlateOutline> = listOf(
            { o, d -> o.copy(a = o.a + d) }, { o, d -> o.copy(a = o.a - d) },
            { o, d -> o.copy(b = o.b + d) }, { o, d -> o.copy(b = o.b - d) },
            { o, d -> o.copy(x = o.x + d) }, { o, d -> o.copy(x = o.x - d) },
            { o, d -> o.copy(y = o.y + d) }, { o, d -> o.copy(y = o.y - d) },
        )

        private fun median(values: List<Float>): Float {
            val sorted = values.sorted()
            val middle = sorted.size / 2
            return if (sorted.size % 2 == 1) sorted[middle] else (sorted[middle - 1] + sorted[middle]) / 2
        }
    }
}

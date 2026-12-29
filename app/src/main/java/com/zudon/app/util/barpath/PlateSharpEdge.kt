package com.zudon.app.util.barpath

import kotlin.math.abs
import kotlin.math.hypot

/** A frame with the followed plate's centre in it (frame px). */
internal class PlateView(val edges: EdgeMap, val x: Double, val y: Double)

/** An outline whose centre is an offset from the followed centre, put into [view]. */
internal fun PlateOutline.movedBy(view: PlateView) = copy(x = x + view.x, y = y + view.y)

/**
 * The last step of step 3. Around a very clear edge many places get the full score, so the plate can be some px off; this
 * moves it to the sharpest edge over all [views], at most [MAX_SIZE_MOVE] and [MAX_CENTRE_MOVE] of its radius.
 * Only for a [score] of [CLEAR_EDGE_SCORE] or more: on a real 250 kg deadlift, with a less clear edge, it made the size worse.
 * [outline] has its centre as an offset, like [movedBy].
 */
internal fun toSharpestEdge(views: List<PlateView>, outline: PlateOutline, score: Double, sideCovered: Boolean): PlateOutline {
    if (score < CLEAR_EDGE_SCORE) return outline
    val maxSizeMove = MAX_SIZE_MOVE * outline.radius
    val maxCentreMove = MAX_CENTRE_MOVE * outline.radius
    var best = fitSharpest(views, outline, sideCovered, maxCentreMove)
    var step = FIRST_SIZE_STEP_PX
    while (step > LAST_SIZE_STEP_PX) {
        var moved = false
        for ((moveA, moveB) in SIZE_MOVES) {
            val next = best.outline.copy(a = best.outline.a + moveA * step, b = best.outline.b + moveB * step)
            if (abs(next.a - outline.a) > maxSizeMove || abs(next.b - outline.b) > maxSizeMove) continue
            val fit = fitSharpest(views, next, sideCovered, maxCentreMove)
            if (fit.score > best.score) {
                best = fit
                moved = true
            }
        }
        if (!moved) step /= 2
    }
    // The followed centre isn't exact in every frame, so the middle one of the moves counts.
    val moveX = median(best.moves.map { it.first })
    val moveY = median(best.moves.map { it.second })
    val share = (maxCentreMove / hypot(moveX, moveY).coerceAtLeast(1e-9)).coerceAtMost(1.0)
    return best.outline.copy(x = outline.x + share * moveX, y = outline.y + share * moveY)
}

/** One size in all frames: how sharp its edge is, and how far its centre moved in each of them. */
private class SharpFit(val outline: PlateOutline, val score: Double, val moves: List<Pair<Double, Double>>)

private fun fitSharpest(views: List<PlateView>, outline: PlateOutline, sideCovered: Boolean, maxCentreMove: Double): SharpFit {
    val shape = OutlineShape(outline, sideCovered)
    var sum = 0.0
    val moves = views.map { view ->
        val start = outline.movedBy(view)
        val at = refinePosition(view.edges, start, sideCovered, fine = true, firstStep = FIRST_CENTRE_STEP_PX, within = maxCentreMove).outline
        sum += shape.fineScore(view.edges, at.x, at.y)
        at.x - start.x to at.y - start.y
    }
    return SharpFit(outline, sum / views.size, moves)
}

/** From here on the edge is so clear that the score can't tell places a few px apart. */
internal const val CLEAR_EDGE_SCORE = 0.97
/** The limits of [toSharpestEdge], as a share of the plate's radius. */
internal const val MAX_SIZE_MOVE = 0.04
internal const val MAX_CENTRE_MOVE = 0.08

private const val FIRST_SIZE_STEP_PX = 2.0
private const val LAST_SIZE_STEP_PX = 0.2
private const val FIRST_CENTRE_STEP_PX = 2.0

/** Both axes together, then each alone. */
private val SIZE_MOVES = listOf(1 to 1, -1 to -1, 1 to 0, -1 to 0, 0 to 1, 0 to -1)

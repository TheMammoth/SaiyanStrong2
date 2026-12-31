package com.zudon.app.util.barpath

import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.round
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** One size for all frames and its mean edge score. */
internal class StackFit(val stack: PlateStack, val score: Double)

/**
 * Looks for a stack of plates in the frames where [picked] was found as one oval (docs/stacked_plates, tested in
 * stack.py). Null = the oval stays: the stack must be clearly better, clear itself, and seen at an angle.
 * [others] = the best other outlines around the bar. Centres are offsets from the followed one; all in frame px.
 */
internal suspend fun findStack(
    views: List<PlateView>, picked: PlateOutline, others: List<PlateOutline>, shorterSide: Int, log: (String) -> Unit,
): PlateStack? = coroutineScope {
    val startedNs = System.nanoTime()
    val maxRadius = PlateStack.MAX_RADIUS * shorterSide
    val plain = picked.upright()
    val starts = stackStarts(plain, others.map { it.upright() })
    val oval = async(Dispatchers.Default) { fitTogether(views, plain, maxRadius, keepsLength = true).score }
    val fits = starts.map { start -> async(Dispatchers.Default) { fitTogether(views, start, maxRadius, keepsLength = false) } }.awaitAll()
    // The oval as it was picked counts too: turned upright it can be a little different.
    val ovalScore = maxOf(oval.await(), scoreTogether(views, PlateStack(picked.x, picked.y, picked.a, picked.b, picked.rotation, 0.0)))
    val best = fits.filter { it.stack.isPossible(maxRadius) }.maxByOrNull { it.score }
    val isTaken = best != null && isBetter(best, ovalScore)
    log(
        String.format(
            Locale.US, "stack: %d starts, scores %s, oval %.3f, gain %.3f, angle %.0f, %s, %d ms", starts.size,
            fits.joinToString(" ") { String.format(Locale.US, "%.3f", it.score) }, ovalScore, (best?.score ?: 0.0) - ovalScore,
            best?.stack?.angleDeg ?: 0.0, if (isTaken) "taken" else "not taken", (System.nanoTime() - startedNs) / 1_000_000
        )
    )
    best?.stack?.takeIf { isTaken }
}

/** The stack [fit] replaces an oval with [ovalScore]. */
internal fun isBetter(fit: StackFit, ovalScore: Double): Boolean =
    fit.score >= ovalScore + MIN_GAIN && fit.score >= MIN_STACK_SCORE && fit.stack.angleDeg >= MIN_STACK_ANGLE_DEG

/** A stack from the side is one circle: only at an angle, or when the oval isn't sure, it's worth a look. */
internal fun BiggestPlate.maybeStack(): Boolean =
    Math.toDegrees(acos(centredAt(0.0 to 0.0).shortestToLongest)) >= MIN_STACK_ANGLE_DEG || seenAllRound < PlateFinder.SURE_SEEN

/** The outline with its short axis along the bar, turned as little as possible. */
internal fun PlateOutline.upright(): PlateStack {
    fun lessThanHalfATurn(turn: Double) = turn - PI * round(turn / PI)
    return listOf(
        PlateStack(x, y, a, b, lessThanHalfATurn(rotation), 0.0), PlateStack(x, y, b, a, lessThanHalfATurn(rotation + PI / 2), 0.0)
    ).filter { it.a <= PlateStack.MAX_WIDTH * it.b }.minBy { abs(it.rotation) }
        .let { it.copy(rotation = it.rotation.coerceIn(-START_TURN, START_TURN)) }
}

/** Every outline as it is and as a short stack, and stacks of other sizes: a tap can land on the small plate in front. */
private fun stackStarts(picked: PlateStack, others: List<PlateStack>): List<PlateStack> {
    val found = (listOf(picked) + others).distinct()
    val radius = maxOf(picked.a, picked.b)
    return found + found.map { it.copy(a = 0.85 * it.a, b = 0.97 * it.b, length = 30.0) } +
        START_SIZES.map { PlateStack(picked.x, picked.y, 0.7 * it * radius, it * radius, 0.0, length = 20.0) }
}

/** All six values in finer and finer steps, over all frames together, while the score rises. */
private suspend fun fitTogether(views: List<PlateView>, start: PlateStack, maxRadius: Double, keepsLength: Boolean): StackFit {
    val moves = if (keepsLength) STACK_MOVES.filter { it.length == 0.0 } else STACK_MOVES
    var best = StackFit(start, scoreTogether(views, start))
    var step = 1.0
    while (step > LAST_STACK_STEP) {
        currentCoroutineContext().ensureActive()
        val next = moves.map { best.stack.movedBy(it, step) }.filter { it.isPossible(maxRadius) }
            .map { StackFit(it, scoreTogether(views, it)) }.maxByOrNull { it.score } ?: return best
        if (next.score > best.score + MIN_STEP_GAIN) best = next else step /= 2
    }
    return best
}

/** The mean edge score over all frames. */
private fun scoreTogether(views: List<PlateView>, stack: PlateStack): Double {
    val shape = stack.shape()
    return views.sumOf { stack.placeIn(it, shape).score } / views.size
}

/** The best place in one frame, with a few px of play. */
private fun PlateStack.placeIn(view: PlateView, shape: OutlineShape): ScoredOutline =
    bestOnGrid(view.edges, plate.movedBy(view), reach = PLAY_PX, step = PLAY_STEP_PX, shape = shape)

/** Per frame how clear the edge is at every point of [stack]. */
internal fun edgesOf(views: List<PlateView>, stack: PlateStack): List<FloatArray> {
    val shape = stack.shape()
    return views.map { view -> stack.placeIn(view, shape).outline.let { shape.edgePerPoint(view.edges, it.x, it.y) } }
}

/** How much each value changes in one step of 1. */
private class StackMove(
    val x: Double = 0.0, val y: Double = 0.0, val a: Double = 0.0, val b: Double = 0.0, val rotation: Double = 0.0, val length: Double = 0.0,
) {
    operator fun plus(o: StackMove) = StackMove(x + o.x, y + o.y, a + o.a, b + o.b, rotation + o.rotation, length + o.length)
    operator fun times(k: Double) = StackMove(k * x, k * y, k * a, k * b, k * rotation, k * length)
}

private fun PlateStack.movedBy(move: StackMove, step: Double) = PlateStack(
    x + step * move.x, y + step * move.y, a + step * move.a, b + step * move.b, rotation + step * move.rotation, length + step * move.length
)

/** Each value alone, and the pairs that can trade with each other (width with length above all). */
private val STACK_MOVES: List<StackMove> = run {
    val x = StackMove(x = 4.0)
    val y = StackMove(y = 4.0)
    val a = StackMove(a = 5.0)
    val b = StackMove(b = 5.0)
    val rotation = StackMove(rotation = 0.12)
    val length = StackMove(length = 8.0)
    listOf(x, y, a, b, rotation, length).flatMap { one -> listOf(-2.0, -1.0, 1.0, 2.0).map { one * it } } +
        listOf(a to length, b to length, x to length, a to b, b to rotation, y to b).flatMap { (one, other) ->
            listOf(1.0 to 1.0, 1.0 to -1.0, -1.0 to 1.0, -1.0 to -1.0).map { (k, m) -> one * k + other * m }
        }
}

/** A stack must score this much more than the oval. On real videos where the oval is right it was 0.02 at most. */
private const val MIN_GAIN = 0.03
/** Under this its own edge isn't clear enough. */
private const val MIN_STACK_SCORE = 0.75
/** From the side the plates cover each other and the oval is right, but a small plate can score as a stack there. */
private const val MIN_STACK_ANGLE_DEG = 25.0

/** Sizes to start from, as shares of the picked outline's radius. */
private val START_SIZES = listOf(0.8, 1.0, 1.2, 1.4)
/** Just inside [PlateStack.MAX_TURN]. */
private const val START_TURN = 0.69
/** The followed centre isn't exact in every frame. */
private const val PLAY_PX = 6.0
private const val PLAY_STEP_PX = 3.0
/** The length then moves less than half a px. */
private const val LAST_STACK_STEP = 0.04
private const val MIN_STEP_GAIN = 1e-5

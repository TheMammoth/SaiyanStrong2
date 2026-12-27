package com.zudon.app.domain.util

import com.zudon.app.domain.model.LiftType
import kotlin.math.asin
import kotlin.math.sin

/**
 * How fast the man moves: slowly to the middle of the rep, a short stop, back, a short stop. Change the speed here.
 * Progress is the place on the slider, 0..1; 0.5 = the bottom of a squat, the top of a deadlift.
 */
object RepTiming {
    const val ROUND_SECONDS = 5.6f
    /** Shares of a round. */
    private const val THERE = 0.36f
    private const val STOP = 0.52f
    private const val BACK = 0.86f

    fun progressAt(seconds: Float): Float {
        val share = (seconds / ROUND_SECONDS).mod(1f)
        return when {
            share < THERE -> soft(share / THERE) / 2
            share < STOP -> 0.5f
            share < BACK -> 0.5f + soft((share - STOP) / (BACK - STOP)) / 2
            else -> 1f
        }
    }

    /** Where in a round he is at [progress], to go on from there. */
    fun secondsAt(progress: Float): Float = ROUND_SECONDS * when {
        progress <= 0f -> 0f
        progress <= 0.5f -> THERE * unsoft(progress * 2)
        else -> STOP + (BACK - STOP) * unsoft(progress.coerceAtMost(1f) * 2 - 1)
    }

    /** The picture when nothing may move: the bottom of the squat, the start of the deadlift. */
    fun stillProgress(lift: LiftType): Float = if (lift == LiftType.SQUAT) 0.5f else 0f

    private fun soft(share: Float) = share * share * (3 - 2 * share)

    /** The other way round of [soft]. */
    private fun unsoft(value: Float) = (0.5 - sin(asin(1 - 2 * value.coerceIn(0f, 1f).toDouble()) / 3)).toFloat()
}

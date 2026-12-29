package com.zudon.app.domain.util

import com.zudon.app.domain.model.LiftType
import kotlin.math.abs
import kotlin.math.roundToInt

/** The man from 45 degrees, in the lifts that aren't [isDrawnFromTheSide]: the same 25 pictures there and back. He himself is a [PressMan]. */
object TurnedMan {
    /** Frame 0 at both ends of the slider, the last one in the middle. */
    fun frameAt(progress: Float, frames: Int): Int {
        val half = 1 - abs(2 * progress.coerceIn(0f, 1f) - 1)
        return (half * (frames - 1)).roundToInt()
    }

    fun ticks(lift: LiftType): List<MotionTick> {
        val (ends, middle) = if (lift == LiftType.BENCH) "LOCK" to "CHEST" else "RACK" to "LOCK"
        return listOf(MotionTick(0f, ends), MotionTick(0.5f, middle), MotionTick(1f, ends))
    }
}

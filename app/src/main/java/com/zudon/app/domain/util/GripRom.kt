package com.zudon.app.domain.util

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * How much a grip shortens a pull-up, a chin-up or a dip (docs/grip_spec.md): hands wider or narrower than the shoulders put
 * the straight arms at an angle, so he hangs less deep.
 */
object GripRom {
    /** The widths that make sense, middle to middle. */
    val WIDTHS_CM = 20.0..120.0
    /** Between the two shoulder joints, as a share of height. An estimate: a tape can't measure it, and it changes little. */
    private const val SHOULDERS = 0.21
    /** The most an arm can lean, as a share of its length: any grip has a result. */
    private const val MAX_LEAN = 0.9
    private const val MIN_ROM_CM = 5.0

    /** What a [gripCm] (middle to middle) takes away from the distance. */
    fun lostCm(gripCm: Double, body: BodyLengths): Double {
        val arm = body.armCm
        val aside = (abs(gripCm - SHOULDERS * body.heightCm) / 2).coerceAtMost(MAX_LEAN * arm)
        return arm - sqrt(arm * arm - aside * aside)
    }

    fun romCm(normalCm: Double, gripCm: Double, body: BodyLengths): Double =
        (normalCm - lostCm(gripCm, body)).coerceAtLeast(MIN_ROM_CM)
}

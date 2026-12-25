package com.saiyanstrong.domain.util

import kotlin.math.abs

/** "90 cm is far from your usual 58 cm". */
data class RomWarning(val measuredCm: Double, val usualCm: Double)

/** Compares a video's ROM with what's known for the lift: a wrong plate makes every number wrong by the same factor. */
object RomCheck {
    const val MAX_DIFFERENCE = 0.25
    const val MIN_VIDEOS = 3

    /** Tape, else body measurements, else the median of at least [MIN_VIDEOS] earlier videos; null = nothing known. */
    fun usualRomCm(tapeCm: Double?, bodyCm: Double?, earlierVideosCm: List<Double>): Double? {
        tapeCm?.takeIf { it > 0.0 }?.let { return it }
        bodyCm?.takeIf { it > 0.0 }?.let { return it }
        return earlierVideosCm.filter { it > 0.0 }.takeIf { it.size >= MIN_VIDEOS }?.let { median(it) }
    }

    /** The middle rep against [usualCm]; null = close enough, or nothing to compare. */
    fun check(repRomsCm: List<Double>, usualCm: Double?): RomWarning? {
        if (usualCm == null || usualCm <= 0.0 || repRomsCm.isEmpty()) return null
        val measured = median(repRomsCm)
        return RomWarning(measured, usualCm).takeIf { abs(measured - usualCm) > MAX_DIFFERENCE * usualCm }
    }

    /** [measured] with [check] taken into account. A "Path only" result shows no ROM, so there's nothing to compare. */
    fun judge(measured: MeasurementConfidence, repRomsCm: List<Double>, usualCm: Double?): Pair<MeasurementConfidence, RomWarning?> {
        val warning = if (measured.level == ConfidenceLevel.RED) null else check(repRomsCm, usualCm)
        return (if (warning != null) measured.withRomFarOff() else measured) to warning
    }

    private fun median(values: List<Double>): Double {
        val sorted = values.sorted()
        val middle = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[middle] else (sorted[middle - 1] + sorted[middle]) / 2.0
    }
}

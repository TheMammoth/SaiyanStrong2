package com.saiyanstrong.domain.util

import kotlin.math.abs

/** Tape method: ROM = difference between the start and end height marked on the wall. */
object TapeRomCalculator {
    const val MIN_CM = 2.0
    const val MAX_CM = 150.0

    /** The ROM in cm, or null when a height isn't a number or the difference is out of range. */
    fun romCm(startText: String, endText: String): Double? {
        val start = BodyMeasurementValidator.parse(startText) ?: return null
        val end = BodyMeasurementValidator.parse(endText) ?: return null
        if (start < 0.0 || end < 0.0) return null
        return abs(end - start).takeIf { it in MIN_CM..MAX_CM }
    }
}

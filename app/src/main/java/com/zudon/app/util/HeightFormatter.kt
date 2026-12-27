package com.zudon.app.util

import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/** The one place that writes how high something was lifted: "80 cm", "1 m", "1.2 m". Number and unit stay on one line. */
object HeightFormatter {
    private const val SPACE = '\u00A0'

    fun format(metres: Double): String {
        val centimetres = (metres * 20).roundToInt() * 5
        if (centimetres < 100) return "$centimetres${SPACE}cm"
        val tenths = (metres * 10).roundToLong()
        val number = if (tenths % 10 == 0L) "${tenths / 10}" else "%.1f".format(Locale.US, tenths / 10.0)
        return "$number${SPACE}m"
    }
}

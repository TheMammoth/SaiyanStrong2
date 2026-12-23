package com.saiyanstrong.util

import java.util.Locale

/** The one place that turns work into text: "8.2 kJ", "≈ 8.2 kJ" when estimated, "312 kJ" from 100 up. */
object WorkFormatter {
    fun format(kilojoules: Double, estimated: Boolean = false): String {
        val number = if (kilojoules >= 99.95) "%,.0f" else "%.1f"
        return (if (estimated) "≈ " else "") + number.format(Locale.US, kilojoules) + " kJ"
    }

    /** Hard sets per muscle: "12", "7.5". */
    fun formatSets(sets: Double): String =
        if (sets % 1.0 == 0.0) sets.toLong().toString() else "%.1f".format(Locale.US, sets)
}

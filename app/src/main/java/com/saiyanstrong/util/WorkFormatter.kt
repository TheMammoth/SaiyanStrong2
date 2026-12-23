package com.saiyanstrong.util

import java.util.Locale

/** The one place that turns work into text: "8.2 kJ", "≈ 8.2 kJ" when estimated, "312 kJ" from 100 up. */
object WorkFormatter {
    fun format(kilojoules: Double, estimated: Boolean = false): String {
        val number = if (kilojoules >= 99.95) "%,.0f" else "%.1f"
        return (if (estimated) "≈ " else "") + number.format(Locale.US, kilojoules) + " kJ"
    }

    /** The same work in kWh, for totals: "0.013 kWh". One set is too small for it. 1 kWh = 3,600 kJ. */
    fun formatKwh(kilojoules: Double, estimated: Boolean = false): String {
        val kwh = kilojoules / 3600.0
        val number = if (kwh >= 9.995) "%,.1f" else if (kwh >= 0.0995) "%.2f" else "%.3f"
        return (if (estimated) "≈ " else "") + number.format(Locale.US, kwh) + " kWh"
    }

    /** Hard sets per muscle: "12", "7.5". */
    fun formatSets(sets: Double): String =
        if (sets % 1.0 == 0.0) sets.toLong().toString() else "%.1f".format(Locale.US, sets)
}

package com.saiyanstrong.util

import java.util.Locale

/** The one place that turns power into text: "0.90 hp", "0.90 hp est.", "662 W". Metric horsepower: 1 hp = 735.5 W. */
object PowerFormatter {
    private const val WATTS_PER_HP = 735.5

    fun format(watts: Double, estimated: Boolean = false): String {
        val horsepower = watts / WATTS_PER_HP
        val number = if (horsepower >= 9.995) "%,.1f" else "%.2f"
        return number.format(Locale.US, horsepower) + " hp" + if (estimated) " est." else ""
    }

    fun formatWatts(watts: Double): String = "%,.0f W".format(Locale.US, watts)

    /** Both, for a row of details: "1.31 hp · 962 W". */
    fun formatBoth(watts: Double): String = "${format(watts)} · ${formatWatts(watts)}"
}

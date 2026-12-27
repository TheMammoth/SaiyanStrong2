package com.zudon.app.util

import java.util.Locale
import kotlin.math.roundToLong

object WeightFormatter {
    fun format(kg: Double): String =
        if (kg == kg.toLong().toDouble()) "${kg.toLong()} kg"
        else "%.1f kg".format(kg)

    fun formatVolume(kg: Double): String =
        if (kg >= 1_000) "%.2f t".format(kg / 1_000)
        else "${kg.toInt()} kg"

    /** Every kg of a big total: "24 500 kg". */
    fun formatTotal(kg: Double): String = "%,d".format(Locale.US, kg.roundToLong()).replace(',', ' ') + " kg"

    fun formatOneRm(kg: Double): String = "%.1f kg".format(kg)
}

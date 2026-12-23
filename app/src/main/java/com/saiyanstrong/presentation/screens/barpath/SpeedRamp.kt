package com.saiyanstrong.presentation.screens.barpath

import androidx.compose.ui.graphics.toArgb
import com.saiyanstrong.domain.model.RepMetrics
import com.saiyanstrong.presentation.theme.Danger
import com.saiyanstrong.presentation.theme.GiOrange
import com.saiyanstrong.presentation.theme.KiGold
import com.saiyanstrong.presentation.theme.ScouterGreen
import kotlin.math.abs

/** Share of the rep's peak speed → colour. Each step also gets brighter, so it reads without red/green vision. */
private val RAMP = listOf(
    0.20 to Danger.toArgb(),
    0.45 to GiOrange.toArgb(),
    0.70 to KiGold.toArgb(),
    0.95 to ScouterGreen.toArgb(),
)

/**
 * Speed ramp (ARGB), blended between the [RAMP] stops: slow / sticking = red, then orange and gold,
 * near [peakMs] = green. Speeds outside the stops clamp to the end colours.
 */
internal fun speedColorArgb(speedMs: Double, peakMs: Double): Int {
    val t = if (peakMs <= 0.0) 0.0 else (abs(speedMs) / peakMs).coerceIn(0.0, 1.0)
    if (t <= RAMP.first().first) return RAMP.first().second
    val next = RAMP.indexOfFirst { t < it.first }
    if (next < 0) return RAMP.last().second
    val (from, fromColor) = RAMP[next - 1]
    val (to, toColor) = RAMP[next]
    return lerpArgb(fromColor, toColor, (t - from) / (to - from))
}

private fun lerpArgb(a: Int, b: Int, t: Double): Int {
    fun ch(shift: Int) = (((a shr shift) and 0xFF) + (((b shr shift) and 0xFF) - ((a shr shift) and 0xFF)) * t).toInt().coerceIn(0, 255)
    return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
}

/** |Speed| at [tMs] from the rep whose series covers it, and that rep's peak; null outside every rep. */
internal fun segmentSpeed(tMs: Long, reps: List<RepMetrics>): Pair<Double, Double>? {
    val rep = reps.firstOrNull { it.series.isNotEmpty() && tMs in it.series.first().tMs..it.series.last().tMs } ?: return null
    val point = rep.series.minByOrNull { abs(it.tMs - tMs) } ?: return null
    return abs(point.velocityMs) to rep.peakVelocity.velocityMs
}

package com.saiyanstrong.presentation.screens.barpath

import androidx.compose.ui.graphics.toArgb
import com.saiyanstrong.domain.model.RepMetrics
import com.saiyanstrong.presentation.theme.PowerAmber
import com.saiyanstrong.presentation.theme.SpeedRampFast
import com.saiyanstrong.presentation.theme.SpeedRampSlow
import kotlin.math.abs

private val RAMP_SLOW = SpeedRampSlow.toArgb()
private val RAMP_MID = PowerAmber.toArgb()
private val RAMP_FAST = SpeedRampFast.toArgb()

/**
 * Single-hue sequential speed ramp (ARGB): 0 m/s → pale gold, [peakMs] → deep orange, through
 * PowerAmber halfway. Speeds above the peak clamp to the darkest colour.
 */
internal fun speedColorArgb(speedMs: Double, peakMs: Double): Int {
    val t = if (peakMs <= 0.0) 0.0 else (abs(speedMs) / peakMs).coerceIn(0.0, 1.0)
    return if (t <= 0.5) lerpArgb(RAMP_SLOW, RAMP_MID, t * 2) else lerpArgb(RAMP_MID, RAMP_FAST, (t - 0.5) * 2)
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

package com.saiyanstrong.domain.usecase

import com.saiyanstrong.domain.model.BarPathAnalysis
import com.saiyanstrong.domain.model.BarPathSample
import com.saiyanstrong.domain.model.RepMetrics
import com.saiyanstrong.domain.model.VelocityZone
import com.saiyanstrong.domain.util.BarSignal
import com.saiyanstrong.domain.util.BarSignalBuilder
import com.saiyanstrong.domain.util.RepMetricsCalculator
import com.saiyanstrong.domain.util.VideoRepDetector
import javax.inject.Inject

private const val GRAVITY_MS2 = 9.81

/** One detected rep of an analysed video: summary [analysis] (with [BarPathAnalysis.metrics]). */
data class VideoRep(val index: Int, val analysis: BarPathAnalysis)

/**
 * Offline video set analysis: compensated track → metres (up positive) on a uniform grid →
 * Savitzky-Golay → [VideoRepDetector] → [RepMetricsCalculator] per rep. Power comes from the same
 * smoothed signal over lift-off → concentric end: F = m·(g + a), P = F·v.
 */
class AnalyzeVideoSetUseCase @Inject constructor() {

    fun execute(samples: List<BarPathSample>, metersPerPixel: Double, massKg: Double): List<VideoRep> {
        val signal = BarSignalBuilder.build(samples, metersPerPixel) ?: return emptyList()
        val detection = VideoRepDetector.detect(signal)
        return RepMetricsCalculator.compute(signal, detection).mapIndexed { i, metrics ->
            VideoRep(i + 1, toAnalysis(signal, metrics, massKg))
        }
    }

    private fun toAnalysis(signal: BarSignal, m: RepMetrics, massKg: Double): BarPathAnalysis {
        val t = signal.tMs
        val v = signal.velocityMs
        val from = t.indexOfFirst { it.toLong() >= m.liftOffMs }.coerceAtLeast(0)
        val to = t.indexOfLast { it.toLong() <= m.concentricEndMs }.coerceAtLeast(from)
        val powers = (from..to).map { i ->
            val lo = (i - 1).coerceAtLeast(0)
            val hi = (i + 1).coerceAtMost(signal.size - 1)
            val dt = (t[hi] - t[lo]) / 1000.0
            val acceleration = if (dt > 0) (v[hi] - v[lo]) / dt else 0.0
            massKg * (GRAVITY_MS2 + acceleration) * v[i]
        }
        return BarPathAnalysis(
            peakVelocityMs = m.peakVelocity.velocityMs,
            meanConcentricVelocityMs = m.meanConcentricVelocityMs,
            peakPowerWatts = powers.maxOrNull() ?: 0.0,
            meanPowerWatts = if (powers.isNotEmpty()) powers.average() else 0.0,
            rangeOfMotionCm = m.romCm,
            barPathDeviationCm = m.driftMaxCm - m.driftMinCm,
            velocityZone = VelocityZone.fromVelocity(m.meanConcentricVelocityMs),
            metrics = m,
        )
    }
}

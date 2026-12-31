package com.zudon.app.domain.usecase

import com.zudon.app.domain.model.BarPathAnalysis
import com.zudon.app.domain.model.BarPathSample
import com.zudon.app.domain.model.RepMetrics
import com.zudon.app.domain.model.VelocityZone
import com.zudon.app.domain.util.BarSignal
import com.zudon.app.domain.util.BarSignalBuilder
import com.zudon.app.domain.util.FilterComparison
import com.zudon.app.domain.util.FilterTable
import com.zudon.app.domain.util.EdgeJumps
import com.zudon.app.domain.util.PathCorrection
import com.zudon.app.domain.util.RepMetricsCalculator
import com.zudon.app.domain.util.TrackGate
import com.zudon.app.domain.util.VideoRepDetector
import javax.inject.Inject

private const val GRAVITY_MS2 = 9.81

/** One detected rep of an analysed video: summary [analysis] (with [BarPathAnalysis.metrics]). */
data class VideoRep(val index: Int, val analysis: BarPathAnalysis)

/**
 * Offline video set analysis: compensated track → metres (up positive) on a uniform grid →
 * Savitzky-Golay → [VideoRepDetector] → [RepMetricsCalculator] per rep. Power comes from the same
 * smoothed signal over lift-off → concentric end: F = m·(g + a), P = F·v (peak power from the peak
 * velocity line, see [BarSignal.peakVelocityMs]).
 */
class AnalyzeVideoSetUseCase @Inject constructor() {

    /**
     * Before any smoothing: frames on which the plate's outline jumped away and back ([EdgeJumps]), and jumps faster
     * than 3 m/s from the last good point, become LOST and are interpolated over ([TrackGate]). Use the result for the analysis AND the overlay.
     */
    fun cleanTrack(samples: List<BarPathSample>, metersPerPixel: Double): List<BarPathSample> =
        TrackGate.rejectJumps(EdgeJumps.markLost(samples, metersPerPixel), metersPerPixel)

    /**
     * Debug export, one row per tracked frame: t (ms), raw image position, camera-compensated
     * position (source px), match confidence, homography inliers / accepted, height above the first
     * rep's floor (cm) and velocity (m/s) from the smoothed signal at that time, and whether the frame
     * was LOST (interpolated), camera model and picture quarters its points cover, edge score, what the position comes
     * from (edge or pattern) and where the other one of those had the plate. Pass [cleanTrack]'s output.
     */
    fun frameCsv(samples: List<BarPathSample>, metersPerPixel: Double): String {
        val sorted = samples.sortedBy { it.timestampMs }
        val signal = BarSignalBuilder.build(sorted, metersPerPixel)
        val floorM = signal?.let { VideoRepDetector.detect(it).reps.firstOrNull()?.floorM } ?: 0.0
        // Signal height is relative to the first MEASURED sample's compensated position.
        val origin = sorted.firstOrNull { !it.interpolated }
        val correction = PathCorrection.of(sorted)
        fun num(v: Double?, digits: Int) = v?.let { "%.${digits}f".format(java.util.Locale.US, it) } ?: ""
        return buildString {
            append("t,xImg,yImg,xRef,yRef,confidence,inliers,homographyAccepted,height_cm,v_mps,lost,model,inlierQuarters,edgeScore,method,xOther,yOther\n")
            sorted.forEach { s ->
                val yRef = s.stableYPx ?: s.yPx
                val heightCm = origin?.let {
                    val down = correction.down((s.stableXPx ?: s.xPx) - (it.stableXPx ?: it.xPx), yRef - (it.stableYPx ?: it.yPx))
                    (-down * metersPerPixel - floorM) * 100
                }
                val v = signal?.let { velocityAt(it, s.timestampMs.toDouble()) }
                append(s.timestampMs).append(',')
                append(num(s.xPx, 2)).append(',').append(num(s.yPx, 2)).append(',')
                append(num(s.stableXPx, 2)).append(',').append(num(s.stableYPx, 2)).append(',')
                append(num(s.confidence, 3)).append(',')
                append(s.inliers?.toString() ?: "").append(',')
                append(s.homographyAccepted?.toString() ?: "").append(',')
                append(num(heightCm, 2)).append(',').append(num(v, 3)).append(',')
                append(s.interpolated).append(',')
                append(s.cameraModel?.name?.lowercase() ?: "").append(',').append(s.inlierQuarters?.toString() ?: "").append(',')
                append(num(s.edgeScore, 3)).append(',').append(if (s.byEdge) "edge" else "pattern").append(',')
                append(num(s.otherXPx, 2)).append(',').append(num(s.otherYPx, 2)).append('\n')
            }
        }
    }

    private fun velocityAt(signal: BarSignal, tMs: Double): Double {
        val t = signal.tMs
        if (tMs <= t.first()) return signal.velocityMs.first()
        if (tMs >= t.last()) return signal.velocityMs.last()
        val i = ((tMs - t.first()) / signal.intervalMs).toInt().coerceIn(0, signal.size - 2)
        val f = (tMs - t[i]) / (t[i + 1] - t[i])
        return signal.velocityMs[i] + f * (signal.velocityMs[i + 1] - signal.velocityMs[i])
    }

    /** Debug app: today's filter next to other ones. Pass [cleanTrack]'s output. Null = no reps. */
    fun compareFilters(samples: List<BarPathSample>, metersPerPixel: Double): FilterTable? = FilterComparison.of(samples, metersPerPixel)

    fun execute(samples: List<BarPathSample>, metersPerPixel: Double, massKg: Double): List<VideoRep> {
        val signal = BarSignalBuilder.build(samples, metersPerPixel) ?: return emptyList()
        val detection = VideoRepDetector.detect(signal)
        return RepMetricsCalculator.compute(signal, detection).mapIndexed { i, metrics ->
            VideoRep(i + 1, toAnalysis(signal, metrics, massKg))
        }
    }

    private fun toAnalysis(signal: BarSignal, m: RepMetrics, massKg: Double): BarPathAnalysis {
        val t = signal.tMs
        val from = t.indexOfFirst { it.toLong() >= m.liftOffMs }.coerceAtLeast(0)
        val to = t.indexOfLast { it.toLong() <= m.concentricEndMs }.coerceAtLeast(from)
        fun powers(v: DoubleArray) = (from..to).map { i ->
            val lo = (i - 1).coerceAtLeast(0)
            val hi = (i + 1).coerceAtMost(signal.size - 1)
            val dt = (t[hi] - t[lo]) / 1000.0
            val acceleration = if (dt > 0) (v[hi] - v[lo]) / dt else 0.0
            massKg * (GRAVITY_MS2 + acceleration) * v[i]
        }
        val meanPowers = powers(signal.velocityMs)
        val peakPowers = powers(signal.peakVelocityMs(m.concentricEndMs - m.liftOffMs))
        return BarPathAnalysis(
            peakVelocityMs = m.peakVelocity.velocityMs,
            meanConcentricVelocityMs = m.meanConcentricVelocityMs,
            peakPowerWatts = peakPowers.maxOrNull() ?: 0.0,
            meanPowerWatts = if (meanPowers.isNotEmpty()) meanPowers.average() else 0.0,
            rangeOfMotionCm = m.romCm,
            barPathDeviationCm = m.driftMaxCm - m.driftMinCm,
            velocityZone = VelocityZone.fromVelocity(m.meanConcentricVelocityMs),
            metrics = m,
        )
    }
}

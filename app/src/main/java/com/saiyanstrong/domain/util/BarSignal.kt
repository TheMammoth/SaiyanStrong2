package com.saiyanstrong.domain.util

import com.saiyanstrong.domain.model.BarPathSample
import kotlin.math.roundToInt

/**
 * The bar's track as a uniformly sampled metric signal: [heightM] up positive, [xM] in frame
 * direction (+ = right), both relative to the first sample; [velocityMs] = d(height)/dt.
 * Re-zeroing to a rep's floor (the stationary bar before lift-off) is [VideoRepDetector]'s job —
 * height − floorHeight equals the spec's −(yRef − yRefFloor)·metersPerPixel.
 */
class BarSignal(
    val tMs: DoubleArray,
    val heightM: DoubleArray,
    val velocityMs: DoubleArray,
    val xM: DoubleArray,
    val intervalMs: Double,
    /** Velocity from a lighter smoothing pass: keeps the short peak of a fast lift, but shows more tracking jitter. */
    val lightVelocityMs: DoubleArray = velocityMs,
) {
    val size: Int get() = tMs.size

    /**
     * The velocity to read peaks from and to draw, for a lift that took [liftMs]. On slow lifts the light pass
     * reads jitter as speed (simulated: up to 4% too high), and the normal one loses nothing.
     */
    fun peakVelocityMs(liftMs: Long): DoubleArray = if (liftMs < FAST_LIFT_MS) lightVelocityMs else velocityMs

    companion object {
        const val FAST_LIFT_MS = 1500L
    }
}

object BarSignalBuilder {

    /** Savitzky-Golay window length in seconds (≈ 9 samples at 30 fps). */
    const val SG_WINDOW_SECONDS = 0.3

    /** The lighter window for the peaks of fast lifts (5 samples at 30 fps, 9 at 60). */
    const val LIGHT_SG_WINDOW_SECONDS = 0.15

    /**
     * Compensated samples ([BarPathSample.stableXPx]/[stableYPx], raw px when absent) → metres,
     * resampled to a uniform grid at the median real frame interval (linear interpolation over the
     * real timestamps). LOST points ([BarPathSample.interpolated]) are dropped first, so the grid
     * interpolates across them from real measurements. Then ONE Savitzky-Golay pass (quadratic,
     * window ≈ 0.3 s = 9 samples at 30 fps) on the raw height gives the smoothed height and, from
     * the same fit, the velocity; x is smoothed the same way. Null if fewer
     * than 3 measured samples.
     */
    fun build(samples: List<BarPathSample>, metersPerPixel: Double): BarSignal? {
        val measured = samples.filter { !it.interpolated }
            .sortedBy { it.timestampMs }
            .distinctBy { it.timestampMs }
        if (measured.size < 3) return null
        val t = DoubleArray(measured.size) { measured[it].timestampMs.toDouble() }
        val y = DoubleArray(measured.size) { measured[it].stableYPx ?: measured[it].yPx }
        val x = DoubleArray(measured.size) { measured[it].stableXPx ?: measured[it].xPx }

        val interval = medianInterval(t)
        if (interval <= 0.0) return null
        val count = ((t.last() - t.first()) / interval).toInt() + 1
        val grid = DoubleArray(count) { t.first() + it * interval }
        val yGrid = interpolate(t, y, grid)
        val xGrid = interpolate(t, x, grid)

        // Undo the phone's lean and the shorter look of a tilted camera.
        val correction = PathCorrection.of(measured)
        val heightRaw = grid.indices.map { -correction.down(xGrid[it] - xGrid[0], yGrid[it] - yGrid[0]) * metersPerPixel }
        val xRaw = grid.indices.map { correction.sideways(xGrid[it] - xGrid[0], yGrid[it] - yGrid[0]) * metersPerPixel }
        val window = sgWindow(interval)
        val gridList = grid.toList()
        // One SG pass on the raw height: smoothed height AND velocity from the same fit.
        val (height, velocity) = SavitzkyGolayFilter.smoothWithVelocity(heightRaw, gridList, window)
        val light = SavitzkyGolayFilter.smoothWithVelocity(heightRaw, gridList, sgWindow(interval, LIGHT_SG_WINDOW_SECONDS)).second
        return BarSignal(
            tMs = grid,
            heightM = height.toDoubleArray(),
            velocityMs = velocity.toDoubleArray(),
            xM = SavitzkyGolayFilter.smooth(xRaw, window).toDoubleArray(),
            intervalMs = interval,
            lightVelocityMs = light.toDoubleArray(),
        )
    }

    /** Odd SG window covering ≈ [seconds]: 9 at 30 fps for 0.3 s, 5 minimum. */
    fun sgWindow(intervalMs: Double, seconds: Double = SG_WINDOW_SECONDS): Int {
        val n = (seconds * 1000.0 / intervalMs).roundToInt().coerceAtLeast(5)
        return if (n % 2 == 0) n + 1 else n
    }

    internal fun medianInterval(t: DoubleArray): Double {
        val gaps = (1 until t.size).map { t[it] - t[it - 1] }.filter { it > 0.0 }.sorted()
        if (gaps.isEmpty()) return 0.0
        val mid = gaps.size / 2
        return if (gaps.size % 2 == 1) gaps[mid] else (gaps[mid - 1] + gaps[mid]) / 2.0
    }

    /** Linear interpolation of (t, v) at each grid time; grid times outside t are clamped. */
    internal fun interpolate(t: DoubleArray, v: DoubleArray, grid: DoubleArray): DoubleArray {
        var j = 0
        return DoubleArray(grid.size) { i ->
            val g = grid[i]
            while (j < t.size - 2 && t[j + 1] < g) j++
            when {
                g <= t.first() -> v.first()
                g >= t.last() -> v.last()
                else -> {
                    val f = (g - t[j]) / (t[j + 1] - t[j])
                    v[j] + f * (v[j + 1] - v[j])
                }
            }
        }
    }
}

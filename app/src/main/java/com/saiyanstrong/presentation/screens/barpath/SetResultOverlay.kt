package com.saiyanstrong.presentation.screens.barpath

import com.saiyanstrong.domain.model.BarPathSample
import com.saiyanstrong.domain.model.RepMetrics
import kotlin.math.abs

/**
 * Pure geometry/timing for the result player's overlay (no Android/Compose — unit-tested).
 *
 * The path is stored camera-compensated, in REFERENCE-frame source px ([BarPathSample.stableXPx]).
 * Each sample carries its frame's homography H (current → reference). To draw the path on the frame
 * being shown, every reference point is mapped through H⁻¹ of THAT frame — so the line stays glued to
 * the plate even when the phone moved.
 */

enum class PathPhase { CONCENTRIC, ECCENTRIC }

/** One drawable piece of the path, in the shown frame's source px. */
data class PathSegment(
    val x0: Double, val y0: Double, val x1: Double, val y1: Double, val phase: PathPhase,
    /** |Bar speed| (m/s) at the segment and its rep's peak — for the speed colouring. */
    val speedMs: Double = 0.0,
    val repPeakMs: Double = 0.0,
)

/** Live numbers at the playback time: speed/height while inside a rep's series, and what is known by then about
 * ONE rep: [lowered] once its lowering has ended, [finished] (Average / Peak / ROM) once its lift has. */
data class LiveReadout(val speedMs: Double?, val heightCm: Double?, val finished: RepMetrics?, val lowered: RepMetrics? = null)

/** Inverse of a 3×3 row-major homography; null when singular. */
internal fun invertHomography(h: DoubleArray): DoubleArray? {
    val a = h[0]; val b = h[1]; val c = h[2]
    val d = h[3]; val e = h[4]; val f = h[5]
    val g = h[6]; val i = h[7]; val k = h[8]
    val co0 = e * k - f * i
    val co1 = -(d * k - f * g)
    val co2 = d * i - e * g
    val det = a * co0 + b * co1 + c * co2
    if (abs(det) < 1e-12) return null
    return doubleArrayOf(
        co0 / det, -(b * k - c * i) / det, (b * f - c * e) / det,
        co1 / det, (a * k - c * g) / det, -(a * f - c * d) / det,
        co2 / det, -(a * i - b * g) / det, (a * e - b * d) / det,
    )
}

internal fun applyHomography(h: DoubleArray, x: Double, y: Double): Pair<Double, Double> {
    val w = h[6] * x + h[7] * y + h[8]
    return (h[0] * x + h[1] * y + h[2]) / w to (h[3] * x + h[4] * y + h[5]) / w
}

/** Which phase of which rep [tMs] falls in; null between phases (setup, standing, racking). */
internal fun phaseAt(tMs: Long, reps: List<RepMetrics>): PathPhase? {
    for (rep in reps) {
        if (tMs in rep.liftOffMs..rep.concentricEndMs) return PathPhase.CONCENTRIC
        val start = rep.eccentricStartMs
        val end = rep.eccentricEndMs
        if (start != null && end != null && tMs in start..end) return PathPhase.ECCENTRIC
    }
    return null
}

/** What stays the same about the piece of path that ends at a sample, whatever frame is shown. */
internal class SegmentInfo(val phase: PathPhase, val speedMs: Double, val repPeakMs: Double)

/** For each of [samples]: the piece from the sample before it; null outside the reps. */
internal fun segmentInfo(samples: List<BarPathSample>, reps: List<RepMetrics>): List<SegmentInfo?> =
    samples.indices.map { i -> if (i == 0) null else segmentInfoBetween(samples[i - 1], samples[i], reps) }

private fun segmentInfoBetween(from: BarPathSample, to: BarPathSample, reps: List<RepMetrics>): SegmentInfo? {
    val midMs = (from.timestampMs + to.timestampMs) / 2
    val phase = phaseAt(midMs, reps) ?: return null
    val (speed, peak) = segmentSpeed(midMs, reps) ?: (0.0 to 0.0)
    return SegmentInfo(phase, speed, peak)
}

/** The sample shown at playback time [tMs] (nearest by time); null when empty. */
internal fun sampleAt(samples: List<BarPathSample>, tMs: Long): BarPathSample? =
    samples.minByOrNull { abs(it.timestampMs - tMs) }

/** A speed for display: anything under 0.005 m/s either way is "0.00", never "-0.00". */
internal fun formatSpeed(ms: Double): String = "%.2f".format(if (abs(ms) < 0.005) 0.0 else ms)

/** A height in whole cm for display, never "-0". */
internal fun formatHeightCm(cm: Double): String = "%.0f".format(if (abs(cm) < 0.5) 0.0 else cm)

/** Puts a sample on the shown frame [current]; raw positions when the samples carry no camera data. */
private fun shownIn(current: BarPathSample): (BarPathSample) -> Pair<Double, Double> {
    val inverse = current.homography?.let { invertHomography(it) }
    return { s ->
        val rx = s.stableXPx
        val ry = s.stableYPx
        if (inverse != null && rx != null && ry != null) applyHomography(inverse, rx, ry) else s.xPx to s.yPx
    }
}

private fun isInFrame(p: Pair<Double, Double>, width: Int, height: Int) =
    width <= 0 || height <= 0 || (p.first in 0.0..width.toDouble() && p.second in 0.0..height.toDouble())

/**
 * Where the bar is at [currentMs], in the shown frame, also between the reps and at the rack. While the plate is
 * LOST this is the last point that was really measured. Null before the first one and outside the frame (0 = no check).
 */
internal fun barPosition(samples: List<BarPathSample>, currentMs: Long, frameWidth: Int = 0, frameHeight: Int = 0): Pair<Double, Double>? {
    val current = sampleAt(samples, currentMs) ?: return null
    val last = samples.lastOrNull { it.timestampMs <= currentMs && !it.interpolated } ?: return null
    return shownIn(current)(last).takeIf { isInFrame(it, frameWidth, frameHeight) }
}

/**
 * The path drawn up to playback time [currentMs], mapped into the shown frame: reference points →
 * H⁻¹ of the current frame. Only segments inside a concentric or eccentric phase are returned. Falls
 * back to the raw positions when the samples carry no camera data.
 *
 * Only VALID points are drawn: the line breaks at LOST (interpolated) samples instead of joining
 * across them, and at points that fall outside the [frameWidth] × [frameHeight] frame (0 = no check).
 *
 * [info] = [segmentInfo] of the same [samples] in time order, so it isn't worked out again for every frame.
 */
internal fun overlaySegments(
    samples: List<BarPathSample>,
    reps: List<RepMetrics>,
    currentMs: Long,
    frameWidth: Int = 0,
    frameHeight: Int = 0,
    info: List<SegmentInfo?>? = null,
): List<PathSegment> {
    val current = sampleAt(samples, currentMs) ?: return emptyList()
    val shown = shownIn(current)
    fun inFrame(p: Pair<Double, Double>) = isInFrame(p, frameWidth, frameHeight)
    val visible = samples.filter { it.timestampMs <= currentMs }
    if (visible.size < 2) return emptyList()
    val segments = ArrayList<PathSegment>(visible.size)
    var previous: Pair<Double, Double>? = shown(visible[0]).takeIf { !visible[0].interpolated && inFrame(it) }
    for (i in 1 until visible.size) {
        val point = shown(visible[i]).takeIf { !visible[i].interpolated && inFrame(it) }
        val from = previous
        if (from != null && point != null) {
            val piece = if (info != null) info[i] else segmentInfoBetween(visible[i - 1], visible[i], reps)
            if (piece != null) {
                segments += PathSegment(from.first, from.second, point.first, point.second, piece.phase, piece.speedMs, piece.repPeakMs)
            }
        }
        previous = point
    }
    return segments
}

/** Speed / height at [tMs] from the rep series covering it, plus the latest rep that has something finished. As soon
 * as the next rep's lowering ends, the rep before it goes, so the numbers are never from two reps. */
internal fun readoutAt(tMs: Long, reps: List<RepMetrics>): LiveReadout {
    val inSeries = reps.firstOrNull { rep -> rep.series.isNotEmpty() && tMs in rep.series.first().tMs..rep.series.last().tMs }
    val point = inSeries?.series?.minByOrNull { abs(it.tMs - tMs) }
    fun isLowered(rep: RepMetrics) = rep.eccentricEndMs?.let { it <= tMs } == true
    val latest = reps.filter { it.concentricEndMs <= tMs || isLowered(it) }.maxByOrNull { it.liftOffMs }
    return LiveReadout(
        point?.velocityMs, point?.heightM?.times(100),
        finished = latest?.takeIf { it.concentricEndMs <= tMs }, lowered = latest?.takeIf(::isLowered)
    )
}

/** The numbers box goes on the left when the bar path is, on average, in the right half of the picture (also without a path). */
internal fun readoutOnLeft(samples: List<BarPathSample>, reps: List<RepMetrics>, videoWidthPx: Int): Boolean {
    val pathX = samples.filter { !it.interpolated && phaseAt(it.timestampMs, reps) != null }.map { it.xPx }
    return pathX.isEmpty() || pathX.average() >= videoWidthPx / 2.0
}

/** Where the reps sit on the scrub bar, 0–1 over [range] (ms). Reps outside it are left out. */
internal fun repMarks(reps: List<RepMetrics>, range: LongRange): List<ClosedFloatingPointRange<Float>> {
    val length = (range.last - range.first).toFloat()
    if (length <= 0f) return emptyList()
    return reps.map { repPlayRange(it) }.filter { it.last > range.first && it.first < range.last }.map {
        ((it.first - range.first) / length).coerceIn(0f, 1f)..((it.last - range.first) / length).coerceIn(0f, 1f)
    }
}

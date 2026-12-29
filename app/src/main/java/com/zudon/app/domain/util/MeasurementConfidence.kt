package com.zudon.app.domain.util

import com.zudon.app.domain.model.BarPathSample
import com.zudon.app.domain.model.RepMetrics
import kotlin.math.hypot

/** How much the numbers of one analysis can be trusted. */
enum class ConfidenceLevel { GREEN, AMBER, RED }

/** The level plus the three measurements it was decided from (stored with the analysis). */
data class MeasurementConfidence(
    val level: ConfidenceLevel,
    /** Largest shift of the frame centre among the accepted camera corrections, % of frame width. */
    val camShiftPct: Double,
    /** Share of frames with a rejected camera correction or a LOST track point (0..1). */
    val rejectedFrac: Double,
    /** Median background inliers per frame; 0 when no frame had any. */
    val medianInliers: Int,
    /** Camera angle to the plate (degrees); null = square on, or not known. */
    val tiltDeg: Double? = null,
    /** How the phone was held, measured while recording in the app (already corrected for); null = not known. */
    val phoneLean: PhoneTilt? = null,
    /** The ROM is far from what's known for this lift ([RomCheck]), so the numbers are only estimates. */
    val romFarOff: Boolean = false,
    /** The app wasn't sure about the plate (not completely in the picture, something in front of it), so the scale may be off. */
    val plateUnsure: Boolean = false,
    /** The plate's edge and the pattern around its centre gave different movements, so one of them was on something else. */
    val waysDiffer: Boolean = false,
    /** The scale comes from his arm and not from a plate: never better than an estimate. */
    val armIsRuler: Boolean = false,
) {
    fun withRomFarOff(): MeasurementConfidence =
        copy(level = if (level == ConfidenceLevel.GREEN) ConfidenceLevel.AMBER else level, romFarOff = true)
}

/** What kind of number a metric is — decides how the confidence level treats it. */
enum class MetricKind { PATH, HEIGHT, VELOCITY, POWER }

/** How one metric is shown: normally, with an "estimated" label, or hidden with a reason. */
sealed interface MetricDisplay {
    data class Shown(val estimated: Boolean) : MetricDisplay
    data class Hidden(val reason: String) : MetricDisplay
}

const val REASON_PHONE_MOVED = "The phone moved too much to measure this"
const val REASON_NEEDS_VELOCITY = "This needs velocity"
const val REASON_NEEDS_WEIGHT = "Add the weight to see this"

/** Measures [MeasurementConfidence] from the tracked samples, only between lift-off and the end of
 * the lowering of each rep. Pure — unit-tested. */
object MeasurementConfidenceCalculator {
    const val GREEN_MAX_SHIFT_PCT = 1.0
    const val AMBER_MAX_SHIFT_PCT = 8.0
    const val AMBER_MAX_REJECTED = 0.10
    const val AMBER_MIN_INLIERS = 60
    /** The two ways to follow the plate differ when they are this far apart in more than this share of the lift. */
    const val WAYS_APART_M = 0.03
    const val WAYS_APART_FRAMES = 0.05

    fun compute(
        samples: List<BarPathSample>,
        reps: List<RepMetrics>,
        frameWidthPx: Int,
        frameHeightPx: Int,
        metersPerPixel: Double? = null,
    ): MeasurementConfidence {
        val window = if (reps.isEmpty()) samples else samples.filter { s -> liftWindows(reps).any { s.timestampMs in it } }
        if (window.isEmpty() || frameWidthPx <= 0) return MeasurementConfidence(ConfidenceLevel.RED, 0.0, 1.0, 0)
        val cx = frameWidthPx / 2.0
        val cy = frameHeightPx / 2.0
        val shiftPx = window
            .filter { it.homographyAccepted != false }
            .mapNotNull { it.homography?.let { h -> centreShift(h, cx, cy) } }
            .maxOrNull() ?: 0.0
        val camShiftPct = 100.0 * shiftPx / frameWidthPx
        val rejectedFrac = window.count { it.homographyAccepted == false || it.interpolated }.toDouble() / window.size
        val medianInliers = median(window.mapNotNull { it.inliers })
        val tiltDeg = samples.firstOrNull()?.plateTilt?.angleDeg
        val plateUnsure = samples.firstOrNull()?.plateUnsure == true
        val measured = withTilt(level(camShiftPct, rejectedFrac, medianInliers), tiltDeg)
        val waysDiffer = metersPerPixel != null && waysDiffer(samples, window, metersPerPixel)
        val armIsRuler = samples.firstOrNull()?.ruler != null
        val level = if ((plateUnsure || waysDiffer || armIsRuler) && measured == ConfidenceLevel.GREEN) ConfidenceLevel.AMBER else measured
        return MeasurementConfidence(
            level, camShiftPct, rejectedFrac, medianInliers, tiltDeg, samples.firstOrNull()?.phoneLean, plateUnsure = plateUnsure,
            waysDiffer = waysDiffer, armIsRuler = armIsRuler
        )
    }

    /** Their usual distance over all [samples] doesn't count: the two needn't follow exactly the same point. */
    private fun waysDiffer(samples: List<BarPathSample>, window: List<BarPathSample>, metersPerPixel: Double): Boolean {
        fun distances(from: List<BarPathSample>) = from.filter { !it.interpolated }.mapNotNull { s ->
            val otherX = s.otherXPx
            val otherY = s.otherYPx
            if (otherX == null || otherY == null) null else otherX - s.xPx to otherY - s.yPx
        }
        val lift = distances(window).ifEmpty { return false }
        val all = distances(samples)
        val usualX = all.map { it.first }.sorted()[all.size / 2]
        val usualY = all.map { it.second }.sorted()[all.size / 2]
        val apart = lift.count { (x, y) -> hypot(x - usualX, y - usualY) * metersPerPixel > WAYS_APART_M }
        return apart > WAYS_APART_FRAMES * lift.size
    }

    fun level(camShiftPct: Double, rejectedFrac: Double, medianInliers: Int): ConfidenceLevel = when {
        camShiftPct < GREEN_MAX_SHIFT_PCT && rejectedFrac == 0.0 -> ConfidenceLevel.GREEN
        camShiftPct < AMBER_MAX_SHIFT_PCT && rejectedFrac < AMBER_MAX_REJECTED &&
            medianInliers >= AMBER_MIN_INLIERS -> ConfidenceLevel.AMBER
        else -> ConfidenceLevel.RED
    }

    /** A camera well off square makes a measured result an estimate; the angle alone never hides the numbers. */
    internal fun withTilt(level: ConfidenceLevel, tiltDeg: Double?): ConfidenceLevel =
        if (level == ConfidenceLevel.GREEN && isOffSquare(tiltDeg)) ConfidenceLevel.AMBER else level

    fun isOffSquare(tiltDeg: Double?): Boolean = tiltDeg != null && tiltDeg > PlateTiltCalculator.ESTIMATED_ABOVE_DEG

    /** Lift-off → end of the lowering (when the lowering comes after lift-off), else → concentric end. */
    internal fun liftWindows(reps: List<RepMetrics>): List<LongRange> = reps.map { r ->
        val start = r.eccentricStartMs
        val duration = r.eccentricDurationMs
        val loweringEnd = if (start != null && duration != null && start >= r.liftOffMs) start + duration else null
        r.liftOffMs..maxOf(r.concentricEndMs, loweringEnd ?: r.concentricEndMs)
    }

    /** How far the homography moves the frame centre (px). */
    internal fun centreShift(h: DoubleArray, cx: Double, cy: Double): Double {
        val w = h[6] * cx + h[7] * cy + h[8]
        if (w == 0.0) return 0.0
        val x = (h[0] * cx + h[1] * cy + h[2]) / w
        val y = (h[3] * cx + h[4] * cy + h[5]) / w
        return hypot(x - cx, y - cy)
    }

    private fun median(values: List<Int>): Int {
        if (values.isEmpty()) return 0
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2
    }
}

/** The per-metric rule: path always shown; height/velocity/power normal on GREEN, "estimated" on
 * AMBER, hidden on RED; power also needs the weight. */
fun metricDisplay(kind: MetricKind, level: ConfidenceLevel, hasWeight: Boolean = true): MetricDisplay = when {
    kind == MetricKind.PATH -> MetricDisplay.Shown(estimated = false)
    level == ConfidenceLevel.RED ->
        MetricDisplay.Hidden(if (kind == MetricKind.POWER) REASON_NEEDS_VELOCITY else REASON_PHONE_MOVED)
    kind == MetricKind.POWER && !hasWeight -> MetricDisplay.Hidden(REASON_NEEDS_WEIGHT)
    else -> MetricDisplay.Shown(estimated = level == ConfidenceLevel.AMBER)
}

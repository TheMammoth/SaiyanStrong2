package com.zudon.app.domain.model

/** One sample of a rep's stored time series: time, height above the rep's floor, vertical velocity
 * (up positive) and horizontal position relative to lift-off — metres, m/s, ms. */
data class SeriesPoint(val tMs: Long, val heightM: Double, val velocityMs: Double, val xM: Double)

/** A velocity reading, the bar height (above the rep's floor) where it happened, and when
 * ([tMs] video time; -1 when unknown). */
data class VelocityAtHeight(val velocityMs: Double, val heightCm: Double, val tMs: Long = -1)

/**
 * Per-rep metrics from the offline video pipeline (compensated track → metres → uniform grid →
 * Savitzky-Golay). Heights are relative to the rep's floor (the stationary bar before lift-off).
 *
 * @param stickingPoint slowest point between the first velocity peak and [concentricEndMs] after which the
 * bar clearly speeds up again; null when there is none. [secondPeak] = the fastest point after it.
 * @param driftMinCm/driftMaxCm horizontal position relative to lift-off during the concentric,
 * + = towards the right of the video frame.
 * @param eccentricDurationMs/peakEccentricVelocityMs the rep's lowering phase (before the lift for
 * squat/bench, after it for a deadlift); null when the clip doesn't contain it. Speed is positive.
 */
data class RepMetrics(
    val liftOffMs: Long,
    val concentricEndMs: Long,
    val romCm: Double,
    val fullLockoutCm: Double,
    val meanConcentricVelocityMs: Double,
    val peakVelocity: VelocityAtHeight,
    val stickingPoint: VelocityAtHeight?,
    val secondPeak: VelocityAtHeight?,
    val driftMinCm: Double,
    val driftMaxCm: Double,
    val eccentricDurationMs: Long?,
    val peakEccentricVelocityMs: Double?,
    val series: List<SeriesPoint>,
    /** Video time the lowering phase starts (ends at + [eccentricDurationMs]); null with it. */
    val eccentricStartMs: Long? = null,
) {
    /** Video time the lowering phase ends; null without one. */
    val eccentricEndMs: Long?
        get() = if (eccentricStartMs != null && eccentricDurationMs != null) eccentricStartMs + eccentricDurationMs else null
}

/** "towards the body" / "away from the body" for a horizontal drift of [dxCm] (+ = right of the
 * frame), given which way the lifter faces in the video. The bar sits in front of the lifter, so
 * moving the way they face is away from the body. */
fun driftDirection(dxCm: Double, lifterFacesRight: Boolean): String =
    if ((dxCm > 0) == lifterFacesRight) "away from the body" else "towards the body"

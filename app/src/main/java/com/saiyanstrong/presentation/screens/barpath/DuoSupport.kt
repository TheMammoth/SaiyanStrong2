package com.saiyanstrong.presentation.screens.barpath

import com.saiyanstrong.domain.model.BarPathSample
import com.saiyanstrong.domain.model.RepMetrics
import com.saiyanstrong.domain.util.ConfidenceLevel
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

/** One side of a Duo comparison: a playable clip with its track and recomputed reps. */
data class DuoClip(
    val label: String,
    val videoPath: String,
    /** Original-video time (ms) of the clip file's t = 0. */
    val timeOffsetMs: Long,
    val widthPx: Int,
    val heightPx: Int,
    val samples: List<BarPathSample>,
    val reps: List<RepMetrics>,
    val metersPerPixel: Double,
    val level: ConfidenceLevel,
)

/** Shown before lift-off on the shared Duo timeline (ms). */
internal const val DUO_BEFORE_MS = 800L
/** Shown after the later clip's rep ends (ms). */
internal const val DUO_AFTER_MS = 300L

/** End of [rep] relative to its lift-off: the lowering's end when it comes after the lift (deadlift),
 * else the concentric end. */
internal fun repEndRelMs(rep: RepMetrics): Long {
    val ecc = rep.eccentricStartMs
    val dur = rep.eccentricDurationMs
    val end = if (ecc != null && dur != null && ecc >= rep.liftOffMs) max(rep.concentricEndMs, ecc + dur) else rep.concentricEndMs
    return end - rep.liftOffMs
}

/** The shared timeline (ms relative to lift-off) both clips play over. */
internal fun duoWindow(a: RepMetrics, b: RepMetrics): LongRange =
    -DUO_BEFORE_MS..(max(repEndRelMs(a), repEndRelMs(b)) + DUO_AFTER_MS)

/** Original-video time of [rep]'s clip at shared time [relMs] (both clips aligned on lift-off — for
 * bench that's the bottom, where the bar touches the chest). */
internal fun clipTimeAt(relMs: Long, rep: RepMetrics): Long = rep.liftOffMs + relMs

/** A ghost-path point in clip A's reference-frame px at shared time [relMs]. */
data class GhostPoint(val relMs: Long, val x: Double, val y: Double, val valid: Boolean)

private fun refPos(s: BarPathSample): Pair<Double, Double> = (s.stableXPx ?: s.xPx) to (s.stableYPx ?: s.yPx)

/**
 * Clip B's path from its lift-off to [endRelMs] after it, moved so B's lift-off point lands on
 * [anchorA] (clip A's lift-off point, A's reference px) and converted with each clip's own scale:
 * B px → metres (× [mPerPxB]) → A px (÷ [mPerPxA]).
 */
internal fun ghostPath(
    samplesB: List<BarPathSample>,
    repB: RepMetrics,
    endRelMs: Long,
    mPerPxB: Double,
    anchorA: Pair<Double, Double>,
    mPerPxA: Double,
): List<GhostPoint> {
    if (mPerPxA <= 0.0 || mPerPxB <= 0.0) return emptyList()
    val anchorB = sampleAt(samplesB, repB.liftOffMs)?.let(::refPos) ?: return emptyList()
    val ratio = mPerPxB / mPerPxA
    return samplesB.filter { it.timestampMs - repB.liftOffMs in 0L..endRelMs }.map { s ->
        val (x, y) = refPos(s)
        GhostPoint(
            relMs = s.timestampMs - repB.liftOffMs,
            x = anchorA.first + (x - anchorB.first) * ratio,
            y = anchorA.second + (y - anchorB.second) * ratio,
            valid = !s.interpolated
        )
    }
}

/** Clip A's lift-off point in its reference px (the ghost path's anchor). */
internal fun liftOffAnchor(samples: List<BarPathSample>, rep: RepMetrics): Pair<Double, Double>? =
    sampleAt(samples, rep.liftOffMs)?.let(::refPos)

/** Velocity against bar height over the lift (lift-off → concentric end): (height cm, m/s). */
internal fun velocityHeightSeries(rep: RepMetrics): List<Pair<Double, Double>> =
    rep.series.filter { it.tMs in rep.liftOffMs..rep.concentricEndMs }.map { it.heightM * 100 to it.velocityMs }

/** One row of the Duo difference table: label, A, B and B − A as text. */
data class DuoDeltaRow(val label: String, val a: String, val b: String, val delta: String)

/** "+0.04 m/s" / "−3 cm" (true minus sign); "±0" when it rounds to zero. */
internal fun formatSigned(value: Double, decimals: Int, unit: String): String {
    val text = String.format(Locale.US, "%.${decimals}f", abs(value))
    val zero = text.trim('0', '.').isEmpty()
    val sign = when {
        zero -> "±"
        value > 0 -> "+"
        else -> "−"
    }
    return "$sign$text $unit"
}

private fun fmt(value: Double, decimals: Int, unit: String) = String.format(Locale.US, "%.${decimals}f", value) + " $unit"

/** Largest horizontal distance from the lift-off position during the lift (cm). */
internal fun maxDriftCm(rep: RepMetrics): Double = max(abs(rep.driftMinCm), abs(rep.driftMaxCm))

/**
 * The difference table B − A: mean velocity, peak velocity, ROM, sticking point height, drift,
 * concentric time. Speed/height rows show "—" when either clip is RED (phone moved too much).
 */
internal fun duoDeltas(a: RepMetrics, b: RepMetrics, levelA: ConfidenceLevel, levelB: ConfidenceLevel): List<DuoDeltaRow> {
    val measured = levelA != ConfidenceLevel.RED && levelB != ConfidenceLevel.RED
    fun row(label: String, va: Double?, vb: Double?, decimals: Int, unit: String, needsMeasure: Boolean = true): DuoDeltaRow {
        if (needsMeasure && !measured) return DuoDeltaRow(label, "—", "—", "—")
        return DuoDeltaRow(
            label,
            va?.let { fmt(it, decimals, unit) } ?: "—",
            vb?.let { fmt(it, decimals, unit) } ?: "—",
            if (va != null && vb != null) formatSigned(vb - va, decimals, unit) else "—"
        )
    }
    return listOf(
        row("Mean velocity", a.meanConcentricVelocityMs, b.meanConcentricVelocityMs, 2, "m/s"),
        row("Peak velocity (approx.)", a.peakVelocity.velocityMs, b.peakVelocity.velocityMs, 2, "m/s"),
        row("ROM", a.romCm, b.romCm, 0, "cm"),
        row("Sticking point", a.stickingPoint?.heightCm, b.stickingPoint?.heightCm, 0, "cm"),
        row("Drift", maxDriftCm(a), maxDriftCm(b), 1, "cm"),
        row(
            "Concentric time", (a.concentricEndMs - a.liftOffMs) / 1000.0, (b.concentricEndMs - b.liftOffMs) / 1000.0, 2, "s",
            needsMeasure = false
        ),
    )
}

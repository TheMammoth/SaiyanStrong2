package com.saiyanstrong.presentation.screens.barpath

import com.saiyanstrong.domain.model.BarPathSample
import com.saiyanstrong.domain.model.RepMetrics
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.util.WeightFormatter

/** "Deadlift · Set 2/4 · Work · 250 kg × 1" — the result video's bottom-left label. No weight → no "kg × reps". */
internal fun resultLabel(lift: String, setNumber: Int, setCount: Int, setType: SetType, weightKg: Double, reps: Int): String {
    val parts = mutableListOf(lift, "Set ${setNumber.coerceAtLeast(1)}/${setCount.coerceAtLeast(setNumber).coerceAtLeast(1)}", setType.label)
    if (weightKg > 0.0 && reps > 0) parts += "${WeightFormatter.format(weightKg)} × $reps"
    return parts.joinToString(" · ")
}

/** "Play only this rep": the lift and its lowering, whichever comes first (ms). */
internal fun repPlayRange(rep: RepMetrics): LongRange {
    val start = minOf(rep.liftOffMs, rep.eccentricStartMs ?: rep.liftOffMs)
    return start..maxOf(rep.liftOffMs, rep.concentricEndMs, rep.eccentricEndMs ?: rep.concentricEndMs)
}

/** How long the rep's lowering took ("1.2 s"); null without one. */
internal fun loweringTime(rep: RepMetrics): String? = rep.eccentricDurationMs?.let { "%.1f s".format(it / 1000.0) }

/** 0.25× → 0.5× → 1× → 1.5× → 2× → 0.25×. */
internal fun nextPlaybackSpeed(current: Float): Float = when {
    current < 0.5f -> 0.5f
    current < 1f -> 1f
    current < 1.5f -> 1.5f
    current < 2f -> 2f
    else -> 0.25f
}

/** Median gap between tracked frames (ms) — one "frame step"; 33 ms when unknown. */
internal fun frameIntervalMs(samples: List<BarPathSample>): Long {
    val gaps = samples.zipWithNext { a, b -> b.timestampMs - a.timestampMs }.filter { it > 0 }.sorted()
    return if (gaps.isEmpty()) 33L else gaps[gaps.size / 2].coerceIn(4L, 200L)
}

/** "Speed loss 18%" (+ " · est." on AMBER); null for one rep or a RED (path only) result. */
internal fun speedLossLabel(loss: Double?, level: com.saiyanstrong.domain.util.ConfidenceLevel): String? {
    if (loss == null || level == com.saiyanstrong.domain.util.ConfidenceLevel.RED) return null
    val text = "Speed loss %.0f%%".format(java.util.Locale.US, loss * 100)
    return if (level == com.saiyanstrong.domain.util.ConfidenceLevel.AMBER) "$text · est." else text
}

/** Distance of the label and the numbers box from the edge of the picture (dp). */
internal const val OVERLAY_INSET_DP = 8f

/** The corner of the screen taken by the close button (dp). */
internal const val CLOSE_CORNER_DP = 56f

/** Where the label and the numbers box go. [labelIndent] and [labelMinHeight] keep them clear of the close button. */
internal data class OverlayPlace(val left: Float, val top: Float, val width: Float, val labelIndent: Float, val labelMinHeight: Float)

/** Inside the [picture], not in the black border next to it. All in one unit (dp or px); [closeCorner] 0 = no close button. */
internal fun pictureOverlayPlace(picture: FittedRect, inset: Float = OVERLAY_INSET_DP, closeCorner: Float = CLOSE_CORNER_DP): OverlayPlace {
    val left = picture.left + inset
    val top = picture.top + inset
    val underClose = left < closeCorner && top < closeCorner
    return OverlayPlace(
        left, top, (picture.width - 2 * inset).coerceAtLeast(0f),
        labelIndent = if (underClose) closeCorner - left else 0f,
        labelMinHeight = if (underClose) closeCorner - inset - top else 0f
    )
}

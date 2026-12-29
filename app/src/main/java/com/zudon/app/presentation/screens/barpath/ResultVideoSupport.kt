package com.zudon.app.presentation.screens.barpath

import com.zudon.app.domain.model.BarPathSample
import com.zudon.app.domain.model.RepMetrics
import com.zudon.app.domain.util.SetPlace
import com.zudon.app.util.WeightFormatter

/** "Deadlift · Set 2/4 · Work · 250 kg × 1" — the result video's bottom-left label. No weight → no "kg × reps".
 * A warm-up says it once: "Deadlift · Warm-up 1/3 · 60 kg × 5". */
internal fun resultLabel(lift: String, place: SetPlace, weightKg: Double, reps: Int): String {
    val number = place.number
    val parts = mutableListOf(lift, "${number.name}/${number.total}")
    if (!number.isWarmup) parts += place.type.label
    if (weightKg > 0.0 && reps > 0) parts += "${WeightFormatter.format(weightKg)} × $reps"
    return parts.joinToString(" · ")
}

/** "Play only this rep": the lift and its lowering, whichever comes first (ms). */
internal fun repPlayRange(rep: RepMetrics): LongRange {
    val start = minOf(rep.liftOffMs, rep.eccentricStartMs ?: rep.liftOffMs)
    return start..maxOf(rep.liftOffMs, rep.concentricEndMs, rep.eccentricEndMs ?: rep.concentricEndMs)
}

/** The time of a lowering, as in Details: "1.24 s". */
internal fun loweringTime(ms: Long): String = "%.2f s".format(ms / 1000.0)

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

package com.zudon.app.domain.util

import com.zudon.app.domain.model.VideoAnalysisSummary
import kotlin.math.abs

/** The average power of a set, from its video (the fastest rep). */
data class SetPower(val watts: Double, val estimated: Boolean)

const val REASON_LEVEL_UNKNOWN = "Not known how good this video was"
const val REASON_WEIGHT_CHANGED = "The weight was changed after the video"

/** Weights are shown with one decimal, and an edited set is saved as shown. */
private const val SAME_SHOWN_WEIGHT_KG = 0.051

/** Is power that was worked out with [videoKg] still right for a set of [setKg]? */
fun isPowerWeight(videoKg: Double, setKg: Double): Boolean = abs(videoKg - setKg) < SAME_SHOWN_WEIGHT_KG

/** The rule for the power of a saved [video] at a set of [setKg]: the same as for speed, and only while the weight is the video's. */
fun powerDisplay(video: VideoAnalysisSummary?, setKg: Double): MetricDisplay {
    val level = video?.confidence ?: return MetricDisplay.Hidden(REASON_LEVEL_UNKNOWN)
    val videoKg = video.massKg ?: 0.0
    // Power without a logged weight: a pull-up or a dip logged with 0 kg, only his own body.
    val hasWeight = videoKg > 0.0 || video.massKg != null && (video.meanPowerWatts ?: 0.0) > 0.0
    if (hasWeight && !isPowerWeight(videoKg, setKg)) return MetricDisplay.Hidden(REASON_WEIGHT_CHANGED)
    return metricDisplay(MetricKind.POWER, level, hasWeight = hasWeight)
}

/** null = the set shows no power. */
fun powerOf(video: VideoAnalysisSummary?, setKg: Double): SetPower? {
    val watts = video?.meanPowerWatts?.takeIf { it > 0.0 } ?: return null
    return (powerDisplay(video, setKg) as? MetricDisplay.Shown)?.let { SetPower(watts, it.estimated) }
}

/** The set with the most power; an estimated one counts too. */
fun <T> Iterable<T>.strongest(power: (T) -> SetPower?): Pair<T, SetPower>? =
    mapNotNull { item -> power(item)?.let { item to it } }.maxByOrNull { it.second.watts }

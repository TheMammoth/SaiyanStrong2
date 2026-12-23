package com.saiyanstrong.presentation.screens.workout

import com.saiyanstrong.domain.model.TargetLoad
import com.saiyanstrong.domain.model.TemplateSet
import com.saiyanstrong.domain.util.TargetWeightCalculator
import com.saiyanstrong.util.WeightFormatter

/**
 * A not-yet-logged row that comes from a template. [key] stays the same while other rows are logged or removed.
 * [weightKg] = the weight the row starts with, [maxKg] = the max it was worked out from.
 */
data class PlannedSet(val key: Int, val target: TemplateSet, val weightKg: Double? = null, val maxKg: Double? = null) {
    /** The plan gives a weight, but what it's a share of isn't known: the kg cell starts empty. */
    val isWeightMissing: Boolean get() = weightKg == null && target.loadMode != TargetLoad.NONE
}

internal fun planSets(targets: List<TemplateSet>, maxKg: Double?, stepKg: Double): List<PlannedSet> {
    val weights = TargetWeightCalculator.weightsKg(targets, maxKg, stepKg)
    return targets.mapIndexed { i, target -> PlannedSet(i, target, weights[i], maxKg) }
}

/** The rows still to do after a top set was lifted with [topSetKg]: "% of top set" follows the real weight. */
internal fun List<PlannedSet>.afterTopSet(topSetKg: Double, stepKg: Double): List<PlannedSet> = map {
    if (it.target.loadMode != TargetLoad.TOP_SET_PERCENT) it
    else it.copy(weightKg = TargetWeightCalculator.weightKg(it.target, it.maxKg, topSetKg, stepKg))
}

/** "5 × 100 kg", "8–12 @ RPE 8", "5+ × 80%", "10 reps". */
internal fun TemplateSet.summary(): String {
    val reps = when {
        isAmrap -> "$repsMin+"
        repsMax > repsMin -> "$repsMin–$repsMax"
        else -> "$repsMin"
    }
    val load = when (loadMode) {
        TargetLoad.NONE -> null
        TargetLoad.KG -> targetKg?.takeIf { it > 0 }?.let { "× ${WeightFormatter.format(it)}" }
        TargetLoad.PERCENT -> targetPercent?.let { "× ${it.fmtKg()}%" }
        TargetLoad.RPE -> targetRpe?.let { "@ RPE ${it.toDouble().fmtKg()}" }
        TargetLoad.TOP_SET_PERCENT -> targetPercent?.let { "× ${it.fmtKg()}% of top set" }
    }
    return if (load == null) "$reps reps" else "$reps $load"
}

/** The grey line under a planned row: the plan, and where its kg comes from. */
internal fun PlannedSet.targetLabel(): String {
    val source = when (target.loadMode) {
        TargetLoad.NONE, TargetLoad.KG -> null
        TargetLoad.PERCENT -> maxKg?.let { "max ${WeightFormatter.format(it)}" } ?: "no max yet"
        TargetLoad.RPE -> weightKg?.let { "≈ ${WeightFormatter.format(it)}" } ?: "no max yet"
        TargetLoad.TOP_SET_PERCENT -> if (weightKg == null) "log the top set first" else null
    }
    return "Target: ${target.summary()}" + source?.let { " · $it" }.orEmpty()
}

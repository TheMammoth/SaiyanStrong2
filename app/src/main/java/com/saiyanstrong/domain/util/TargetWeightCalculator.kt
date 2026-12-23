package com.saiyanstrong.domain.util

import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.model.TargetLoad
import com.saiyanstrong.domain.model.TemplateSet
import kotlin.math.roundToInt

/** Turns a planned set's load into kg. Pure. */
object TargetWeightCalculator {

    /** null = no weight in the plan, or the max / top set it needs isn't known. A kg target is used as it is. */
    fun weightKg(set: TemplateSet, maxKg: Double?, topSetKg: Double?, stepKg: Double): Double? {
        val kg = when (set.loadMode) {
            TargetLoad.NONE -> null
            TargetLoad.KG -> return set.targetKg
            TargetLoad.PERCENT -> set.targetPercent?.let { percent -> maxKg?.let { it * percent / 100 } }
            // A range is planned for its lowest rep count.
            TargetLoad.RPE -> set.targetRpe?.let { rpe -> maxKg?.let { it * RpeChart.percentOf1Rm(set.repsMin, rpe) } }
            TargetLoad.TOP_SET_PERCENT -> set.targetPercent?.let { percent -> topSetKg?.let { it * percent / 100 } }
        }
        return kg?.let { (it / stepKg).roundToInt() * stepKg }
    }

    /** One weight per set of an exercise; "% of top set" uses its first set marked as top set. */
    fun weightsKg(sets: List<TemplateSet>, maxKg: Double?, stepKg: Double): List<Double?> {
        val topSetKg = sets.firstOrNull { it.setType == SetType.TOP_SET }?.let { weightKg(it, maxKg, null, stepKg) }
        return sets.map { weightKg(it, maxKg, topSetKg, stepKg) }
    }
}

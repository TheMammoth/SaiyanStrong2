package com.saiyanstrong.presentation.screens.workout

import com.saiyanstrong.domain.model.TargetLoad
import com.saiyanstrong.domain.model.TemplateSet
import com.saiyanstrong.util.WeightFormatter

/** A not-yet-logged row that comes from a template. [key] stays the same while other rows are logged or removed. */
data class PlannedSet(val key: Int, val target: TemplateSet)

/** The weight the row starts with; null = no weight in the plan. */
internal fun TemplateSet.startWeightKg(): Double? = targetKg.takeIf { loadMode == TargetLoad.KG }

/** The grey line under a planned row: "Target: 5 × 100 kg", "Target: 8–12 @ RPE 8". */
internal fun TemplateSet.targetLabel(): String {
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
    return "Target: " + (if (load == null) "$reps reps" else "$reps $load")
}

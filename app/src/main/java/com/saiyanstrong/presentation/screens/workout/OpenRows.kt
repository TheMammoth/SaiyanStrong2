package com.saiyanstrong.presentation.screens.workout

import com.saiyanstrong.domain.model.OpenRow
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.model.TargetLoad
import com.saiyanstrong.domain.model.TemplateSet
import com.saiyanstrong.domain.util.TargetWeightCalculator
import com.saiyanstrong.presentation.components.toNumberOrNull
import com.saiyanstrong.util.WeightFormatter

internal fun rowKey(number: Int): String = "row $number"

internal fun planRows(targets: List<TemplateSet>, maxKg: Double?, stepKg: Double): List<OpenRow> {
    val weights = TargetWeightCalculator.weightsKg(targets, maxKg, stepKg)
    return targets.mapIndexed { i, target -> OpenRow(rowKey(i), target.setType, target, weights[i], maxKg = maxKg, restSec = target.restSec) }
}

/** The rows still to do after a top set was lifted with [topSetKg]: "% of top set" follows the real weight. */
internal fun List<OpenRow>.afterTopSet(topSetKg: Double?, stepKg: Double): List<OpenRow> = map { row ->
    val target = row.target?.takeIf { it.loadMode == TargetLoad.TOP_SET_PERCENT } ?: return@map row
    row.copy(weightKg = TargetWeightCalculator.weightKg(target, row.maxKg, topSetKg, stepKg))
}

/** No top set is ticked any more: "% of top set" is again worked out from the top set as [targets] plans it. */
internal fun List<OpenRow>.asPlanned(targets: List<TemplateSet>, stepKg: Double): List<OpenRow> {
    val topSet = targets.firstOrNull { it.setType == SetType.TOP_SET }
    val maxKg = firstNotNullOfOrNull { it.maxKg }
    return afterTopSet(topSet?.let { TargetWeightCalculator.weightKg(it, maxKg, null, stepKg) }, stepKg)
}

/** The kg as a cell shows it, but with all its digits: 101.25 stays 101.25. */
internal fun Double.kgText(): String = fmtKg().takeIf { it.toNumberOrNull() == this } ?: toString()

private val TemplateSet.repsText: String
    get() = when {
        isAmrap -> "$repsMin+"
        repsMax > repsMin -> "$repsMin–$repsMax"
        else -> "$repsMin"
    }

/** All planned sets without the warm-ups in one line: "3 × 5 at RPE 8", "1 × 3 at 90%, 3 × 5 at 80% of top set"; null = nothing planned. */
internal fun List<TemplateSet>.targetLine(): String? {
    val groups = mutableListOf<Pair<String, Int>>()
    filter { it.setType != SetType.WARMUP }.forEach { set ->
        val load = when (set.loadMode) {
            TargetLoad.NONE -> null
            TargetLoad.KG -> set.targetKg?.takeIf { it > 0 }?.let { WeightFormatter.format(it) }
            TargetLoad.PERCENT -> set.targetPercent?.let { "${it.fmtKg()}%" }
            TargetLoad.RPE -> set.targetRpe?.let { "RPE ${it.toDouble().fmtKg()}" }
            TargetLoad.TOP_SET_PERCENT -> set.targetPercent?.let { "${it.fmtKg()}% of top set" }
        }
        val text = set.repsText + load?.let { " at $it" }.orEmpty()
        val last = groups.lastOrNull()
        if (last?.first == text) groups[groups.lastIndex] = text to last.second + 1 else groups += text to 1
    }
    return groups.joinToString(", ") { (text, count) -> "$count × $text" }.ifEmpty { null }
}

/** "5 × 100 kg", "8–12 @ RPE 8", "5+ × 80%", "10 reps". */
internal fun TemplateSet.summary(): String {
    val reps = repsText
    val load = when (loadMode) {
        TargetLoad.NONE -> null
        TargetLoad.KG -> targetKg?.takeIf { it > 0 }?.let { "× ${WeightFormatter.format(it)}" }
        TargetLoad.PERCENT -> targetPercent?.let { "× ${it.fmtKg()}%" }
        TargetLoad.RPE -> targetRpe?.let { "@ RPE ${it.toDouble().fmtKg()}" }
        TargetLoad.TOP_SET_PERCENT -> targetPercent?.let { "× ${it.fmtKg()}% of top set" }
    }
    return if (load == null) "$reps reps" else "$reps $load"
}

/** The grey line under a row of a template: the plan, and where its kg comes from. */
internal fun OpenRow.targetLabel(): String? {
    if (target == null) return null
    val source = when (target.loadMode) {
        TargetLoad.NONE, TargetLoad.KG -> null
        TargetLoad.PERCENT -> maxKg?.let { "max ${WeightFormatter.format(it)}" } ?: "no max yet"
        TargetLoad.RPE -> weightKg?.let { "≈ ${WeightFormatter.format(it)}" } ?: "no max yet"
        TargetLoad.TOP_SET_PERCENT -> if (weightKg == null) "log the top set first" else null
    }
    return "Target: ${target.summary()}" + source?.let { " · $it" }.orEmpty()
}

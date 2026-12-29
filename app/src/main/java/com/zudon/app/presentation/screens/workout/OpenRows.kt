package com.zudon.app.presentation.screens.workout

import com.zudon.app.domain.model.LiftStyle
import com.zudon.app.domain.model.OpenRow
import com.zudon.app.domain.model.SetLog
import com.zudon.app.domain.model.SetType
import com.zudon.app.domain.model.TargetLoad
import com.zudon.app.domain.model.TemplateSet
import com.zudon.app.domain.util.SetNumber
import com.zudon.app.domain.util.TargetWeightCalculator
import com.zudon.app.presentation.components.toNumberOrNull
import com.zudon.app.util.WeightFormatter
import kotlin.math.abs
import kotlin.math.roundToLong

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
internal fun Double.kgText(): String {
    val short = fmtKg()
    val shown = short.toNumberOrNull()
    return if (shown != null && abs(shown - this) < 0.001) short else "${(this * 1_000).roundToLong() / 1_000.0}"
}

/**
 * Last time's set for each set of today, by their [types]: warm-ups go with warm-ups and the other sets with the other sets, both in
 * order. If last time had no warm-up marked, by number.
 */
internal fun matchPrevious(types: List<SetType>, previousSets: List<SetLog>): List<SetLog?> {
    if (previousSets.none { it.setType == SetType.WARMUP }) return types.indices.map { previousSets.getOrNull(it) }
    val (warmUps, others) = previousSets.partition { it.setType == SetType.WARMUP }.let { (a, b) -> a.iterator() to b.iterator() }
    return types.map { type -> (if (type == SetType.WARMUP) warmUps else others).let { if (it.hasNext()) it.next() else null } }
}

/** What a row that isn't ticked shows before anything is typed in it; [kg] null = the cell is empty. */
internal data class RowStart(val kg: Double?, val reps: Int)

/** From the plan or the set ticked above, else last time's numbers for this set, else the last set. */
internal fun OpenRow.startFrom(previousSet: SetLog?, lastSet: SetLog?): RowStart = RowStart(
    kg = if (isWeightMissing) null else weightKg ?: previousSet?.weightKg ?: lastSet?.weightKg ?: 60.0,
    reps = target?.repsMin ?: reps ?: previousSet?.reps ?: lastSet?.reps ?: 5
)

/** The same for all [rows] of an exercise, below its ticked [sets]. */
internal fun rowStarts(sets: List<SetLog>, rows: List<OpenRow>, previousSets: List<SetLog>): List<RowStart> {
    val previous = matchPrevious(sets.map { it.setType } + rows.map { it.setType }, previousSets).drop(sets.size)
    return rows.mapIndexed { i, row -> row.startFrom(previous[i], sets.lastOrNull()) }
}

/**
 * What is set in a row while its chips are hidden: "RPE 8 · Top set"; null = nothing. The letter in front of the row already shows most
 * set types and "to failure", so they don't get a line of their own. [power] = the horsepower from the video,
 * [hasClip] = a video that isn't analysed yet.
 */
internal fun rowSummary(rpe: Float?, setType: SetType, isFailure: Boolean, styleName: String?, hasVideo: Boolean, power: String? = null, hasClip: Boolean = false): String? {
    val more = listOfNotNull(styleName, if (hasClip) "Video to analyse" else "Video".takeIf { hasVideo }, power)
    val hasLetter = !isFailure && setTypeLetter(setType) != null
    val type = setType.label.takeIf { setType != SetType.WORK && (rpe != null || more.isNotEmpty() || !hasLetter) }
    return (listOfNotNull(rpe?.let(::rpeText), type) + more).joinToString(" · ").ifEmpty { null }
}

internal fun rpeText(rpe: Float): String = "RPE ${rpe.toDouble().fmtKg()}"

/** In front of a row: F = to failure, the letter of the type, else the [number]. */
internal fun rowLabel(number: SetNumber, type: SetType, isFailure: Boolean): String = if (isFailure) "F" else setTypeLetter(type) ?: "${number.number}"

/** Shown in place of the set's number; null = the number. The set still counts. */
internal fun setTypeLetter(type: SetType): String? = when (type) {
    SetType.WARMUP -> "W"
    SetType.TOP_SET -> "T"
    SetType.DROP -> "D"
    SetType.WORK, SetType.BACKOFF -> null
}

/** The name of a style that was picked by hand; null = it's the one that goes with [reps], or the lift has no styles. */
internal fun handPickedStyle(styles: List<LiftStyle>, styleId: Long?, reps: Int): String? =
    if (styles.isEmpty() || styleId == LiftStyle.forReps(styles, reps)?.id) null
    else styles.firstOrNull { it.id == styleId }?.name ?: "No style"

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

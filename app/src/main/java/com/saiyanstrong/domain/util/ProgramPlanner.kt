package com.saiyanstrong.domain.util

import com.saiyanstrong.domain.model.ProgramPosition
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.model.TargetLoad
import com.saiyanstrong.domain.model.TemplateExercise
import com.saiyanstrong.domain.model.TemplateSet
import com.saiyanstrong.domain.model.WeekChange

/** The order of a program's days, and "copy week and change". Pure. */
object ProgramPlanner {

    /** null after the last day. */
    fun next(position: ProgramPosition, weeks: Int, daysPerWeek: Int): ProgramPosition? = when {
        position.day < daysPerWeek -> position.copy(day = position.day + 1)
        position.week < weeks -> ProgramPosition(position.week + 1, 1)
        else -> null
    }

    /** null before the first day. */
    fun previous(position: ProgramPosition, daysPerWeek: Int): ProgramPosition? = when {
        position.day > 1 -> position.copy(day = position.day - 1)
        position.week > 1 -> ProgramPosition(position.week - 1, daysPerWeek)
        else -> null
    }

    /** The same place, or the nearest one left after the program got shorter. */
    fun clamp(position: ProgramPosition, weeks: Int, daysPerWeek: Int): ProgramPosition =
        ProgramPosition(position.week.coerceIn(1, weeks), position.day.coerceIn(1, daysPerWeek))

    fun change(exercises: List<TemplateExercise>, change: WeekChange): List<TemplateExercise> =
        exercises.map { it.copy(sets = changeSetCount(it.sets, change.sets).map { set -> changeLoad(set, change) }) }

    /** Warm-ups stay as they are; "% of top set" follows its top set by itself. */
    private fun changeLoad(set: TemplateSet, change: WeekChange): TemplateSet = when {
        set.setType == SetType.WARMUP -> set
        set.loadMode == TargetLoad.KG -> set.copy(targetKg = set.targetKg?.let { (it + change.kg).coerceAtLeast(0.0) })
        set.loadMode == TargetLoad.PERCENT -> set.copy(targetPercent = set.targetPercent?.let { (it + change.percentPoints).coerceAtLeast(1.0) })
        set.loadMode == TargetLoad.RPE -> set.copy(targetRpe = set.targetRpe?.let { (it + change.rpe).coerceIn(MIN_RPE, MAX_RPE) })
        else -> set
    }

    /** Repeats or drops the last work or back-off set; one always stays. */
    private fun changeSetCount(sets: List<TemplateSet>, by: Int): List<TemplateSet> {
        val result = sets.toMutableList()
        repeat(kotlin.math.abs(by)) {
            val last = result.indexOfLast { it.setType in COUNTED }
            when {
                last < 0 -> return result
                by > 0 -> result.add(last + 1, result[last])
                result.count { it.setType in COUNTED } > 1 -> result.removeAt(last)
            }
        }
        return result
    }

    private val COUNTED = setOf(SetType.WORK, SetType.BACKOFF)
    /** The range of [RpeChart]. */
    private const val MIN_RPE = 6f
    private const val MAX_RPE = 10f
}

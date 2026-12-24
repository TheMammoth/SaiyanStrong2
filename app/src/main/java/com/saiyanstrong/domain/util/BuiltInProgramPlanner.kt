package com.saiyanstrong.domain.util

import com.saiyanstrong.domain.model.BuiltInExercise
import com.saiyanstrong.domain.model.BuiltInProgram
import com.saiyanstrong.domain.model.BuiltInSets
import com.saiyanstrong.domain.model.PlannedDay
import com.saiyanstrong.domain.model.ProgramPosition
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.model.TargetLoad
import com.saiyanstrong.domain.model.TemplateExercise
import com.saiyanstrong.domain.model.TemplateSet

/** Writes a library program out as days with planned sets. Pure. */
object BuiltInProgramPlanner {

    /** [startKg] = exercise id → the user's kg; [names] = exercise id → name. */
    fun days(program: BuiltInProgram, startKg: Map<Int, Double>, names: Map<Int, String>): List<PlannedDay> = program.days
        .flatMap { day ->
            val exercises = day.exercises.map { toTemplateExercise(it, startKg[it.id], names[it.id].orEmpty()) }
            day.weeks.map { week -> PlannedDay(ProgramPosition(week, day.day), day.name, exercises) }
        }
        .sortedWith(compareBy({ it.position.week }, { it.position.day }))

    private fun toTemplateExercise(exercise: BuiltInExercise, startKg: Double?, name: String) = TemplateExercise(
        exerciseId = exercise.id, name = name, note = exercise.note,
        sets = exercise.sets.flatMap { sets -> List(sets.count) { toTemplateSet(sets, startKg) } },
        progressionKg = exercise.addKg
    )

    private fun toTemplateSet(sets: BuiltInSets, startKg: Double?): TemplateSet {
        val set = TemplateSet(SetType.fromName(sets.type), sets.reps, sets.repsMax ?: sets.reps)
        return when {
            sets.startKg && startKg != null -> set.copy(loadMode = TargetLoad.KG, targetKg = startKg)
            sets.percent != null -> set.copy(loadMode = TargetLoad.PERCENT, targetPercent = sets.percent)
            sets.topSetPercent != null -> set.copy(loadMode = TargetLoad.TOP_SET_PERCENT, targetPercent = sets.topSetPercent)
            sets.rpe != null -> set.copy(loadMode = TargetLoad.RPE, targetRpe = sets.rpe.toFloat())
            else -> set
        }
    }
}

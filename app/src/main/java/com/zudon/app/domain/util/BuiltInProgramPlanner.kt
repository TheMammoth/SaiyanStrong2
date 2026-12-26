package com.zudon.app.domain.util

import com.zudon.app.domain.model.BuiltInExercise
import com.zudon.app.domain.model.BuiltInProgram
import com.zudon.app.domain.model.BuiltInSets
import com.zudon.app.domain.model.PlannedDay
import com.zudon.app.domain.model.ProgramPosition
import com.zudon.app.domain.model.SetType
import com.zudon.app.domain.model.TargetLoad
import com.zudon.app.domain.model.TemplateExercise
import com.zudon.app.domain.model.TemplateSet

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

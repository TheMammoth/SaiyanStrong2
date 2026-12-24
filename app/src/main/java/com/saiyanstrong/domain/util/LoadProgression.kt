package com.saiyanstrong.domain.util

import com.saiyanstrong.domain.model.SetLog
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.model.TargetLoad
import com.saiyanstrong.domain.model.TemplateExercise
import com.saiyanstrong.domain.model.TemplateSet

/** "Add kg when all reps are done": only fixed kg targets go up, and warm-ups never do. Pure. */
object LoadProgression {

    /** [addedKg] = exercise id → kg on top of the plan; exercises without the rule stay as planned. */
    fun withAdded(exercises: List<TemplateExercise>, addedKg: Map<Int, Double>): List<TemplateExercise> = exercises.map { exercise ->
        val kg = addedKg[exercise.exerciseId]
        if (kg == null || exercise.progressionKg == null) exercise
        else exercise.copy(sets = exercise.sets.map { if (it.goesUp) it.copy(targetKg = it.targetKg?.plus(kg)) else it })
    }

    /** Exercise id → kg to add next time, for the [planned] exercises that were done in full. */
    fun earned(planned: List<TemplateExercise>, loggedSets: Map<Int, List<SetLog>>): Map<Int, Double> = buildMap {
        planned.forEach { exercise ->
            val stepKg = exercise.progressionKg ?: return@forEach
            if (exercise.sets.any { it.goesUp } && isDone(exercise.sets, loggedSets[exercise.exerciseId].orEmpty())) put(exercise.exerciseId, stepKg)
        }
    }

    /**
     * Every planned set except warm-ups has its own logged set with at least its reps (the top of a range) and its fixed kg.
     * The order doesn't matter: the heaviest target picks first and takes the set with the fewest reps that is enough.
     */
    private fun isDone(targets: List<TemplateSet>, logged: List<SetLog>): Boolean {
        val left = logged.filter { it.setType != SetType.WARMUP }.toMutableList()
        return targets.filter { it.setType != SetType.WARMUP }.sortedByDescending { it.neededKg }.all { target ->
            val match = left.filter { it.weightKg >= target.neededKg - TOLERANCE_KG && it.reps >= target.neededReps }.minByOrNull { it.reps }
            match != null && left.remove(match)
        }
    }

    private val TemplateSet.goesUp: Boolean get() = loadMode == TargetLoad.KG && setType != SetType.WARMUP
    private val TemplateSet.neededKg: Double get() = targetKg?.takeIf { loadMode == TargetLoad.KG } ?: 0.0
    private val TemplateSet.neededReps: Int get() = if (isAmrap) repsMin else repsMax

    /** The workout shows kg with one decimal, so a planned 101.23 is logged as 101.2. */
    private const val TOLERANCE_KG = 0.06
}

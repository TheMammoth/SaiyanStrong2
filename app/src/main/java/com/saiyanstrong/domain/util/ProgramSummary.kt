package com.saiyanstrong.domain.util

import com.saiyanstrong.domain.model.FinishedRun
import com.saiyanstrong.domain.model.LiftChange
import com.saiyanstrong.domain.model.ProgramResult
import com.saiyanstrong.domain.model.WorkoutSession

/** What a finished program brought. Pure. */
object ProgramSummary {

    /** [estimate] = 1RM from kg and reps. */
    fun of(run: FinishedRun, sessions: List<WorkoutSession>, estimate: (Double, Int) -> Double): ProgramResult {
        // By their end: the user can move the start of the first workout to before the tap on "Start".
        fun isBefore(session: WorkoutSession) = session.dateMs + session.durationMs < run.startedMs
        val during = sessions.filter { !isBefore(it) && it.dateMs <= run.finishedMs }
        val before = sessions.filter { isBefore(it) && it.dateMs >= run.startedMs - WINDOW_MS }
        val dayIds = run.program.days.map { it.id }.toSet()

        fun bestKg(list: List<WorkoutSession>, exerciseIds: Set<Int>): Double? = list.flatMap { it.exerciseLogs }
            .filter { it.exercise.id in exerciseIds }
            .flatMap { it.sets }
            .filter { it.weightKg > 0 && it.reps in 1..MAX_REPS }
            .maxOfOrNull { estimate(it.weightKg, it.reps) }

        return ProgramResult(
            run = run,
            // A day done twice counts once.
            daysDone = during.mapNotNull { it.programDayId }.filter { it in dayIds }.distinct().size,
            lifts = MAIN_LIFTS.mapNotNull { (name, exerciseIds) ->
                val beforeKg = bestKg(before, exerciseIds) ?: return@mapNotNull null
                val duringKg = bestKg(during, exerciseIds) ?: return@mapNotNull null
                LiftChange(name, exerciseIds.first(), beforeKg, duringKg)
            }
        )
    }

    /** Exercise ids from `ExerciseSeeder`; the deadlift is conventional or sumo. */
    private val MAIN_LIFTS = listOf("Squat" to setOf(1), "Bench press" to setOf(3), "Deadlift" to setOf(2, 26))
    private const val WINDOW_MS = 90L * 24 * 60 * 60 * 1000
    /** As in the automatic max: the formula says little about long sets. */
    private const val MAX_REPS = 10
}

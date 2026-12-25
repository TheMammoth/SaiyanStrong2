package com.saiyanstrong.domain.util

import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.SetLog
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.model.WorkoutSession

/** The best news about one exercise in a workout. */
data class SetPr(val exercise: Exercise, val set: SetLog, val pr: Pr, val oneRmKg: Double)

/** The PRs of finished workouts, always worked out from the sets as they are now. Pure. */
object SessionPrs {
    /**
     * Session id → its PRs: at most one per exercise, the highest estimated 1RM first. Every workout is compared with the
     * workouts before it ([PersonalRecord]); warm-ups never count.
     */
    fun bySession(sessions: List<WorkoutSession>): Map<Long, List<SetPr>> {
        val bestsByExercise = HashMap<Int, LiftBests>()
        return sessions.sortedBy { it.dateMs }.associate { session ->
            val prs = session.exerciseLogs.groupBy { it.exercise.id }.mapNotNull { (exerciseId, logs) ->
                val bests = bestsByExercise.getOrPut(exerciseId) { LiftBests() }
                val sets = logs.flatMap { it.sets }.filter { it.setType != SetType.WARMUP }
                val best = sets
                    .mapNotNull { set ->
                        bests.prOf(set.weightKg, set.reps)
                            ?.let { SetPr(logs.first().exercise, set, it, PersonalRecord.epley(set.weightKg, set.reps)) }
                    }
                    .minWithOrNull(compareBy<SetPr> { it.pr.kind }.thenByDescending { it.oneRmKg })
                sets.forEach { bests.add(it.weightKg, it.reps) }
                best
            }
            session.id to prs.sortedByDescending { it.oneRmKg }
        }
    }

    /** The place of a workout in time, from 1; null when it isn't there. */
    fun chapterNumber(sessions: List<WorkoutSession>, sessionId: Long): Int? {
        val session = sessions.firstOrNull { it.id == sessionId } ?: return null
        return sessions.count { it.dateMs <= session.dateMs }
    }
}

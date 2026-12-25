package com.saiyanstrong.domain.util

import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.SetLog
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.model.WorkoutSession

/** A PR of a workout. [estimatedOneRmKg]: the exercise's new estimated 1RM, if this workout made it better; null = it didn't. */
data class SetPr(val exercise: Exercise, val set: SetLog, val pr: Pr, val oneRmKg: Double, val estimatedOneRmKg: Double? = null)

/** The PRs of finished workouts, always worked out from the sets as they are now. Pure. */
object SessionPrs {
    /**
     * Session id → its PRs: at most one of each kind per exercise, the 1RM PRs first, then the highest estimated 1RM. A set is
     * compared with all sets before it ([LiftBests]), also of its own workout. Warm-ups and the first workout with an
     * exercise never count.
     */
    fun bySession(sessions: List<WorkoutSession>): Map<Long, List<SetPr>> {
        val bestsByExercise = HashMap<Int, LiftBests>()
        return sessions.sortedBy { it.dateMs }.associate { session ->
            session.id to session.exerciseLogs.sortedBy { it.orderIndex }.groupBy { it.exercise.id }.flatMap { (exerciseId, logs) ->
                val sets = logs.flatMap { log -> log.sets.sortedBy { it.setNumber } }.filter { it.setType != SetType.WARMUP }
                prsOf(logs.first().exercise, sets, bestsByExercise.getOrPut(exerciseId) { LiftBests() })
            }.sortedWith(compareBy<SetPr> { it.pr.kind }.thenByDescending { it.oneRmKg })
        }
    }

    /** Adds [sets] of one workout to [bests]. */
    private fun prsOf(exercise: Exercise, sets: List<SetLog>, bests: LiftBests): List<SetPr> {
        val before = LiftBests(bests)
        val found = sets.mapNotNull { set ->
            val pr = if (before.isEmpty) null else bests.prOf(set.weightKg, set.reps)
            bests.add(set.weightKg, set.reps)
            // "5 kg more" is counted from the earlier workouts, not from the set just before it.
            pr?.let { SetPr(exercise, set, before.prOf(set.weightKg, set.reps) ?: it, PersonalRecord.epley(set.weightKg, set.reps)) }
        }
        val best = sets.maxByOrNull { PersonalRecord.epley(it.weightKg, it.reps) }
        // A single is lifted, not estimated.
        val estimatedKg = bests.oneRmKg.takeIf { it > before.oneRmKg && best != null && best.reps > 1 }
        return found.groupBy { it.pr.kind }.values.map { sameKind ->
            sameKind.maxWith(compareBy({ it.oneRmKg }, { it.set.reps })).copy(estimatedOneRmKg = estimatedKg)
        }
    }

    /** The place of a workout in time, from 1; null when it isn't there. */
    fun chapterNumber(sessions: List<WorkoutSession>, sessionId: Long): Int? {
        val session = sessions.firstOrNull { it.id == sessionId } ?: return null
        return sessions.count { it.dateMs <= session.dateMs }
    }
}

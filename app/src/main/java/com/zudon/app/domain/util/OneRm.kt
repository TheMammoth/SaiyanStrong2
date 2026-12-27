package com.zudon.app.domain.util

import com.zudon.app.domain.model.ExerciseSetHistory
import com.zudon.app.domain.model.SetLog
import com.zudon.app.domain.model.SetType

/** A 1RM; [isEstimated] = neither typed in nor really lifted for one rep. */
data class OneRm(val kg: Double, val isEstimated: Boolean)

/** Picks the sets behind a 1RM, with the formula and the longest set of `GetExerciseMaxUseCase`. Pure. */
object OneRmSets {
    /** The formula says little about longer sets. */
    private const val MAX_REPS = 10

    /** The best of the ticked [sets] of a running workout. Warm-ups, sets without kg and long sets give no number. */
    fun today(sets: List<SetLog>): OneRm? = sets
        .filter { it.setType != SetType.WARMUP && counts(it.weightKg, it.reps) }
        .map { OneRm(PersonalRecord.epley(it.weightKg, it.reps), isEstimated = it.reps > 1) }
        // A single and an estimate can be equal: then it was lifted.
        .maxWithOrNull(compareBy({ it.kg }, { !it.isEstimated }))

    /** The set that gave [maxKg]; when more sets did, the newest one, and a single before an estimate. */
    fun behind(maxKg: Double, history: List<ExerciseSetHistory>): ExerciseSetHistory? = history
        .filter { counts(it.weightKg, it.reps) && PersonalRecord.epley(it.weightKg, it.reps) == maxKg }
        .maxWithOrNull(compareBy({ it.dateMs }, { -it.reps }))

    private fun counts(weightKg: Double, reps: Int) = weightKg > 0 && reps in 1..MAX_REPS
}

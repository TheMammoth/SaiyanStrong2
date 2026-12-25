package com.saiyanstrong.domain.usecase

import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.repository.SessionRepository
import com.saiyanstrong.domain.repository.WorkoutDraftRepository
import com.saiyanstrong.domain.util.PersonalRecord
import com.saiyanstrong.domain.util.PrKind
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** Is this set a PR against the sets of the exercise done before it ([PersonalRecord])? null = no. */
class CheckSetPrUseCase @Inject constructor(
    private val sessionRepository: SessionRepository,
    private val workoutDraftRepository: WorkoutDraftRepository
) {
    /**
     * [setLogId]: the set in a finished workout; null = it isn't saved yet.
     * [workoutSetIndex]: its place among the sets of the running workout; null = it isn't in one.
     */
    suspend fun execute(exerciseId: Int, weightKg: Double, reps: Int, setLogId: Long? = null, workoutSetIndex: Int? = null): PrKind? {
        val history = sessionRepository.getExerciseHistory(exerciseId).first()
        val sessionId = history.firstOrNull { it.setLogId == setLogId }?.sessionId
        val before = (if (sessionId == null) history else history.takeWhile { it.setLogId != setLogId })
            .filter { it.setType != SetType.WARMUP }
        // The first workout with an exercise has no PRs.
        if (before.none { it.sessionId != sessionId }) return null
        val sameWorkout = workoutSetIndex?.let { index ->
            workoutDraftRepository.running.value?.exercises.orEmpty().filter { it.exerciseId == exerciseId }.flatMap { it.sets }.take(index)
        }.orEmpty().filter { it.setType != SetType.WARMUP }
        return PersonalRecord.prOf(
            weightKg, reps, before.map { it.weightKg to it.reps } + sameWorkout.map { it.weightKg to it.reps }
        )?.kind
    }
}

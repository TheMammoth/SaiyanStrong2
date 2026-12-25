package com.saiyanstrong.domain.usecase

import com.saiyanstrong.domain.model.WorkoutDraft
import com.saiyanstrong.domain.repository.SessionRepository
import com.saiyanstrong.domain.repository.WorkoutDraftRepository
import com.saiyanstrong.domain.util.stillRunning
import javax.inject.Inject

/** The workout that isn't finished yet, or null. */
class LoadRunningWorkoutUseCase @Inject constructor(
    private val workoutDraftRepository: WorkoutDraftRepository,
    private val sessionRepository: SessionRepository
) {
    suspend fun execute(): WorkoutDraft? = stillRunning(
        workoutDraftRepository.load(), findSaved = sessionRepository::getSessionIdByDate, deleteDraft = workoutDraftRepository::delete
    )
}

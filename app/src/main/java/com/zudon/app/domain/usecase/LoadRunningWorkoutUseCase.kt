package com.zudon.app.domain.usecase

import com.zudon.app.domain.model.WorkoutDraft
import com.zudon.app.domain.repository.SessionRepository
import com.zudon.app.domain.repository.WorkoutDraftRepository
import com.zudon.app.domain.util.stillRunning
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

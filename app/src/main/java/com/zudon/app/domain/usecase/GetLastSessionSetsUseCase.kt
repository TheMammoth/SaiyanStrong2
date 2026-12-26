package com.zudon.app.domain.usecase

import com.zudon.app.domain.model.SetLog
import com.zudon.app.domain.repository.SessionRepository
import javax.inject.Inject

class GetLastSessionSetsUseCase @Inject constructor(
    private val sessionRepository: SessionRepository
) {
    suspend fun execute(exerciseId: Int): List<SetLog> =
        sessionRepository.getLastSetsForExercise(exerciseId)
}

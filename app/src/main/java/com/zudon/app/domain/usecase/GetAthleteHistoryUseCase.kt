package com.zudon.app.domain.usecase

import com.zudon.app.domain.model.WorkoutSession
import com.zudon.app.domain.repository.CoachRepository
import javax.inject.Inject

class GetAthleteHistoryUseCase @Inject constructor(
    private val coachRepository: CoachRepository
) {
    suspend fun execute(athleteId: String): Result<List<WorkoutSession>> =
        coachRepository.getAthleteHistory(athleteId)
}

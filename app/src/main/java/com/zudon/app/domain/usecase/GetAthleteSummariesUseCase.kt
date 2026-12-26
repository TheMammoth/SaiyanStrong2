package com.zudon.app.domain.usecase

import com.zudon.app.domain.model.AthleteSummary
import com.zudon.app.domain.repository.CoachRepository
import javax.inject.Inject

class GetAthleteSummariesUseCase @Inject constructor(
    private val coachRepository: CoachRepository
) {
    suspend fun execute(): Result<List<AthleteSummary>> = coachRepository.getAthleteSummaries()
}

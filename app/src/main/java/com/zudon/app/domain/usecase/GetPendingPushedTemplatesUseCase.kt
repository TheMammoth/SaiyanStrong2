package com.zudon.app.domain.usecase

import com.zudon.app.domain.model.PushedTemplate
import com.zudon.app.domain.repository.CoachRepository
import javax.inject.Inject

class GetPendingPushedTemplatesUseCase @Inject constructor(
    private val coachRepository: CoachRepository
) {
    suspend fun execute(): Result<List<PushedTemplate>> = coachRepository.getPendingPushedTemplates()
}

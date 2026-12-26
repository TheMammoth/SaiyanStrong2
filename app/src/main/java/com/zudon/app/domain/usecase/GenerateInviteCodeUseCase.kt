package com.zudon.app.domain.usecase

import com.zudon.app.domain.repository.CoachRepository
import javax.inject.Inject

class GenerateInviteCodeUseCase @Inject constructor(
    private val coachRepository: CoachRepository
) {
    suspend fun execute(): Result<String> = coachRepository.generateInviteCode()
}

package com.zudon.app.domain.usecase

import com.zudon.app.domain.repository.CoachRepository
import javax.inject.Inject

class RevokeCoachLinkUseCase @Inject constructor(
    private val coachRepository: CoachRepository
) {
    suspend fun execute(linkId: String): Result<Unit> = coachRepository.revokeCoachLink(linkId)
}

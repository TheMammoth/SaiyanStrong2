package com.zudon.app.domain.usecase

import com.zudon.app.domain.model.CoachSummaryRequest
import com.zudon.app.domain.repository.CoachSummaryRepository
import javax.inject.Inject

/** Coach summary for one rep — Coach tier only. Null whenever there's nothing to show (not a coach,
 * signed out, offline, daily limit, model failure): the summary is optional and never blocks results. */
class GetCoachSummaryUseCase @Inject constructor(
    private val isCoachUseCase: IsCoachUseCase,
    private val coachSummaryRepository: CoachSummaryRepository
) {
    suspend fun execute(request: CoachSummaryRequest): String? {
        if (!isCoachUseCase.execute()) return null
        return coachSummaryRepository.getSummary(request).getOrNull()
    }
}

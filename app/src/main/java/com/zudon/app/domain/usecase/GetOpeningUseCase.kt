package com.zudon.app.domain.usecase

import com.zudon.app.domain.model.OpeningPlan
import com.zudon.app.domain.model.RecapKind
import com.zudon.app.domain.repository.SessionRepository
import com.zudon.app.domain.repository.UserRepository
import com.zudon.app.domain.util.OpeningExample
import com.zudon.app.domain.util.OpeningInputs
import com.zudon.app.domain.util.OpeningPlanner
import com.zudon.app.domain.util.RecapCalculator
import kotlinx.coroutines.flow.first
import java.time.ZoneId
import javax.inject.Inject

/** The opening before the recap of a finished week or month. */
class GetOpeningUseCase @Inject constructor(
    private val sessionRepository: SessionRepository,
    private val userRepository: UserRepository,
) {
    /** null = no set in that period, or it isn't over. */
    suspend fun execute(kind: RecapKind, startMs: Long): OpeningPlan? {
        val zone = ZoneId.systemDefault()
        val period = RecapCalculator.finishedPeriods(kind, System.currentTimeMillis(), zone, count = 60).firstOrNull { it.startMs == startMs } ?: return null
        return OpeningInputs.of(period, sessionRepository.getAllSessions().first(), zone)?.let { OpeningPlanner.plan(it, hasSoundWords()) }
    }

    suspend fun example(kind: RecapKind): OpeningPlan = OpeningPlanner.plan(OpeningExample.of(kind), hasSoundWords())

    private suspend fun hasSoundWords(): Boolean = userRepository.getAppearance().first().soundWords
}

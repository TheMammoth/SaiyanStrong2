package com.zudon.app.domain.usecase

import com.zudon.app.domain.model.MilestoneStatus
import com.zudon.app.domain.model.Recap
import com.zudon.app.domain.model.RecapKind
import com.zudon.app.domain.model.RecapPeriod
import com.zudon.app.domain.repository.BarPathRepository
import com.zudon.app.domain.repository.MilestoneRepository
import com.zudon.app.domain.repository.SessionRepository
import com.zudon.app.domain.util.RecapCalculator
import kotlinx.coroutines.flow.first
import java.time.ZoneId
import javax.inject.Inject

/** A finished period that has a recap (at least one session). */
data class RecapSummary(val period: RecapPeriod, val sessions: Int, val volumeKg: Double)

/** Weekly / monthly recaps and milestones, built locally from Room + the milestone asset. */
class GetRecapsUseCase @Inject constructor(
    private val sessionRepository: SessionRepository,
    private val barPathRepository: BarPathRepository,
    private val milestoneRepository: MilestoneRepository,
    private val getWorkContextUseCase: GetWorkContextUseCase,
) {
    suspend fun summaries(kind: RecapKind, nowMs: Long = System.currentTimeMillis()): List<RecapSummary> {
        val sessions = sessionRepository.getAllSessions().first()
        return RecapCalculator.finishedPeriods(kind, nowMs, ZoneId.systemDefault()).mapNotNull { p ->
            val inPeriod = sessions.filter { it.dateMs >= p.startMs && it.dateMs < p.endMs }
            if (inPeriod.isEmpty()) null else RecapSummary(p, inPeriod.size, inPeriod.sumOf { it.totalVolumeKg })
        }
    }

    suspend fun recap(kind: RecapKind, startMs: Long, nowMs: Long = System.currentTimeMillis()): Recap? {
        val period = RecapCalculator.finishedPeriods(kind, nowMs, ZoneId.systemDefault(), count = 60)
            .firstOrNull { it.startMs == startMs } ?: return null
        return RecapCalculator.build(
            period, sessionRepository.getAllSessions().first(), barPathRepository.getRecapAnalyses(), milestoneRepository.getMilestones(),
            getWorkContextUseCase.execute().first()
        )
    }

    suspend fun milestones(): List<MilestoneStatus> =
        RecapCalculator.milestoneStatuses(
            milestoneRepository.getMilestones(), sessionRepository.getAllSessions().first(), barPathRepository.getRecapAnalyses()
        )
}

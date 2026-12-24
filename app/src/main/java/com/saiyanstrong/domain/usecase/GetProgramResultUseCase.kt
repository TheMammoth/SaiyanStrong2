package com.saiyanstrong.domain.usecase

import com.saiyanstrong.domain.model.ProgramResult
import com.saiyanstrong.domain.repository.ProgramRepository
import com.saiyanstrong.domain.repository.SessionRepository
import com.saiyanstrong.domain.repository.UserRepository
import com.saiyanstrong.domain.util.ProgramSummary
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/** The program finished last, until its card is closed or another program starts. */
class GetProgramResultUseCase @Inject constructor(
    private val programRepository: ProgramRepository,
    private val sessionRepository: SessionRepository,
    private val userRepository: UserRepository,
    private val estimateOneRepMaxUseCase: EstimateOneRepMaxUseCase
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    fun execute(): Flow<ProgramResult?> = combine(
        programRepository.getLastFinishedRun(), userRepository.getClosedProgramRunId()
    ) { run, closedRunId -> run?.takeIf { it.id != closedRunId } }
        .distinctUntilChanged()
        .flatMapLatest { run ->
            if (run == null) flowOf(null)
            else sessionRepository.getAllSessions().map { sessions -> ProgramSummary.of(run, sessions, estimateOneRepMaxUseCase::execute) }
        }
}

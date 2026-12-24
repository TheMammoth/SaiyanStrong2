package com.saiyanstrong.domain.usecase

import com.saiyanstrong.domain.model.ActiveProgram
import com.saiyanstrong.domain.repository.ProgramRepository
import com.saiyanstrong.domain.util.ProgramPlanner
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** Moves the running program through its days. */
class MoveProgramUseCase @Inject constructor(private val programRepository: ProgramRepository) {

    /** The next day; past the last one the program is finished. */
    suspend fun skipDay() {
        programRepository.getActiveProgram().first()?.let { moveOn(it) }
    }

    suspend fun goBack() {
        val active = programRepository.getActiveProgram().first() ?: return
        ProgramPlanner.previous(active.position, active.program.daysPerWeek)?.let { programRepository.moveRun(active.runId, it) }
    }

    /** A workout of [programDayId] was finished. Moves on only when that is the program's current day. */
    suspend fun onDayFinished(programDayId: Long) {
        val active = programRepository.getActiveProgram().first() ?: return
        if (active.today?.id == programDayId) moveOn(active)
    }

    private suspend fun moveOn(active: ActiveProgram) = programRepository.moveRun(
        active.runId, ProgramPlanner.next(active.position, active.program.weeks, active.program.daysPerWeek)
    )
}

package com.saiyanstrong.domain.util

import com.saiyanstrong.domain.model.ActiveProgram
import com.saiyanstrong.domain.model.WorkoutSession

/** What a day's box shows. */
enum class ProgramDayState { DONE, SKIPPED, TODAY, OPEN }

/** What is done in the run of a program. Pure. */
object ProgramDays {

    /** The program days with a workout since [startedMs]: an earlier run of the same program doesn't count. */
    fun doneDayIds(startedMs: Long, sessions: List<WorkoutSession>): Set<Long> = sessions
        // By their end, as in [ProgramSummary]: the start can be moved to before the tap on "Start".
        .filter { it.dateMs + it.durationMs >= startedMs }
        .mapNotNull { it.programDayId }.toSet()

    /** Program day id → its state in the run [active]. */
    fun states(active: ActiveProgram, doneDayIds: Set<Long>): Map<Long, ProgramDayState> {
        val now = active.position
        return active.program.days.associate { day ->
            val isPast = day.position.week < now.week || (day.position.week == now.week && day.position.day < now.day)
            day.id to when {
                day.position == now -> ProgramDayState.TODAY
                // Also a later day: it stays done after "Back".
                day.id in doneDayIds -> ProgramDayState.DONE
                isPast -> ProgramDayState.SKIPPED
                else -> ProgramDayState.OPEN
            }
        }
    }
}

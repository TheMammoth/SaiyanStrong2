package com.saiyanstrong.domain.util

import com.saiyanstrong.domain.model.ActiveProgram
import com.saiyanstrong.domain.model.Program
import com.saiyanstrong.domain.model.ProgramDay
import com.saiyanstrong.domain.model.ProgramPosition
import com.saiyanstrong.domain.model.WorkoutSession
import com.saiyanstrong.domain.model.WorkoutTemplate
import com.saiyanstrong.domain.util.ProgramDayState.DONE
import com.saiyanstrong.domain.util.ProgramDayState.OPEN
import com.saiyanstrong.domain.util.ProgramDayState.SKIPPED
import com.saiyanstrong.domain.util.ProgramDayState.TODAY
import org.junit.Assert.assertEquals
import org.junit.Test

class ProgramDaysTest {

    private val startedMs = 1_000_000L

    /** 2 weeks of 2 days with the ids 1 to 4. */
    private fun active(week: Int, day: Int) = ActiveProgram(
        1, startedMs,
        Program(1, "Block", weeks = 2, daysPerWeek = 2, days = (0..3).map {
            ProgramDay(it + 1L, ProgramPosition(it / 2 + 1, it % 2 + 1), WorkoutTemplate(name = "", createdMs = 0, exercises = emptyList()))
        }),
        ProgramPosition(week, day)
    )

    private fun states(week: Int, day: Int, vararg done: Long) = ProgramDays.states(active(week, day), done.toSet()).toSortedMap().values.toList()

    private fun session(dateMs: Long, programDayId: Long?, durationMs: Long = 0) = WorkoutSession(
        dateMs = dateMs, durationMs = durationMs, exerciseLogs = emptyList(), totalVolumeKg = 0.0, powerEarned = 0, programDayId = programDayId
    )

    @Test
    fun `a past day is done only with a workout, else skipped`() =
        assertEquals(listOf(DONE, SKIPPED, TODAY, OPEN), states(2, 1, 1))

    @Test
    fun `after Back the day is today again and later days stay done`() =
        assertEquals(listOf(DONE, TODAY, DONE, OPEN), states(1, 2, 1, 2, 3))

    @Test
    fun `at the start nothing is done or skipped`() = assertEquals(listOf(TODAY, OPEN, OPEN, OPEN), states(1, 1))

    @Test
    fun `workouts of an earlier run and workouts without a program don't count`() = assertEquals(
        setOf(2L), ProgramDays.doneDayIds(startedMs, listOf(session(startedMs - 1, 1), session(startedMs + 1, 2), session(startedMs + 2, null)))
    )

    @Test
    fun `a workout counts when its start was moved to before the program`() =
        assertEquals(setOf(1L), ProgramDays.doneDayIds(startedMs, listOf(session(startedMs - 50, 1, durationMs = 100))))
}

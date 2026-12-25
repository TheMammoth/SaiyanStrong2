package com.saiyanstrong.domain.util

import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.ExerciseCategory
import com.saiyanstrong.domain.model.ExerciseLog
import com.saiyanstrong.domain.model.FinishedRun
import com.saiyanstrong.domain.model.LiftChange
import com.saiyanstrong.domain.model.Program
import com.saiyanstrong.domain.model.ProgramDay
import com.saiyanstrong.domain.model.ProgramPosition
import com.saiyanstrong.domain.model.SetLog
import com.saiyanstrong.domain.model.WorkoutSession
import com.saiyanstrong.domain.model.WorkoutTemplate
import org.junit.Assert.assertEquals
import org.junit.Test

class ProgramSummaryTest {

    private val dayMs = 24L * 60 * 60 * 1000
    private val startMs = 200 * dayMs
    private val run = FinishedRun(
        1, Program(1, "Block", weeks = 1, daysPerWeek = 2, days = (1..2).map {
            ProgramDay(it.toLong(), ProgramPosition(1, it), WorkoutTemplate(name = "Day $it", createdMs = 0, exercises = emptyList()))
        }),
        startMs, startMs + 10 * dayMs
    )

    private fun session(dateMs: Long, exerciseId: Int, kg: Double, programDayId: Long? = null, reps: Int = 1, durationMs: Long = 0) = WorkoutSession(
        dateMs = dateMs, durationMs = durationMs, totalVolumeKg = 0.0, powerEarned = 0, notes = "", programDayId = programDayId,
        exerciseLogs = listOf(
            ExerciseLog(
                exercise = Exercise(exerciseId, "", ExerciseCategory.SQUAT, emptyList(), emptyList(), "", ""),
                sets = listOf(SetLog(setNumber = 1, weightKg = kg, reps = reps)), orderIndex = 0
            )
        )
    )

    private fun summary(vararg sessions: WorkoutSession) = ProgramSummary.of(run, sessions.toList()) { kg, _ -> kg }

    @Test
    fun `a day done twice counts once, other workouts don't count`() {
        val result = summary(
            session(startMs + 1, 1, 100.0, 1), session(startMs + 2, 1, 100.0, 1), session(startMs + 3, 1, 100.0),
            session(startMs - 1, 1, 100.0, 2)
        )
        assertEquals(1, result.daysDone)
    }

    @Test
    fun `the first workout counts when its start was moved to before the program`() {
        val hour = 3_600_000L
        val result = summary(session(startMs - hour / 2, 1, 100.0, 1, durationMs = hour), session(startMs - 3 * hour, 1, 100.0, 2, durationMs = hour))
        assertEquals(1, result.daysDone)
    }

    @Test
    fun `the last workout counts when its end was moved to later`() =
        assertEquals(1, summary(session(run.finishedMs - 10, 1, 100.0, 2, durationMs = 20)).daysDone)

    @Test
    fun `best before and during, only for lifts with both`() {
        val result = summary(
            session(startMs - 100 * dayMs, 1, 250.0), session(startMs - dayMs, 1, 180.0), session(startMs + dayMs, 1, 190.0),
            session(startMs + dayMs, 1, 300.0, reps = 15), session(startMs + dayMs, 3, 120.0)
        )
        assertEquals(listOf(LiftChange("Squat", 1, 180.0, 190.0)), result.lifts)
    }
}

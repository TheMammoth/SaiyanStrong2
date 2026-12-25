package com.saiyanstrong.domain.util

import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.ExerciseCategory
import com.saiyanstrong.domain.model.ExerciseLog
import com.saiyanstrong.domain.model.MuscleGroup
import com.saiyanstrong.domain.model.SetLog
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.model.WorkoutSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionPrsTest {
    private val squat = Exercise(1, "Squat", ExerciseCategory.SQUAT, listOf(MuscleGroup.QUADRICEPS), emptyList(), "", "")
    private val deadlift = Exercise(2, "Deadlift", ExerciseCategory.HINGE, listOf(MuscleGroup.GLUTEUS_MAXIMUS), emptyList(), "", "")

    private fun set(weightKg: Double, reps: Int, type: SetType = SetType.WORK) = SetLog(setNumber = 1, weightKg = weightKg, reps = reps, setType = type)

    private fun session(id: Long, vararg lifts: Pair<Exercise, List<SetLog>>) = WorkoutSession(
        id, dateMs = id * 1000, durationMs = 0, totalVolumeKg = 0.0, powerEarned = 0,
        exerciseLogs = lifts.mapIndexed { i, (exercise, sets) -> ExerciseLog(exercise = exercise, sets = sets, orderIndex = i) }
    )

    private fun only(sessions: List<WorkoutSession>, id: Long) = SessionPrs.bySession(sessions).getValue(id).single()

    @Test
    fun `the first time isn't a PR, warm-ups don't count, the order of the list doesn't matter`() {
        val sessions = listOf(
            session(3, squat to listOf(set(105.0, 5))),
            session(1, squat to listOf(set(150.0, 5, SetType.WARMUP), set(100.0, 5))),
            session(2, squat to listOf(set(120.0, 5, SetType.WARMUP), set(100.0, 5))),
        )
        val prs = SessionPrs.bySession(sessions)
        assertTrue(prs.getValue(1).isEmpty())
        assertTrue(prs.getValue(2).isEmpty())
        assertEquals(Pr(PrKind.HEAVIEST, 5.0), prs.getValue(3).single().pr)
    }

    @Test
    fun `what is new - heaviest ever, most for these reps, or only the estimated 1RM`() {
        val before = session(1, squat to listOf(set(140.0, 1), set(100.0, 5), set(100.0, 3)))
        assertEquals(Pr(PrKind.HEAVIEST, 5.0), only(listOf(before, session(2, squat to listOf(set(145.0, 1)))), 2).pr)
        assertEquals(Pr(PrKind.REPS, 5.0), only(listOf(before, session(2, squat to listOf(set(105.0, 5)))), 2).pr)
        val oneRm = only(listOf(before, session(2, squat to listOf(set(130.0, 4)))), 2)
        assertEquals(PrKind.ONE_RM, oneRm.pr.kind)
        assertEquals(130.0 * (1 + 4 / 30.0) - 140.0, oneRm.pr.gainKg, 1e-9)
    }

    @Test
    fun `one PR per exercise, the highest estimated 1RM first, and it goes when the set is changed`() {
        val before = session(1, squat to listOf(set(100.0, 5)), deadlift to listOf(set(200.0, 1)))
        fun now(squatKg: Double) = SessionPrs.bySession(
            listOf(before, session(2, squat to listOf(set(squatKg, 5), set(squatKg, 5)), deadlift to listOf(set(250.0, 1))))
        ).getValue(2)
        assertEquals(listOf("Deadlift", "Squat"), now(110.0).map { it.exercise.name })
        assertEquals(listOf("Deadlift"), now(95.0).map { it.exercise.name })
    }

    @Test
    fun `chapter number is the place in time`() {
        val sessions = listOf(session(9), session(4), session(7))
        assertEquals(2, SessionPrs.chapterNumber(sessions, 7))
        assertEquals(1, SessionPrs.chapterNumber(sessions - sessions[1], 7))
        assertNull(SessionPrs.chapterNumber(sessions, 1))
    }
}

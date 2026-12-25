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
        assertEquals(Pr(PrKind.REPS, gainKg = 5.0), prs.getValue(3).single().pr)
    }

    @Test
    fun `the whole first workout with an exercise has no PR`() {
        assertTrue(SessionPrs.bySession(listOf(session(1, squat to listOf(set(100.0, 5), set(110.0, 5), set(130.0, 1))))).getValue(1).isEmpty())
    }

    @Test
    fun `one of each kind per exercise, the best one, counted from the earlier workouts`() {
        val before = session(1, squat to listOf(set(140.0, 1), set(100.0, 5)))
        val now = session(2, squat to listOf(set(145.0, 1), set(150.0, 1), set(105.0, 5), set(110.0, 5), set(110.0, 5)))
        val prs = SessionPrs.bySession(listOf(before, now)).getValue(2)
        assertEquals(listOf(Pr(PrKind.ONE_RM, gainKg = 10.0), Pr(PrKind.REPS, gainKg = 10.0)), prs.map { it.pr })
        assertEquals(listOf(150.0, 110.0), prs.map { it.set.weightKg })
    }

    @Test
    fun `a set must also beat the sets before it in its own workout`() {
        val before = session(1, squat to listOf(set(280.0, 1), set(200.0, 5)))
        // 290 is more than the old 280, but 300 was lifted three times just before it.
        val prs = SessionPrs.bySession(listOf(before, session(2, squat to listOf(set(300.0, 3), set(290.0, 1))))).getValue(2)
        assertEquals(listOf(PrKind.REPS), prs.map { it.pr.kind })
    }

    @Test
    fun `a new estimated 1RM is only told when a set of 2 or more reps made it`() {
        val before = session(1, squat to listOf(set(140.0, 1), set(100.0, 5)))
        fun estimated(vararg sets: SetLog) = only(listOf(before, session(2, squat to sets.toList())), 2).estimatedOneRmKg
        assertEquals(130.0 * (1 + 5 / 30.0), estimated(set(130.0, 5))!!, 1e-9)
        assertNull(estimated(set(145.0, 1)))
        assertNull(estimated(set(105.0, 5)))
    }

    @Test
    fun `1RM PRs first, then the highest estimated 1RM, and a PR goes when its set is changed`() {
        val before = session(1, squat to listOf(set(100.0, 5)), deadlift to listOf(set(200.0, 5)))
        fun now(squatKg: Double) = SessionPrs.bySession(
            listOf(before, session(2, deadlift to listOf(set(210.0, 5)), squat to listOf(set(squatKg, 1))))
        ).getValue(2)
        assertEquals(listOf("Squat", "Deadlift"), now(110.0).map { it.exercise.name })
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

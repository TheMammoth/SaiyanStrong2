package com.zudon.app.presentation.screens.workout

import com.zudon.app.domain.model.Exercise
import com.zudon.app.domain.model.ExerciseCategory
import com.zudon.app.domain.model.ExerciseLog
import com.zudon.app.domain.model.OpenRow
import com.zudon.app.domain.model.RowInput
import com.zudon.app.domain.model.SetLog
import com.zudon.app.domain.model.SetType
import com.zudon.app.domain.model.TargetLoad
import com.zudon.app.domain.model.TemplateSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TypedSetsTest {

    private val deadlift = Exercise(1, "Deadlift", ExerciseCategory.HINGE, emptyList(), emptyList(), "", "")

    private fun set(number: Int, kg: Double, reps: Int, type: SetType = SetType.WORK) =
        SetLog(setNumber = number, weightKg = kg, reps = reps, rpe = 8f, setType = type, timestampMs = number * 1_000L)

    private fun workout(sets: List<SetLog>, rows: List<OpenRow> = emptyList(), previous: List<SetLog> = emptyList()) = ActiveWorkoutUiState(
        exerciseLogs = listOf(ExerciseLog(exercise = deadlift, sets = sets, orderIndex = 0)), openRows = mapOf(1 to rows), previousPerformance = mapOf(1 to previous)
    )

    private fun ActiveWorkoutUiState.save(typed: TypedSets) = withTypedSets(typed.takeAll()) { _, _ -> null }
    private val ActiveWorkoutUiState.sets get() = exerciseLogs.single().sets

    @Test
    fun `typed numbers are saved once, the rest of the set stays`() {
        val typed = TypedSets().apply { put(1, 2_000, TypedNumbers(110.0, 4)) }
        val saved = workout(listOf(set(1, 100.0, 5), set(2, 100.0, 5))).save(typed)
        assertEquals(listOf(100.0, 110.0), saved.sets.map { it.weightKg })
        assertEquals(4, saved.sets[1].reps)
        assertEquals(440.0, saved.sets[1].volumeKg, 0.0)
        assertEquals(8f, saved.sets[1].rpe)
        assertTrue(typed.takeAll().isEmpty())
    }

    @Test
    fun `a cell that shows the saved number again changes nothing`() {
        val typed = TypedSets()
        typed.put(1, 1_000, TypedNumbers(1.0, 5))
        typed.put(1, 1_000, null)
        val before = workout(listOf(set(1, 100.0, 5)))
        assertEquals(before, before.save(typed))
    }

    @Test
    fun `it finds its set after another one was deleted, and a set that is gone doesn't come back`() {
        val typed = TypedSets().apply {
            put(1, 1_000, TypedNumbers(50.0, 1))
            put(1, 2_000, TypedNumbers(110.0, 5))
        }
        val saved = workout(listOf(set(2, 100.0, 5))).save(typed)
        assertEquals(listOf(110.0), saved.sets.map { it.weightKg })
    }

    @Test
    fun `back-off sets follow a top set that was changed`() {
        val backOff = OpenRow("row 1", target = TemplateSet(SetType.BACKOFF, 5, loadMode = TargetLoad.TOP_SET_PERCENT, targetPercent = 80.0), weightKg = 160.0)
        val typed = TypedSets().apply { put(1, 1_000, TypedNumbers(100.0, 1)) }
        val saved = workout(listOf(set(1, 200.0, 1, SetType.TOP_SET)), listOf(backOff)).save(typed)
        assertEquals(80.0, saved.rowsOf(1).single().weightKg!!, 0.0)
    }

    private val rows = listOf(OpenRow("row 1", weightKg = 100.0, reps = 5), OpenRow("row 2", weightKg = 100.0, reps = 5))

    private fun asked(vararg typed: Pair<String, RowInput>, previous: List<SetLog> = emptyList()) =
        workout(listOf(set(1, 100.0, 5)), rows, previous).typedButNotTicked(typed.associate { (key, input) -> RowId(1, key) to input })

    @Test
    fun `finish asks for the rows the user typed in, with their numbers`() {
        assertEquals(listOf("Deadlift, set 3: 102.5 kg × 5"), asked("row 2" to RowInput(kg = "102.5")))
        assertEquals(listOf("Deadlift, set 2: 100 kg × 6"), asked("row 1" to RowInput(reps = "6")))
    }

    @Test
    fun `the question names a set like the list does`() {
        val open = listOf(OpenRow("row 1", SetType.WARMUP, weightKg = 80.0, reps = 5), OpenRow("row 2", weightKg = 100.0, reps = 5))
        val typed = mapOf(RowId(1, "row 1") to RowInput(kg = "85"), RowId(1, "row 2") to RowInput(kg = "102.5"))
        assertEquals(
            listOf("Deadlift, warm-up 2: 85 kg × 5", "Deadlift, set 1: 102.5 kg × 5"),
            workout(listOf(set(1, 60.0, 5, SetType.WARMUP)), open).typedButNotTicked(typed)
        )
    }

    @Test
    fun `finish doesn't ask for rows the app filled in, emptied cells, an RPE or copied numbers`() {
        assertTrue(asked().isEmpty())
        assertTrue(asked("row 1" to RowInput(kg = "", reps = "")).isEmpty())
        assertTrue(asked("row 1" to RowInput(rpe = 8f)).isEmpty())
        val previous = List(3) { set(it + 1, 90.0, 8) }
        assertTrue(asked("row 1" to RowInput(kg = "90", reps = "8"), previous = previous).isEmpty())
        // A row that is gone.
        assertTrue(asked("row 9" to RowInput(kg = "500")).isEmpty())
    }

    @Test
    fun `one question for typed rows and a video`() {
        assertNull(finishQuestion(emptyList(), hasOpenVideo = false))
        assertEquals("Finish without this set?", finishQuestion(emptyList(), hasOpenVideo = true)?.title)
        val both = finishQuestion(listOf("Deadlift, set 3: 102.5 kg × 5", "Deadlift, set 4: 90 kg × 5"), hasOpenVideo = true)
        assertNotNull(both)
        assertEquals("Finish without these sets?", both!!.title)
        assertTrue("set 4" in both.message && "video" in both.message)
    }
}

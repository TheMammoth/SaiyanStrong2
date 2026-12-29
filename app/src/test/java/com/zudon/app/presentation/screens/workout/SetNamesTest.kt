package com.zudon.app.presentation.screens.workout

import com.zudon.app.domain.model.Exercise
import com.zudon.app.domain.model.ExerciseCategory
import com.zudon.app.domain.model.ExerciseLog
import com.zudon.app.domain.model.OpenRow
import com.zudon.app.domain.model.SetLog
import com.zudon.app.domain.model.SetType
import com.zudon.app.domain.util.SetPlace
import com.zudon.app.domain.util.setNumbers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SetNamesTest {

    private val lift = Exercise(1, "Squat", ExerciseCategory.SQUAT, emptyList(), emptyList(), "", "")

    private fun set(place: Int, type: SetType, analysisId: Long? = null) =
        SetLog(setNumber = place, weightKg = 100.0, reps = 5, setType = type, timestampMs = place.toLong(), analysisId = analysisId)

    /** Two warm-ups and a work set are ticked, a warm-up and a work set are open. */
    private val workout = ActiveWorkoutUiState(
        exerciseLogs = listOf(ExerciseLog(exercise = lift, sets = listOf(set(1, SetType.WARMUP), set(2, SetType.WARMUP), set(3, SetType.WORK, 9)), orderIndex = 0)),
        openRows = mapOf(1 to listOf(OpenRow("row 3", SetType.WARMUP), OpenRow("row 4", SetType.WORK)))
    )

    private fun ActiveWorkoutUiState.names() = setNumbers(setTypesOf(1)).map { it.name }
    private fun ActiveWorkoutUiState.undoText() = undoText(undo!!)

    @Test
    fun `the numbers follow a type, a deleted set and undo`() {
        assertEquals(listOf("Warm-up 1", "Warm-up 2", "Set 1", "Warm-up 3", "Set 2"), workout.names())
        assertEquals(listOf("Warm-up 1", "Set 1", "Set 2", "Warm-up 2", "Set 3"), workout.withSet(1, 1) { it.copy(setType = SetType.TOP_SET) }.names())
        val deleted = workout.withDeletedSet(1, 0)
        assertEquals(listOf("Warm-up 1", "Set 1", "Warm-up 2", "Set 2"), deleted.names())
        assertEquals(workout.names(), deleted.withUndone().names())
        // The place in the list doesn't change with the numbers.
        assertEquals(listOf(1, 2), deleted.logOf(1)!!.sets.map { it.setNumber })
    }

    @Test
    fun `the undo bar names the set as it was in the list`() {
        assertEquals("Warm-up 2 deleted", workout.withDeletedSet(1, 1).undoText())
        assertEquals("Set 1 deleted", workout.withDeletedSet(1, 2).undoText())
        assertEquals("Warm-up 3 removed", workout.withoutRow(1, "row 3", null).undoText())
        assertEquals("Set 2 removed", workout.withoutRow(1, "row 4", null).undoText())
        assertEquals("Set 1 logged", workout.undoText(TickedSet(1, setMs = 3)))
    }

    @Test
    fun `a video gets the place in the list and its own number`() {
        val filmed = workout.setPlaceAt(1, 3, nextRow = "row 4")!! // it goes above the open warm-up
        assertEquals(3, filmed.index)
        assertEquals("set 2 of 2", filmed.number.ofTotal)
        assertEquals(SetPlace(workout.setTypesOf(1), 2), workout.placeOfAnalysis(9))
        assertNull(workout.placeOfAnalysis(10))
        assertNull(workout.setPlaceAt(1, 5))
    }

    @Test
    fun `a row shows its letter, and the set still counts`() {
        val types = listOf(SetType.WARMUP, SetType.TOP_SET, SetType.BACKOFF, SetType.DROP, SetType.WORK, SetType.WORK)
        val numbers = setNumbers(types)
        assertEquals(listOf("W", "T", "2", "D", "4", "F"), types.mapIndexed { i, type -> rowLabel(numbers[i], type, isFailure = i == 5) })
    }
}

package com.saiyanstrong.presentation.screens.workout

import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.ExerciseCategory
import com.saiyanstrong.domain.model.ExerciseLog
import com.saiyanstrong.domain.model.SetLog
import com.saiyanstrong.domain.model.TargetLoad
import com.saiyanstrong.domain.model.TemplateSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActiveWorkoutUiStateTest {

    private fun exercise(id: Int) = Exercise(id, "Exercise $id", ExerciseCategory.SQUAT, emptyList(), emptyList(), "", "")
    private fun log(id: Int, sets: Int, group: Int? = 1) =
        ExerciseLog(exercise = exercise(id), sets = List(sets) { SetLog(setNumber = it + 1, weightKg = 50.0, reps = 5) }, orderIndex = id - 1, supersetGroup = group)

    private fun planned(firstSets: Int, secondSets: Int, secondLeft: Int) = ActiveWorkoutUiState(
        exerciseLogs = listOf(log(1, firstSets), log(2, secondSets)),
        pendingSetCounts = mapOf(1 to 1, 2 to secondLeft), plannedSets = mapOf(1 to emptyList(), 2 to emptyList())
    )

    @Test
    fun `rest waits for the last exercise of a superset`() {
        assertFalse(planned(firstSets = 1, secondSets = 0, secondLeft = 3).startsRestAfter(1))
        assertTrue(planned(firstSets = 1, secondSets = 1, secondLeft = 2).startsRestAfter(2))
    }

    @Test
    fun `rest starts when the plan has no partner set left`() {
        assertTrue(planned(firstSets = 4, secondSets = 3, secondLeft = 0).startsRestAfter(1))
    }

    @Test
    fun `without a plan the partner always comes next, even with no open row`() {
        assertFalse(planned(firstSets = 2, secondSets = 1, secondLeft = 0).copy(plannedSets = emptyMap()).startsRestAfter(1))
    }

    @Test
    fun `an exercise on its own always starts the rest`() {
        assertTrue(ActiveWorkoutUiState(exerciseLogs = listOf(log(1, 1, null), log(2, 0, null))).startsRestAfter(1))
    }

    @Test
    fun `replacing keeps the plan but drops a fixed kg`() {
        val targets = listOf(
            TemplateSet(repsMin = 5, loadMode = TargetLoad.KG, targetKg = 100.0),
            TemplateSet(repsMin = 8, loadMode = TargetLoad.PERCENT, targetPercent = 80.0)
        )
        val state = ActiveWorkoutUiState(
            exerciseLogs = listOf(log(1, 0), log(2, 0)), pendingSetCounts = mapOf(1 to 2), plannedSets = mapOf(1 to planSets(targets, 200.0, 2.5))
        ).withReplaced(1, exercise(3), maxKg = 100.0, previousSets = emptyList())

        assertEquals(listOf(3, 2), state.exerciseLogs.map { it.exercise.id })
        assertEquals(listOf(1, 1), state.exerciseLogs.map { it.supersetGroup })
        assertEquals(2, state.pendingSetCounts[3])
        assertEquals(listOf(null, 80.0), state.plannedSets.getValue(3).map { it.weightKg })
        assertEquals(TargetLoad.NONE, state.plannedSets.getValue(3).first().target.loadMode)
    }

    @Test
    fun `an exercise with logged sets, or one already in the workout, can't be swapped in`() {
        val state = ActiveWorkoutUiState(exerciseLogs = listOf(log(1, 1), log(2, 0)))
        assertEquals(state, state.withReplaced(1, exercise(3), null, emptyList()))
        assertEquals(state, state.withReplaced(2, exercise(1), null, emptyList()))
    }
}

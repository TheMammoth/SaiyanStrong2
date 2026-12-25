package com.saiyanstrong.presentation.screens.workout

import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.ExerciseCategory
import com.saiyanstrong.domain.model.ExerciseLog
import com.saiyanstrong.domain.model.OpenRow
import com.saiyanstrong.domain.model.SetLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OpenExercisesTest {

    /** [groups] = the superset of each exercise; ids from 1, one open row each. */
    private fun workout(vararg groups: Int?) = ActiveWorkoutUiState(
        exerciseLogs = groups.mapIndexed { index, group ->
            ExerciseLog(
                exercise = Exercise(index + 1, "", ExerciseCategory.SQUAT, emptyList(), emptyList(), "", ""),
                sets = emptyList(), orderIndex = index, supersetGroup = group
            )
        },
        openRows = groups.indices.associate { it + 1 to listOf(OpenRow(rowKey(0))) }
    )

    private fun ActiveWorkoutUiState.allRowsDone(vararg ids: Int) = copy(openRows = openRows + ids.map { it to emptyList() })
    private fun ActiveWorkoutUiState.openIds() =
        workoutSupersets.blocks(exerciseLogs).filter { isOpen(it) }.flatten().map { it.exercise.id }

    @Test
    fun `up to three exercises are all open`() {
        assertEquals(listOf(1, 2, 3), workout(null, null, null).withFirstOpen().openIds())
        assertEquals(listOf(1), workout(null, null, null, null).withFirstOpen().openIds())
    }

    @Test
    fun `working on one closes the others, a superset opens as a whole`() {
        val state = workout(null, 1, 1, null).withFirstOpen()
        assertEquals(listOf(2, 3), state.workingOn(3).openIds())
        assertEquals(listOf(4), state.workingOn(3).workingOn(4).openIds())
    }

    @Test
    fun `a tap opens one more`() = assertEquals(listOf(1, 4), workout(null, null, null, null).withFirstOpen().withOpened(4).openIds())

    @Test
    fun `when all sets are done the next one with sets left opens too`() {
        val state = workout(null, null, null, null).allRowsDone(1, 2).workingOn(1)
        assertEquals(listOf(1, 3), state.openIds())
        assertEquals(1, state.currentExerciseId)
        assertEquals(listOf(3), state.workingOn(3).openIds())
    }

    @Test
    fun `the last one done goes back to one that was skipped, and nothing opens when all are done`() {
        assertEquals(listOf(2, 4), workout(null, null, null, null).allRowsDone(1, 3, 4).workingOn(4).openIds())
        assertEquals(listOf(4), workout(null, null, null, null).allRowsDone(1, 2, 3, 4).workingOn(4).openIds())
    }

    @Test
    fun `a superset is done when all its exercises are`() {
        assertEquals(listOf(1, 2), workout(1, 1, null, null).allRowsDone(1).workingOn(1).openIds())
        assertEquals(listOf(1, 2, 3), workout(1, 1, null, null).allRowsDone(1, 2).workingOn(2).openIds())
    }

    @Test
    fun `coming back opens the exercise with the newest set`() {
        val set = SetLog(setNumber = 1, weightKg = 100.0, reps = 5, timestampMs = 10)
        val state = workout(null, null, null, null).withSets(1) { listOf(set) }.withSets(3) { listOf(set.copy(timestampMs = 20)) }
        assertEquals(3, state.withFirstOpen().currentExerciseId)
        assertEquals(2, state.withFirstOpen().currentBlock())
        assertEquals(-1, ActiveWorkoutUiState().withFirstOpen().currentBlock())
    }

    @Test
    fun `the line of a closed exercise`() {
        assertEquals("2 of 4 sets done", closedLine(2, 2, "3 × 5", "Last time"))
        assertEquals("1 set done", closedLine(1, 0, null, null))
        assertEquals("3 sets done", closedLine(3, 0, null, null))
        assertEquals("3 × 5", closedLine(0, 3, "3 × 5", "Last time"))
        assertEquals("Last time", closedLine(0, 1, null, "Last time"))
        assertNull(closedLine(0, 1, null, null))
    }
}

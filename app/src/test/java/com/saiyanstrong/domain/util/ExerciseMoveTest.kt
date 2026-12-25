package com.saiyanstrong.domain.util

import com.saiyanstrong.domain.model.SetLog
import com.saiyanstrong.domain.usecase.CalculatePowerLevelUseCase
import org.junit.Assert.assertEquals
import org.junit.Test

class ExerciseMoveTest {

    private val squat = 1
    private val bench = 3

    private fun exercise(exerciseId: Int, vararg setIds: Long, group: Int? = null) =
        LoggedExercise(id = exerciseId * 10L, exerciseId = exerciseId, supersetGroup = group, setIds = setIds.toList())

    private fun new(exerciseId: Int, vararg setIds: Long, group: Int? = null) = exercise(exerciseId, *setIds, group = group).copy(id = 0)

    @Test
    fun `one saved video of a squat becomes a bench press`() {
        assertEquals(listOf(new(bench, 7)), ExerciseMove.move(listOf(exercise(squat, 7)), setOf(7), bench))
    }

    @Test
    fun `only this set gets its own place after the old exercise`() {
        val workout = listOf(exercise(squat, 1, 2, 3, 4), exercise(5, 9))
        assertEquals(listOf(exercise(squat, 1, 3, 4), new(bench, 2), exercise(5, 9)), ExerciseMove.move(workout, setOf(2), bench))
    }

    @Test
    fun `all sets take the place of the old exercise`() {
        val workout = listOf(exercise(5, 9), exercise(squat, 1, 2), exercise(6, 8))
        assertEquals(listOf(exercise(5, 9), new(bench, 1, 2), exercise(6, 8)), ExerciseMove.move(workout, setOf(1, 2), bench))
    }

    @Test
    fun `sets go to the end of an exercise the workout already has`() {
        val workout = listOf(exercise(bench, 5, 6), exercise(squat, 1, 2))
        assertEquals(listOf(exercise(bench, 5, 6, 2), exercise(squat, 1)), ExerciseMove.move(workout, setOf(2), bench))
        assertEquals(listOf(exercise(bench, 5, 6, 1, 2)), ExerciseMove.move(workout, setOf(1, 2), bench))
    }

    @Test
    fun `moving a set there and back gives the same exercises`() {
        val there = ExerciseMove.move(listOf(exercise(squat, 1, 2)), setOf(2), bench).map { it.copy(id = it.exerciseId * 10L) }
        assertEquals(listOf(exercise(squat, 1, 2)), ExerciseMove.move(there, setOf(2), squat))
    }

    @Test
    fun `a superset with one exercise left ends`() {
        val workout = listOf(exercise(squat, 1, group = 1), exercise(bench, 5, group = 1))
        assertEquals(listOf(exercise(bench, 5, 1)), ExerciseMove.move(workout, setOf(1), bench))
    }

    @Test
    fun `a superset stays together`() {
        val workout = listOf(exercise(squat, 1, 2, group = 1), exercise(5, 9, group = 1))
        // One set: behind the superset, not in the middle of it.
        assertEquals(
            listOf(exercise(squat, 1, group = 1), exercise(5, 9, group = 1), new(bench, 2)), ExerciseMove.move(workout, setOf(2), bench)
        )
        // All sets: the exercise itself was wrong, so the new one is in the superset.
        assertEquals(listOf(new(bench, 1, 2, group = 1), exercise(5, 9, group = 1)), ExerciseMove.move(workout, setOf(1, 2), bench))
    }

    @Test
    fun `an exercise whose sets were deleted earlier stays`() {
        val workout = listOf(exercise(5), exercise(squat, 1))
        assertEquals(listOf(exercise(5), new(bench, 1)), ExerciseMove.move(workout, setOf(1), bench))
    }

    @Test
    fun `nothing to move changes nothing`() {
        val workout = listOf(exercise(bench, 1))
        assertEquals(workout, ExerciseMove.move(workout, setOf(1), bench))
        assertEquals(workout, ExerciseMove.move(workout, setOf(99), squat))
    }

    @Test
    fun `power doesn't depend on which exercise a set belongs to`() {
        val power = CalculatePowerLevelUseCase()
        val sets = listOf(140.0 to 4, 102.5 to 8, 180.0 to 1).mapIndexed { i, (kg, reps) -> SetLog(setNumber = i + 1, weightKg = kg, reps = reps) }
        assertEquals(power.sessionPowerGained(sets), power.sessionPowerGained(sets.take(1)) + power.sessionPowerGained(sets.drop(1)))
    }
}

package com.saiyanstrong.domain.util

import com.saiyanstrong.data.local.seed.ExerciseSeeder
import com.saiyanstrong.domain.model.BuiltInProgram
import com.saiyanstrong.domain.model.ProgramPosition
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.model.TargetLoad
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Checks the real library file. */
class BuiltInProgramPlannerTest {

    private val library = Json.decodeFromString<List<BuiltInProgram>>(File("src/main/assets/programs/library.json").readText())

    private fun daysOf(key: String) = library.first { it.key == key }.let { program ->
        BuiltInProgramPlanner.days(program, program.startKg.associate { it.id to it.kg }, emptyMap())
    }

    @Test
    fun `every program has each day once`() = library.forEach { program ->
        val expected = (1..program.weeks).flatMap { week -> (1..program.daysPerWeek).map { ProgramPosition(week, it) } }
        assertEquals(program.key, expected, daysOf(program.key).map { it.position })
    }

    @Test
    fun `every exercise exists and is once in a day`() {
        val knownIds = ExerciseSeeder.DATA.map { it.id }.toSet()
        library.forEach { program ->
            assertTrue((program.startKg.map { it.id } + program.maxExerciseIds).all { it in knownIds })
            program.days.forEach { day ->
                val ids = day.exercises.map { it.id }
                assertTrue("${program.key} ${day.name}", ids.all { it in knownIds } && ids.distinct().size == ids.size)
            }
        }
    }

    @Test
    fun `every set has a load`() = library.forEach { program ->
        assertTrue(program.key, daysOf(program.key).flatMap { it.exercises }.flatMap { it.sets }.none { it.loadMode == TargetLoad.NONE })
    }

    @Test
    fun `first steps uses the typed kg and goes up`() {
        val deadlift = daysOf("first_steps").first().exercises.first { it.exerciseId == 2 }
        assertEquals(listOf(40.0), deadlift.sets.map { it.targetKg })
        assertEquals(5.0, deadlift.progressionKg!!, 0.0)
    }

    @Test
    fun `upper lower has a top set and back-offs from it`() {
        val squat = daysOf("upper_lower_rpe").first().exercises.first()
        assertEquals(listOf(SetType.TOP_SET, SetType.BACKOFF, SetType.BACKOFF, SetType.BACKOFF), squat.sets.map { it.setType })
        assertEquals(TargetLoad.TOP_SET_PERCENT, squat.sets.last().loadMode)
    }
}

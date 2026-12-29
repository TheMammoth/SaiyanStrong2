package com.zudon.app.domain.util

import com.zudon.app.domain.model.BodyWeightLog
import com.zudon.app.domain.model.Exercise
import com.zudon.app.domain.model.ExerciseCategory
import com.zudon.app.domain.model.ExerciseLog
import com.zudon.app.domain.model.ExerciseMechanics
import com.zudon.app.domain.model.RomResult
import com.zudon.app.domain.model.RomSource
import com.zudon.app.domain.model.SetLog
import com.zudon.app.domain.model.SetType
import com.zudon.app.domain.model.SetType.BACKOFF
import com.zudon.app.domain.model.SetType.DROP
import com.zudon.app.domain.model.SetType.TOP_SET
import com.zudon.app.domain.model.SetType.WARMUP
import com.zudon.app.domain.model.SetType.WORK
import com.zudon.app.domain.usecase.CalculatePowerLevelUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SetNumbersTest {

    private fun names(vararg types: SetType) = setNumbers(types.toList()).map { it.name }

    @Test
    fun `only work sets`() = assertEquals(listOf("Set 1", "Set 2", "Set 3"), names(WORK, WORK, WORK))

    @Test
    fun `the first set after the warm-ups is 1`() = assertEquals(listOf("Warm-up 1", "Warm-up 2", "Set 1", "Set 2"), names(WARMUP, WARMUP, WORK, WORK))

    @Test
    fun `a warm-up in between doesn't move the work sets`() = assertEquals(listOf("Set 1", "Warm-up 1", "Set 2"), names(WORK, WARMUP, WORK))

    @Test
    fun `only warm-ups, and nothing`() {
        assertEquals(listOf("Warm-up 1", "Warm-up 2"), names(WARMUP, WARMUP))
        assertEquals(emptyList<String>(), names())
    }

    @Test
    fun `top, back-off and drop sets count like work sets`() =
        assertEquals(listOf("Warm-up 1", "Set 1", "Set 2", "Set 3", "Set 4"), names(WARMUP, TOP_SET, BACKOFF, DROP, WORK))

    @Test
    fun `of counts only the same kind`() {
        val numbers = setNumbers(listOf(WARMUP, WARMUP, TOP_SET, WORK, WORK))
        assertEquals("warm-up 2 of 2", numbers[1].ofTotal)
        assertEquals("set 1 of 3", numbers[2].ofTotal)
    }

    @Test
    fun `another type changes the numbers of all sets`() {
        val place = SetPlace(listOf(WARMUP, WORK, WORK), 1)
        assertEquals(SetNumber(1, 2, isWarmup = false), place.number)
        assertEquals(SetNumber(2, 2, isWarmup = true), place.withType(WARMUP).number)
        assertEquals(SetNumber(1, 1, isWarmup = false), place.withType(WARMUP).copy(index = 2).number)
    }

    @Test
    fun `a place survives its route`() {
        val place = SetPlace(listOf(WARMUP, TOP_SET, WORK), 2)
        assertEquals("2.WARMUP.TOP_SET.WORK", place.toRoute())
        assertEquals(place, SetPlace.fromRoute(place.toRoute()))
        listOf(null, "", "x.WORK", "1.WORK", "-1.WORK", "0").forEach { assertNull(SetPlace.fromRoute(it)) }
    }

    /** Fixed numbers, worked out by hand: they must not change with the way sets are numbered. */
    @Test
    fun `warm-ups still count in kJ, tonnage, power and the number of sets`() {
        val exercise = Exercise(1, "Squat", ExerciseCategory.SQUAT, emptyList(), emptyList(), "", "")
        val sets = listOf(WARMUP to 60.0, WARMUP to 100.0, TOP_SET to 200.0, WORK to 160.0).mapIndexed { i, (type, kg) ->
            SetLog(setNumber = i + 1, weightKg = kg, reps = 5, setType = type, timestampMs = 0)
        }
        val context = WorkContext(
            mapOf(1 to ExerciseMechanics(1, "Squat", bodyFraction = 0.8)), mapOf(1 to RomResult(60.0, RomSource.TAPE, false)), listOf(BodyWeightLog(1, 0, 100.0))
        )
        val summary = WorkSummary.of(listOf(ExerciseLog(1, exercise, sets, 0)), context)
        // (60 + 100 + 200 + 160 + 4 × 80 kg of the body) × 9.81 × 0.6 m × 5 reps = 24.72 kJ
        assertEquals(24.7212, summary.kilojoules!!, 0.001)
        assertEquals(2_600.0, summary.tonnageKg, 1e-9)
        assertEquals(4, summary.sets)
        assertEquals(2, summary.hardSets)
        // 300, 500, 1000 and 800 kg × 1.25 for 5 reps
        assertEquals(375 + 625 + 1_250 + 1_000, CalculatePowerLevelUseCase().sessionPowerGained(sets))
    }
}

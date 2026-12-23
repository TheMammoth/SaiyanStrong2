package com.saiyanstrong.domain

import com.saiyanstrong.domain.model.BodyWeightLog
import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.ExerciseCategory
import com.saiyanstrong.domain.model.ExerciseLog
import com.saiyanstrong.domain.model.ExerciseMechanics
import com.saiyanstrong.domain.model.MechanicsType
import com.saiyanstrong.domain.model.Muscle
import com.saiyanstrong.domain.model.RomResult
import com.saiyanstrong.domain.model.RomSource
import com.saiyanstrong.domain.model.SetLog
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.util.TrainingWeek
import com.saiyanstrong.domain.util.WorkContext
import com.saiyanstrong.domain.util.WorkSummary
import com.saiyanstrong.util.WorkFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class WorkSummaryTest {
    private fun exercise(id: Int, name: String) =
        Exercise(id, name, ExerciseCategory.SQUAT, emptyList(), emptyList(), "", "")
    private fun set(kg: Double, reps: Int, type: SetType = SetType.WORK, atMs: Long = 0) =
        SetLog(setNumber = 1, weightKg = kg, reps = reps, setType = type, timestampMs = atMs)
    private val context = WorkContext(
        mechanics = mapOf(
            1 to ExerciseMechanics(1, "Squat", bodyFraction = 0.8, muscles = mapOf(Muscle.QUADS to 1.0, Muscle.ADDUCTORS to 0.5)),
            2 to ExerciseMechanics(2, "Calf raise", bodyFraction = 0.97, muscles = mapOf(Muscle.CALVES to 1.0)),
            3 to ExerciseMechanics(3, "Plank", type = MechanicsType.ISOMETRIC, muscles = mapOf(Muscle.ABS to 1.0)),
            4 to ExerciseMechanics(4, "Unmeasured")
        ),
        roms = mapOf(1 to RomResult(60.0, RomSource.TAPE, false), 2 to RomResult(9.0, RomSource.DEFAULT, true)),
        bodyweights = listOf(BodyWeightLog(1, 0, 100.0), BodyWeightLog(2, 1_000, 50.0))
    )

    @Test fun `adds work, hard sets and tonnage`() {
        val s = WorkSummary.of(
            listOf(
                ExerciseLog(1, exercise(2, "Calf raise"), listOf(set(200.0, 20)), 0),
                ExerciseLog(2, exercise(1, "Squat"), listOf(set(200.0, 5), set(200.0, 5, SetType.WARMUP)), 1),
                ExerciseLog(3, exercise(3, "Plank"), listOf(set(0.0, 1)), 2),
                ExerciseLog(4, exercise(4, "Unmeasured"), listOf(set(50.0, 10)), 3)
            ), context
        )
        assertEquals(8.24 * 2 + 5.24, s.kilojoules!!, 0.02)
        assertTrue(s.estimated)
        assertEquals(1, s.missingSets) // the plank has no work by nature, so it isn't "missing"
        assertEquals(5, s.sets)
        assertEquals(4, s.hardSets)
        assertEquals(6_500.0, s.tonnageKg, 1e-9)
        assertEquals(listOf("Squat", "Calf raise"), s.perLift.map { it.exerciseName })
        assertEquals(1.0, s.hardSetsByMuscle.getValue(Muscle.QUADS), 1e-9)
        assertEquals(0.5, s.hardSetsByMuscle.getValue(Muscle.ADDUCTORS), 1e-9)
    }

    @Test fun `no sets means no work value`() = assertNull(WorkSummary.of(emptyList(), context).kilojoules)

    @Test fun `uses the bodyweight closest to the set`() {
        assertEquals(100.0, context.bodyweightAt(400)!!, 1e-9)
        assertEquals(50.0, context.bodyweightAt(600)!!, 1e-9)
    }

    @Test fun `week runs Monday to Monday, also on a Sunday`() {
        val zone = ZoneId.of("Europe/Tirane")
        fun ms(day: Int, hour: Int) = LocalDateTime.of(2026, 12, day, hour, 0).atZone(zone).toInstant().toEpochMilli()
        val week = TrainingWeek.of(ms(27, 20), zone = zone)
        assertEquals(ms(21, 0), week.startMs)
        assertEquals(ms(28, 0), week.endMs)
        assertEquals(ms(14, 0), TrainingWeek.of(ms(21, 0), weeksAgo = 1, zone = zone).startMs)
    }

    @Test fun `formats work`() {
        assertEquals("8.2 kJ", WorkFormatter.format(8.24))
        assertEquals("≈ 312 kJ", WorkFormatter.format(312.4, estimated = true))
        assertEquals("7.5", WorkFormatter.formatSets(7.5))
    }
}

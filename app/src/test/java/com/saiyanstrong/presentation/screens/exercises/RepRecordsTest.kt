package com.saiyanstrong.presentation.screens.exercises

import com.saiyanstrong.domain.model.ExerciseSetHistory
import com.saiyanstrong.domain.model.SetType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RepRecordsTest {
    private fun set(weightKg: Double, reps: Int, dateMs: Long = 0, type: SetType = SetType.WORK) =
        ExerciseSetHistory(0, dateMs, dateMs, weightKg, reps, isFailure = false, setType = type)

    private fun records(vararg sets: ExerciseSetHistory) = repRecordsOf(sets.toList()) { kg, reps -> kg * reps }

    @Test
    fun `the heaviest set for every number of reps, also above 10, without warm-ups`() {
        val records = records(set(100.0, 5), set(110.0, 5, dateMs = 7), set(60.0, 12), set(250.0, 1), set(120.0, 8, type = SetType.WARMUP))
        assertEquals(listOf(1 to 250.0, 5 to 110.0, 12 to 60.0), records.map { it.reps to it.weightKg })
        assertEquals(7L, records[1].dateMs)
    }

    @Test
    fun `the best single is a set of one rep, never an estimate`() {
        assertEquals(250.0, ExerciseDetailUiState(repMaxRecords = records(set(250.0, 1), set(240.0, 5))).bestSingle!!.weightKg, 0.0)
        assertNull(ExerciseDetailUiState(repMaxRecords = records(set(240.0, 5))).bestSingle)
    }
}

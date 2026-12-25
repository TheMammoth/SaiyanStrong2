package com.saiyanstrong.presentation.screens.exercises

import com.saiyanstrong.domain.model.ExerciseSetHistory
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.usecase.EstimateOneRepMaxUseCase
import com.saiyanstrong.presentation.screens.workout.text
import org.junit.Assert.assertEquals
import org.junit.Test

class ExerciseProgressTest {

    private fun set(sessionId: Long, kg: Double, reps: Int, type: SetType = SetType.WORK) =
        ExerciseSetHistory(setLogId = 0, dateMs = sessionId * 1_000, sessionId = sessionId, weightKg = kg, reps = reps, isFailure = false, setType = type)

    @Test
    fun `best numbers come from all sets, one point per workout`() {
        val progress = progressOf(listOf(set(2, 250.0, 1), set(1, 220.0, 6), set(1, 230.0, 1)), EstimateOneRepMaxUseCase()::execute)
        assertEquals(264.0, progress.bestE1RmKg, 1e-9)
        assertEquals(250.0, progress.bestWeightKg, 1e-9)
        assertEquals(listOf(1_000L, 2_000L), progress.e1RmChart.map { it.dateMs })
        assertEquals(ExerciseProgress(), progressOf(emptyList(), EstimateOneRepMaxUseCase()::execute))
    }

    @Test
    fun `the last three times, newest first, without warm-ups and with equal sets in one`() {
        val history = listOf(
            set(1, 200.0, 5), set(2, 210.0, 5), set(3, 235.0, 2),
            set(4, 140.0, 5, SetType.WARMUP), set(4, 250.0, 1, SetType.TOP_SET), set(4, 220.0, 4), set(4, 220.0, 4), set(4, 220.0, 4)
        )
        val times = lastTimes(history)
        assertEquals(listOf(4_000L, 3_000L, 2_000L), times.map { it.dateMs })
        assertEquals(listOf(EqualSets(250.0, 1, 1), EqualSets(220.0, 4, 3)), times.first().sets)
        assertEquals(listOf("250 × 1", "220 × 4 (3 sets)"), times.first().sets.map { it.text() })
    }

    @Test
    fun `a workout with only warm-ups isn't one of them`() =
        assertEquals(emptyList<EarlierTime>(), lastTimes(listOf(set(1, 60.0, 5, SetType.WARMUP))))

    @Test
    fun `a set without kg shows its reps`() = assertEquals(listOf("12 reps (2 sets)", "1 rep"), listOf(EqualSets(0.0, 12, 2), EqualSets(0.0, 1, 1)).map { it.text() })
}

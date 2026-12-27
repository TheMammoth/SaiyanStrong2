package com.zudon.app.domain.util

import com.zudon.app.domain.model.ExerciseSetHistory
import com.zudon.app.domain.model.SetLog
import com.zudon.app.domain.model.SetType
import com.zudon.app.domain.usecase.EstimateOneRepMaxUseCase
import com.zudon.app.domain.usecase.ExerciseMax
import com.zudon.app.domain.usecase.LiftMax
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OneRmSetsTest {

    private fun set(kg: Double, reps: Int, type: SetType = SetType.WORK) = SetLog(setNumber = 1, weightKg = kg, reps = reps, setType = type)
    private fun earlier(kg: Double, reps: Int, dateMs: Long = 1) =
        ExerciseSetHistory(setLogId = dateMs, dateMs = dateMs, sessionId = dateMs, weightKg = kg, reps = reps, isFailure = false)

    @Test
    fun `today is the best ticked set, with the formula of the targets`() {
        val estimateKg = EstimateOneRepMaxUseCase().execute(150.0, 6)
        assertEquals(OneRm(estimateKg, isEstimated = true), OneRmSets.today(listOf(set(140.0, 5), set(150.0, 6), set(170.0, 1))))
    }

    @Test
    fun `a single is really lifted`() {
        assertEquals(OneRm(185.0, isEstimated = false), OneRmSets.today(listOf(set(150.0, 6), set(185.0, 1))))
        // 150 × 6 is 180 too.
        assertEquals(OneRm(180.0, isEstimated = false), OneRmSets.today(listOf(set(150.0, 6), set(180.0, 1))))
    }

    @Test
    fun `10 reps count, 11 don't`() {
        assertEquals(EstimateOneRepMaxUseCase().execute(100.0, 10), OneRmSets.today(listOf(set(100.0, 10)))!!.kg, 0.0)
        assertNull(OneRmSets.today(listOf(set(100.0, 11))))
    }

    @Test
    fun `no number from warm-ups, sets without kg or reps, or no sets`() {
        assertNull(OneRmSets.today(listOf(set(100.0, 5, SetType.WARMUP), set(0.0, 5), set(100.0, 0))))
        assertNull(OneRmSets.today(emptyList()))
    }

    @Test
    fun `the set behind a max is the newest one that gives it`() {
        val history = listOf(earlier(150.0, 6, dateMs = 1), earlier(150.0, 6, dateMs = 3), earlier(140.0, 5, dateMs = 4))
        assertEquals(3L, OneRmSets.behind(180.0, history)!!.dateMs)
        assertEquals(1, OneRmSets.behind(180.0, history + earlier(180.0, 1, dateMs = 3))!!.reps)
        assertNull(OneRmSets.behind(181.0, history))
    }

    @Test
    fun `a typed max and a single are no estimate`() {
        assertEquals(OneRm(180.0, isEstimated = true), LiftMax(ExerciseMax(180.0, null), earlier(150.0, 6)).oneRm)
        assertEquals(OneRm(180.0, isEstimated = false), LiftMax(ExerciseMax(180.0, null), earlier(180.0, 1)).oneRm)
        assertEquals(OneRm(200.0, isEstimated = false), LiftMax(ExerciseMax(180.0, 200.0), earlier(150.0, 6)).oneRm)
        assertNull(LiftMax(ExerciseMax(null, null)).oneRm)
    }
}

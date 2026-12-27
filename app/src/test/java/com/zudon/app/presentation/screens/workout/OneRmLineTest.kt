package com.zudon.app.presentation.screens.workout

import com.zudon.app.domain.model.Exercise
import com.zudon.app.domain.model.ExerciseCategory
import com.zudon.app.domain.model.ExerciseSetHistory
import com.zudon.app.domain.model.OpenRow
import com.zudon.app.domain.model.SetLog
import com.zudon.app.domain.usecase.ExerciseMax
import com.zudon.app.domain.usecase.LiftMax
import com.zudon.app.domain.util.OneRm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OneRmLineTest {

    private val lift = Exercise(1, "Deadlift", ExerciseCategory.HINGE, emptyList(), emptyList(), "", "")
    private val max = LiftMax(ExerciseMax(autoKg = 180.0, fixedKg = null), earlier(150.0, 6))
    private fun earlier(kg: Double, reps: Int) =
        ExerciseSetHistory(setLogId = 1, dateMs = 1, sessionId = 1, weightKg = kg, reps = reps, isFailure = false)
    private fun set(kg: Double, reps: Int, atMs: Long = 1) = SetLog(setNumber = 1, weightKg = kg, reps = reps, timestampMs = atMs)
    private fun OneRmLine.plainText() = text().text.replace('\u00A0', ' ')
    private fun estimate(kg: Double) = OneRm(kg, isEstimated = true)

    @Test
    fun `the line with and without today`() {
        assertEquals("1RM ~180 kg", OneRmLine(estimate(180.0), null).plainText())
        assertEquals("1RM 180 kg", OneRmLine(OneRm(180.0, isEstimated = false), null).plainText())
        assertEquals("1RM ~180 kg, today ~176", OneRmLine(estimate(180.0), estimate(176.0)).plainText())
        assertEquals("1RM ~180 kg, today 185 ▲", OneRmLine(estimate(180.0), OneRm(185.0, isEstimated = false)).plainText())
        assertEquals("1RM today ~100 kg", OneRmLine(null, estimate(100.0)).plainText())
    }

    @Test
    fun `it can only break before today`() {
        assertEquals(1, OneRmLine(estimate(180.0), estimate(185.0)).text().text.count { it == ' ' })
    }

    @Test
    fun `only better than before is bold`() {
        val better = OneRmLine(estimate(180.0), estimate(185.0))
        assertTrue(better.isBetter)
        assertEquals("today ~185 ▲", better.text().run { spanStyles.single().let { text.substring(it.start, it.end) } }.replace('\u00A0', ' '))
        assertFalse(OneRmLine(estimate(180.0), estimate(180.0)).isBetter)
        assertFalse("the first time beats nothing", OneRmLine(null, estimate(180.0)).isBetter)
    }

    @Test
    fun `nothing without a number, or for a hold`() {
        assertNull(oneRmLine(max = null, listOf(set(100.0, 5))))
        assertNull(oneRmLine(LiftMax(ExerciseMax(null, null)), emptyList()))
        assertNull(oneRmLine(LiftMax(ExerciseMax(null, null)), listOf(set(100.0, 11))))
    }

    @Test
    fun `today follows a tick, a change and an untick`() {
        fun ActiveWorkoutUiState.todayKg() = oneRmLine(max, logOf(1)!!.sets)?.today?.kg
        val open = ActiveWorkoutUiState().withAdded(lift, emptyList(), null, null, emptyList()).withRows(1) { listOf(OpenRow(rowKey(0))) }
        assertNull(open.todayKg())
        val ticked = open.withTicked(1, open.rowsOf(1).first(), set(150.0, 1, atMs = 5))
        assertEquals(150.0, ticked.todayKg()!!, 0.0)
        assertEquals(155.0, ticked.withSet(1, 0) { it.copy(weightKg = 155.0) }.todayKg()!!, 0.0)
        assertNull(ticked.withUnticked(1, setMs = 5, rowKey = rowKey(0), style = null).todayKg())
    }

    @Test
    fun `the progress sheet says where the number comes from`() {
        assertEquals("1RM ~180 kg. Estimated from your best set of the last 90 days: 150 kg × 6.", max.sourceText())
        assertEquals("1RM 180 kg. Your best single of the last 90 days.", max.copy(bestSet = earlier(180.0, 1)).sourceText())
        assertEquals("1RM 200 kg. The max you typed.", LiftMax(ExerciseMax(180.0, 200.0), earlier(150.0, 6)).sourceText())
        assertNull(LiftMax(ExerciseMax(null, null)).sourceText())
    }
}

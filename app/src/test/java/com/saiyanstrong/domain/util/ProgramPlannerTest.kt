package com.saiyanstrong.domain.util

import com.saiyanstrong.domain.model.ProgramPosition
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.model.TargetLoad
import com.saiyanstrong.domain.model.TemplateExercise
import com.saiyanstrong.domain.model.TemplateSet
import com.saiyanstrong.domain.model.WeekChange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProgramPlannerTest {

    private fun changed(change: WeekChange, vararg sets: TemplateSet): List<TemplateSet> =
        ProgramPlanner.change(listOf(TemplateExercise(1, sets = sets.toList())), change).single().sets

    private val percentSet = TemplateSet(repsMin = 5, loadMode = TargetLoad.PERCENT, targetPercent = 80.0)
    private val kgSet = TemplateSet(repsMin = 5, loadMode = TargetLoad.KG, targetKg = 100.0)
    private val rpeSet = TemplateSet(repsMin = 3, loadMode = TargetLoad.RPE, targetRpe = 9.5f)

    @Test
    fun `next goes through the week, then to the next week, then ends`() {
        assertEquals(ProgramPosition(1, 2), ProgramPlanner.next(ProgramPosition(1, 1), 2, 3))
        assertEquals(ProgramPosition(2, 1), ProgramPlanner.next(ProgramPosition(1, 3), 2, 3))
        assertNull(ProgramPlanner.next(ProgramPosition(2, 3), 2, 3))
    }

    @Test
    fun `previous is the way back`() {
        assertEquals(ProgramPosition(1, 3), ProgramPlanner.previous(ProgramPosition(2, 1), 3))
        assertEquals(ProgramPosition(2, 1), ProgramPlanner.previous(ProgramPosition(2, 2), 3))
        assertNull(ProgramPlanner.previous(ProgramPosition(1, 1), 3))
    }

    @Test
    fun `clamp keeps the position inside a shorter program`() {
        assertEquals(ProgramPosition(2, 3), ProgramPlanner.clamp(ProgramPosition(4, 5), 2, 3))
        assertEquals(ProgramPosition(1, 2), ProgramPlanner.clamp(ProgramPosition(1, 2), 2, 3))
    }

    @Test
    fun `each change touches only its own kind of target`() {
        val result = changed(WeekChange(percentPoints = 2.5, kg = 5.0, rpe = 1f), percentSet, kgSet, rpeSet)
        assertEquals(82.5, result[0].targetPercent!!, 1e-9)
        assertEquals(105.0, result[1].targetKg!!, 1e-9)
        assertEquals(10f, result[2].targetRpe!!, 1e-6f) // never over 10
    }

    @Test
    fun `warm-ups and percent of top set keep their load`() {
        val warmUp = kgSet.copy(setType = SetType.WARMUP)
        val backOff = TemplateSet(SetType.BACKOFF, 5, loadMode = TargetLoad.TOP_SET_PERCENT, targetPercent = 90.0)
        assertEquals(listOf(warmUp, backOff), changed(WeekChange(percentPoints = 5.0, kg = 5.0), warmUp, backOff))
    }

    @Test
    fun `a set is added after the last work set`() {
        val drop = kgSet.copy(setType = SetType.DROP)
        assertEquals(listOf(kgSet, kgSet, drop), changed(WeekChange(sets = 1), kgSet, drop))
    }

    @Test
    fun `the last work set is never removed`() {
        assertEquals(listOf(kgSet), changed(WeekChange(sets = -1), kgSet, kgSet))
        assertEquals(listOf(kgSet), changed(WeekChange(sets = -1), kgSet))
        assertEquals(emptyList<TemplateSet>(), changed(WeekChange(sets = 1)))
    }
}

package com.saiyanstrong.domain.util

import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.model.TargetLoad
import com.saiyanstrong.domain.model.TemplateSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TargetWeightCalculatorTest {

    private fun percent(value: Double) = TemplateSet(repsMin = 5, loadMode = TargetLoad.PERCENT, targetPercent = value)
    private fun weight(set: TemplateSet, maxKg: Double?, topSetKg: Double? = null, stepKg: Double = 2.5) =
        TargetWeightCalculator.weightKg(set, maxKg, topSetKg, stepKg)

    @Test
    fun `percent of max is rounded to the step`() {
        assertEquals(160.0, weight(percent(80.0), 200.0)!!, 1e-9)
        assertEquals(147.5, weight(percent(80.0), 183.5)!!, 1e-9)
        assertEquals(26.0, weight(percent(75.0), 34.0, stepKg = 2.0)!!, 1e-9)
    }

    @Test
    fun `rpe uses the chart, and the lowest reps of a range`() {
        val triple = TemplateSet(repsMin = 3, loadMode = TargetLoad.RPE, targetRpe = 8f)
        assertEquals(172.5, weight(triple, 200.0)!!, 1e-9)
        assertEquals(172.5, weight(triple.copy(repsMax = 6), 200.0)!!, 1e-9)
    }

    @Test
    fun `kg targets are not rounded and need no max`() {
        assertEquals(101.25, weight(TemplateSet(repsMin = 5, loadMode = TargetLoad.KG, targetKg = 101.25), null)!!, 1e-9)
    }

    @Test
    fun `no max or no load gives no weight`() {
        assertNull(weight(percent(80.0), null))
        assertNull(weight(TemplateSet(repsMin = 5), 200.0))
    }

    @Test
    fun `back-offs follow the planned top set`() {
        val sets = listOf(
            TemplateSet(repsMin = 5, setType = SetType.TOP_SET, loadMode = TargetLoad.PERCENT, targetPercent = 85.0),
            TemplateSet(repsMin = 5, setType = SetType.BACKOFF, loadMode = TargetLoad.TOP_SET_PERCENT, targetPercent = 90.0)
        )
        assertEquals(listOf(170.0, 152.5), TargetWeightCalculator.weightsKg(sets, 200.0, 2.5))
        assertEquals(listOf<Double?>(null), TargetWeightCalculator.weightsKg(sets.drop(1), 200.0, 2.5))
    }
}

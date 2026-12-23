package com.saiyanstrong.presentation.screens.workout

import com.saiyanstrong.domain.model.TargetLoad
import com.saiyanstrong.domain.model.SetLog
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.model.TemplateSet
import com.saiyanstrong.domain.model.toTemplateSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlannedSetTest {

    @Test
    fun `a logged set becomes a target with the same kg, reps and type`() {
        val target = SetLog(setNumber = 1, weightKg = 100.0, reps = 5, setType = SetType.TOP_SET).toTemplateSet()
        assertEquals(TemplateSet(SetType.TOP_SET, repsMin = 5, loadMode = TargetLoad.KG, targetKg = 100.0), target)
        assertEquals(100.0, target.startWeightKg()!!, 1e-9)
    }

    @Test
    fun `labels show reps and load`() {
        assertEquals("Target: 5 × 100 kg", TemplateSet(repsMin = 5, loadMode = TargetLoad.KG, targetKg = 100.0).targetLabel())
        assertEquals("Target: 8–12 @ RPE 8", TemplateSet(repsMin = 8, repsMax = 12, loadMode = TargetLoad.RPE, targetRpe = 8f).targetLabel())
        assertEquals("Target: 5+ × 80%", TemplateSet(repsMin = 5, isAmrap = true, loadMode = TargetLoad.PERCENT, targetPercent = 80.0).targetLabel())
        assertEquals("Target: 5 × 90% of top set", TemplateSet(repsMin = 5, loadMode = TargetLoad.TOP_SET_PERCENT, targetPercent = 90.0).targetLabel())
    }

    @Test
    fun `bodyweight and no load show only reps`() {
        assertEquals("Target: 10 reps", TemplateSet(repsMin = 10, loadMode = TargetLoad.KG, targetKg = 0.0).targetLabel())
        assertEquals("Target: 10 reps", TemplateSet(repsMin = 10).targetLabel())
        assertNull(TemplateSet(repsMin = 10).startWeightKg())
    }
}

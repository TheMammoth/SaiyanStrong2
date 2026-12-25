package com.saiyanstrong.presentation.screens.workout

import com.saiyanstrong.domain.model.OpenRow
import com.saiyanstrong.domain.model.SetLog
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.model.TargetLoad
import com.saiyanstrong.domain.model.TemplateSet
import com.saiyanstrong.domain.model.toTemplateSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenRowsTest {

    private val backOff = TemplateSet(SetType.BACKOFF, 5, loadMode = TargetLoad.TOP_SET_PERCENT, targetPercent = 90.0)
    private fun label(set: TemplateSet, maxKg: Double? = null) = planRows(listOf(set), maxKg, 2.5).single().targetLabel()

    @Test
    fun `a logged set becomes a target with the same kg, reps and type`() {
        val target = SetLog(setNumber = 1, weightKg = 100.0, reps = 5, setType = SetType.TOP_SET).toTemplateSet()
        assertEquals(TemplateSet(SetType.TOP_SET, repsMin = 5, loadMode = TargetLoad.KG, targetKg = 100.0), target)
        assertEquals(100.0, planRows(listOf(target), null, 2.5).single().weightKg!!, 1e-9)
    }

    @Test
    fun `labels show the plan and where the kg comes from`() {
        assertEquals("Target: 5 × 100 kg", label(TemplateSet(repsMin = 5, loadMode = TargetLoad.KG, targetKg = 100.0)))
        val percent = TemplateSet(repsMin = 5, isAmrap = true, loadMode = TargetLoad.PERCENT, targetPercent = 80.0)
        assertEquals("Target: 5+ × 80% · max 200 kg", label(percent, 200.0))
        assertEquals("Target: 5+ × 80% · no max yet", label(percent))
        val rpe = TemplateSet(repsMin = 3, repsMax = 5, loadMode = TargetLoad.RPE, targetRpe = 8f)
        assertEquals("Target: 3–5 @ RPE 8 · no max yet", label(rpe))
        assertEquals("Target: 5 × 90% of top set · log the top set first", label(backOff))
    }

    @Test
    fun `bodyweight and no load show only reps`() {
        assertEquals("Target: 10 reps", label(TemplateSet(repsMin = 10, loadMode = TargetLoad.KG, targetKg = 0.0)))
        assertEquals("Target: 10 reps", label(TemplateSet(repsMin = 10)))
        assertFalse(planRows(listOf(TemplateSet(repsMin = 10)), null, 2.5).single().isWeightMissing)
        assertTrue(planRows(listOf(backOff), null, 2.5).single().isWeightMissing)
    }

    @Test
    fun `only back-offs follow the lifted top set`() {
        val fixed = TemplateSet(repsMin = 5, loadMode = TargetLoad.KG, targetKg = 60.0)
        val rows = planRows(listOf(backOff, fixed), null, 2.5).afterTopSet(topSetKg = 200.0, stepKg = 2.5)
        assertEquals(listOf(180.0, 60.0), rows.map { it.weightKg })
    }

    @Test
    fun `the plan of an exercise in one line`() {
        val warmUp = TemplateSet(SetType.WARMUP, 8, loadMode = TargetLoad.KG, targetKg = 60.0)
        val byRpe = TemplateSet(repsMin = 5, loadMode = TargetLoad.RPE, targetRpe = 8f)
        val top = TemplateSet(SetType.TOP_SET, 3, loadMode = TargetLoad.KG, targetKg = 200.0)
        assertEquals("3 × 5 at RPE 8", listOf(warmUp, byRpe, byRpe, byRpe).targetLine())
        assertEquals("1 × 3 at 200 kg, 2 × 5 at 90% of top set", listOf(warmUp, top, backOff, backOff).targetLine())
        assertEquals("2 × 8–12", List(2) { TemplateSet(repsMin = 8, repsMax = 12) }.targetLine())
        assertEquals(null, listOf(warmUp).targetLine())
    }

    @Test
    fun `a row takes its rest and type from the plan`() {
        val rows = planRows(listOf(TemplateSet(SetType.TOP_SET, 3, restSec = 300), TemplateSet(repsMin = 5)), null, 2.5)
        assertEquals(listOf(300, null), rows.map { it.restSec })
        assertEquals(listOf(SetType.TOP_SET, SetType.WORK), rows.map { it.setType })
        assertEquals(listOf("row 0", "row 1"), rows.map { it.key })
    }

    @Test
    fun `an empty row has no target`() {
        assertEquals(null, OpenRow("row 0").targetLabel())
        assertFalse(OpenRow("row 0").isWeightMissing)
    }

    @Test
    fun `kg keep all their digits`() {
        assertEquals("100", 100.0.kgText())
        assertEquals("102.5", 102.5.kgText().replace(',', '.'))
        assertEquals("101.25", 101.25.kgText())
    }
}

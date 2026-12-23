package com.saiyanstrong.presentation.screens.template

import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.model.TargetLoad
import com.saiyanstrong.domain.model.TemplateSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SetTargetInputTest {

    private val input = SetTargetInput.of(TemplateSet(repsMin = 5))

    @Test
    fun `an unchanged set comes back the same`() {
        listOf(
            TemplateSet(repsMin = 5),
            TemplateSet(SetType.TOP_SET, 3, loadMode = TargetLoad.RPE, targetRpe = 8.5f, restSec = 180),
            TemplateSet(repsMin = 8, repsMax = 12, loadMode = TargetLoad.KG, targetKg = 70.0),
            TemplateSet(repsMin = 5, isAmrap = true, loadMode = TargetLoad.PERCENT, targetPercent = 80.0)
        ).forEach { assertEquals(it, SetTargetInput.of(it).toTarget()) }
    }

    @Test
    fun `a comma works as the decimal point`() {
        assertEquals(82.5, input.copy(loadMode = TargetLoad.KG, kg = "82,5").toTarget()!!.targetKg!!, 1e-9)
    }

    @Test
    fun `missing or impossible values can't be saved`() {
        assertNull(input.copy(repsMin = "").toTarget())
        assertNull(input.copy(repsMin = "0").toTarget())
        assertNull(input.copy(repsMin = "8", repsMax = "6").toTarget())
        assertNull(input.copy(loadMode = TargetLoad.KG, kg = "").toTarget())
        assertNull(input.copy(loadMode = TargetLoad.PERCENT, percent = "800").toTarget())
    }
}

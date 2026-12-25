package com.saiyanstrong.presentation.screens.template

import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.model.TargetLoad
import com.saiyanstrong.domain.model.TemplateSet
import org.junit.Assert.assertEquals
import org.junit.Test

class SetLinesTest {

    private val work = TemplateSet(repsMin = 5, loadMode = TargetLoad.PERCENT, targetPercent = 80.0)
    private val top = TemplateSet(SetType.TOP_SET, 3, loadMode = TargetLoad.RPE, targetRpe = 8f)

    @Test
    fun `equal sets are one line`() = assertEquals(listOf("3 sets: 5 × 80%"), List(3) { work }.setLines())

    @Test
    fun `only neighbours are put together`() =
        assertEquals(listOf("1 set: 5 × 80%", "1 set: 3 @ RPE 8", "2 sets: 5 × 80%"), listOf(work, top, work, work).setLines())

    @Test
    fun `no sets, no lines`() = assertEquals(emptyList<String>(), emptyList<TemplateSet>().setLines())
}

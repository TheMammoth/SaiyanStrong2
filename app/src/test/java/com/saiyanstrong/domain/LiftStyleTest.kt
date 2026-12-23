package com.saiyanstrong.domain

import com.saiyanstrong.domain.model.LiftStyle
import com.saiyanstrong.domain.model.StyleRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class LiftStyleTest {
    private val comp = LiftStyle(11, 1, "Competition", StyleRole.COMPETITION)
    private val gym = LiftStyle(12, 1, "Gym", StyleRole.GYM)
    private val highBar = LiftStyle(33, 1, "High bar")

    @Test fun `singles are competition, more reps are gym`() {
        val styles = listOf(highBar, comp, gym)
        assertEquals(comp, LiftStyle.forReps(styles, 1))
        assertEquals(gym, LiftStyle.forReps(styles, 2))
        assertNull(LiftStyle.forReps(listOf(comp.copy(archived = true), gym), 1))
        assertNull(LiftStyle.forReps(emptyList(), 5))
    }

    @Test fun `names must be filled in, short and unique`() {
        assertNotNull(LiftStyle.nameError("  ", emptyList()))
        assertNotNull(LiftStyle.nameError("x".repeat(21), emptyList()))
        assertNotNull(LiftStyle.nameError("high BAR ", listOf(highBar)))
        assertNull(LiftStyle.nameError("High bar", listOf(highBar.copy(archived = true))))
        assertNull(LiftStyle.nameError("Flat back", listOf(highBar)))
    }
}

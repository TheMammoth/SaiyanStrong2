package com.saiyanstrong.domain.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VelocityLossTest {

    @Test
    fun `loss is best minus last over best`() {
        assertEquals(0.20, VelocityLoss.of(listOf(0.40, 0.50, 0.45, 0.40))!!, 1e-9)
    }

    @Test
    fun `one rep or no speed gives no loss, last rep best gives zero`() {
        assertNull(VelocityLoss.of(listOf(0.5)))
        assertNull(VelocityLoss.of(listOf(0.0, 0.0)))
        assertEquals(0.0, VelocityLoss.of(listOf(0.3, 0.4))!!, 1e-9)
    }

    @Test
    fun `alert only when the loss passes the target`() {
        assertTrue(VelocityLoss.passedTarget(0.21, 20))
        assertFalse(VelocityLoss.passedTarget(0.20, 20))
        assertFalse(VelocityLoss.passedTarget(null, 20))
    }

    @Test
    fun `same weight means within 2_5 kg`() {
        assertTrue(VelocityLoss.sameWeight(100.0, 102.5))
        assertTrue(VelocityLoss.sameWeight(100.0, 97.5))
        assertFalse(VelocityLoss.sameWeight(100.0, 103.0))
    }
}

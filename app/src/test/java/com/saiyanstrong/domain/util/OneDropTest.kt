package com.saiyanstrong.domain.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OneDropTest {

    /** What stays after the app was closed. */
    private var used = false

    private fun oneDrop(isJustFinished: Boolean = true) = OneDrop(isJustFinished, isUsed = { used }, setUsed = { used = true })

    @Test
    fun `a workout with a PR gets the big drop`() = assertEquals(Drop.PR, oneDrop().take(hasPr = true))

    @Test
    fun `a workout without a PR gets the small drop`() = assertEquals(Drop.WORKOUT, oneDrop().take(hasPr = false))

    @Test
    fun `only one drop, also when the PRs change`() {
        val drop = oneDrop()
        drop.take(hasPr = true)
        assertNull(drop.take(hasPr = true))
        assertNull(drop.take(hasPr = false))
    }

    @Test
    fun `no second drop after the app was closed`() {
        oneDrop().take(hasPr = false)
        assertNull(oneDrop().take(hasPr = false))
    }

    @Test
    fun `none for a workout opened from the history`() {
        assertNull(oneDrop(isJustFinished = false).take(hasPr = true))
        assertNull(oneDrop(isJustFinished = false).take(hasPr = false))
    }

    @Test
    fun `none later when the user left before it could play`() {
        val drop = oneDrop()
        drop.giveUp()
        assertNull(drop.take(hasPr = true))
        assertNull(oneDrop().take(hasPr = true))
    }
}

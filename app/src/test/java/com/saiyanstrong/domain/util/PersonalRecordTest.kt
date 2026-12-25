package com.saiyanstrong.domain.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PersonalRecordTest {
    private fun pr(weightKg: Double, reps: Int, vararg previous: Lifted) = PersonalRecord.prOf(weightKg, reps, previous.toList())

    @Test
    fun `a single is a 1RM PR only with more kg than any set, whatever its reps`() {
        assertEquals(Pr(PrKind.ONE_RM, gainKg = 5.0), pr(145.0, 1, 140.0 to 1, 120.0 to 5))
        // 140 × 5 is worth more by Epley (163), but 150 is still the heaviest single weight.
        assertEquals(Pr(PrKind.ONE_RM, gainKg = 10.0), pr(150.0, 1, 140.0 to 5))
        assertNull(pr(140.0, 1, 140.0 to 5))
        assertNull(pr(130.0, 1, 140.0 to 3, 120.0 to 1))
    }

    @Test
    fun `more kg than every set with the same or more reps is a rep PR`() {
        assertEquals(Pr(PrKind.REPS, gainKg = 5.0), pr(105.0, 5, 100.0 to 5, 90.0 to 5, 140.0 to 1))
        assertEquals(Pr(PrKind.REPS, gainKg = 5.0), pr(105.0, 4, 100.0 to 8, 140.0 to 1))
        assertNull(pr(100.0, 5, 100.0 to 5, 140.0 to 1))
        // More than the best 5, but 110 was already done for 6.
        assertNull(pr(105.0, 5, 100.0 to 5, 110.0 to 6))
    }

    @Test
    fun `more reps than ever with exactly this kg is a rep PR unless a heavier set had as many`() {
        // The estimated 1RM isn't better (the single of 140): it still counts.
        assertEquals(Pr(PrKind.REPS, gainReps = 1), pr(100.0, 6, 100.0 to 5, 140.0 to 1))
        assertEquals(Pr(PrKind.REPS, gainReps = 1), pr(100.0, 6, 100.0 to 5, 90.0 to 5, 105.0 to 5))
        assertNull(pr(100.0, 6, 100.0 to 5, 105.0 to 6))
        assertNull(pr(100.0, 6, 100.0 to 5, 105.0 to 8))
        assertEquals(Pr(PrKind.REPS, gainReps = 2), pr(0.0, 12, 0.0 to 10))
    }

    @Test
    fun `a new number of reps with a new kg needs a better estimated 1RM`() {
        assertEquals(Pr(PrKind.REPS), pr(95.0, 8, 100.0 to 5))
        assertNull(pr(60.0, 12, 100.0 to 5))
    }

    @Test
    fun `the first time is not a PR`() {
        assertNull(pr(100.0, 5))
        assertNull(pr(100.0, 1))
    }
}

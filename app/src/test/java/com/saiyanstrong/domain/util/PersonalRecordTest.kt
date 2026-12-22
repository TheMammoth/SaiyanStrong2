package com.saiyanstrong.domain.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PersonalRecordTest {

    @Test
    fun heavierThanEverySameRepSetIsAPr() {
        assertTrue(PersonalRecord.isPr(105.0, 5, listOf(100.0 to 5, 90.0 to 5, 140.0 to 1)))
    }

    @Test
    fun equalWeightIsNotAPr() {
        assertFalse(PersonalRecord.isPr(100.0, 5, listOf(100.0 to 5, 140.0 to 1)))
    }

    @Test
    fun estimatedOneRepMaxPrCounts() {
        // 120 × 3 → e1RM 132 beats 130 × 1; no earlier triple.
        assertTrue(PersonalRecord.isPr(120.0, 3, listOf(130.0 to 1)))
    }

    @Test
    fun newRepCountAloneIsNotAPr() {
        // Light 12-rep set: e1RM 76 is below 100 × 5 (e1RM ~116.7).
        assertFalse(PersonalRecord.isPr(60.0, 12, listOf(100.0 to 5)))
    }

    @Test
    fun firstSetEverIsNotAPr() {
        assertFalse(PersonalRecord.isPr(100.0, 5, emptyList()))
    }
}

package com.zudon.app.domain.util

import com.zudon.app.domain.model.ExerciseMotion
import com.zudon.app.domain.model.MotionKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionTimingTest {
    private fun motion(kind: MotionKind, hit: Int? = null) = if (kind == MotionKind.CYCLE) {
        ExerciseMotion(kind, frames = 30, seconds = 6f, hit = hit, word = "ドン", wordAt = listOf(110f, 372f))
    } else ExerciseMotion(kind, frames = 20, word = if (kind == MotionKind.CALM) null else "ドン", wordAt = listOf(110f, 372f))

    /** Every hundredth of a second of the round [round]. */
    private fun moments(motion: ExerciseMotion, round: Int = 0): List<MotionMoment> {
        val seconds = MotionTiming.roundSeconds(motion)
        return (0 until (seconds * 100).toInt()).map { MotionTiming.at(motion, round * seconds + it / 100f + 0.002f) }
    }

    private fun firstHit(motion: ExerciseMotion) = moments(motion).first { it.hitSeconds != null }

    @Test fun `every kind starts at the first frame and reaches the last`() = MotionKind.entries.forEach { kind ->
        val motion = motion(kind)
        val frames = moments(motion).map { it.frame }
        assertEquals("$kind", 0, MotionTiming.at(motion, 0f).frame)
        assertEquals("$kind", motion.frames - 1, frames.max())
        assertTrue("$kind", frames.all { it in 0 until motion.frames })
    }

    @Test fun `there and back ends where it began`() = (MotionKind.entries - MotionKind.CYCLE).forEach { kind ->
        assertEquals("$kind", 0, moments(motion(kind)).last().frame)
    }

    @Test fun `the hit is where it belongs`() {
        assertEquals("the plates land", 0, firstHit(motion(MotionKind.FLOOR)).frame)
        assertEquals("locked out", 0, firstHit(motion(MotionKind.DRIVE)).frame)
        assertEquals("locked out", 19, firstHit(motion(MotionKind.PRESS)).frame)
        assertEquals(12, firstHit(motion(MotionKind.CYCLE, hit = 12)).frame)
    }

    @Test fun `he is fast just before the hit`() = listOf(
        motion(MotionKind.FLOOR), motion(MotionKind.DRIVE), motion(MotionKind.PRESS), motion(MotionKind.CYCLE, hit = 12)
    ).forEach { motion ->
        val all = moments(motion)
        assertTrue("${motion.kind}", all[all.indexOfFirst { it.hitSeconds != null } - 2].isFast)
    }

    @Test fun `calm and a cycle without a hit stay quiet`() = listOf(motion(MotionKind.CALM), motion(MotionKind.CYCLE)).forEach { motion ->
        moments(motion).forEach {
            assertNull(it.hitSeconds)
            assertFalse(it.isFast)
            assertEquals(0f, it.force)
        }
    }

    @Test fun `the word comes only in the first round`() {
        val motion = motion(MotionKind.DRIVE)
        assertTrue(moments(motion).any { MotionTiming.showsWord(motion, it, isOn = true) })
        (1..3).forEach { round ->
            val later = moments(motion, round)
            assertNotNull(later.firstOrNull { it.hitSeconds != null })
            assertTrue(later.none { MotionTiming.showsWord(motion, it, isOn = true) })
        }
    }

    @Test fun `no word with the switch off, and none for calm`() {
        val drive = motion(MotionKind.DRIVE)
        assertTrue(moments(drive).none { MotionTiming.showsWord(drive, it, isOn = false) })
        val calm = motion(MotionKind.CALM).copy(word = "ドン")
        assertTrue(moments(calm).none { MotionTiming.showsWord(calm, it, isOn = true) })
    }
}

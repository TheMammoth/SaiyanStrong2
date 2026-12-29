package com.zudon.app.domain.util

import com.zudon.app.domain.model.LiftType
import com.zudon.app.domain.model.TurnedMen
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Checks the real files of the two presses (docs/turned_man_spec.md). */
class TurnedManTest {
    private val folder = File("src/main/assets/biomechanics")
    private val men = Json { ignoreUnknownKeys = true }.decodeFromString<TurnedMen>(File(folder, "turned.json").readText())
    private val presses = LiftType.entries.filterNot { it.isDrawnFromTheSide }

    @Test fun `both presses have 25 frames, and no other lift is there`() {
        assertEquals(setOf(LiftType.OVERHEAD_PRESS, LiftType.BENCH), presses.toSet())
        assertEquals(presses.toSet(), men.lifts.keys)
        assertEquals(25, men.frames)
        men.lifts.forEach { (lift, turned) -> assertEquals("$lift", 25, turned.points.size) }
        presses.forEach { assertTrue("$it", men.isWhole(it)) }
        assertFalse(men.isWhole(LiftType.SQUAT))
    }

    @Test fun `every point is inside the picture`() = men.lifts.forEach { (lift, turned) ->
        (turned.points.flatten() + turned.straight).forEach { place ->
            assertEquals("$lift", 2, place.size)
            assertTrue("$lift $place", place.all { it > 0 && it < men.size })
        }
    }

    @Test fun `both ends of the slider are the first frame, the middle is the last one`() {
        assertEquals(listOf(0, 24, 0), listOf(0f, 0.5f, 1f).map { TurnedMan.frameAt(it, men.frames) })
        assertEquals(12, TurnedMan.frameAt(RepTiming.stillProgress(LiftType.OVERHEAD_PRESS), men.frames))
        assertEquals(24, TurnedMan.frameAt(RepTiming.stillProgress(LiftType.BENCH), men.frames))
        (0..100).forEach { assertTrue(TurnedMan.frameAt(it / 100f, men.frames) in 0 until men.frames) }
    }

    @Test fun `the press ends high and the bench press low`() {
        fun barY(lift: LiftType, progress: Float) = men.lifts.getValue(lift).points[TurnedMan.frameAt(progress, men.frames)][0][1]
        assertTrue(barY(LiftType.OVERHEAD_PRESS, 0.5f) < barY(LiftType.OVERHEAD_PRESS, 0f))
        assertTrue(barY(LiftType.BENCH, 0.5f) > barY(LiftType.BENCH, 0f))
        assertEquals(listOf("RACK", "LOCK", "RACK"), TurnedMan.ticks(LiftType.OVERHEAD_PRESS).map { it.label })
        assertEquals(listOf("LOCK", "CHEST", "LOCK"), TurnedMan.ticks(LiftType.BENCH).map { it.label })
    }

    @Test fun `both pictures are 3200 x 3200`() = men.lifts.values.forEach { turned ->
        assertEquals(turned.file, 3200 to 3200, sizeOf(File(folder, turned.file)))
        assertEquals(turned.file, 3200, men.columns * men.size)
    }

    /** From the head of a lossless WebP file: 14 bits each for width - 1 and height - 1. */
    private fun sizeOf(file: File): Pair<Int, Int> {
        val bytes = file.readBytes()
        assertEquals("VP8L", String(bytes, 12, 4, Charsets.US_ASCII))
        assertEquals(0x2f, bytes[20].toInt())
        val bits = (0..3).fold(0L) { all, index -> all or ((bytes[21 + index].toLong() and 0xff) shl (8 * index)) }
        return ((bits and 0x3fff) + 1).toInt() to ((bits shr 14 and 0x3fff) + 1).toInt()
    }
}

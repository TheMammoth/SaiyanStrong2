package com.zudon.app.domain

import com.zudon.app.data.local.entity.LiftStyleEntity
import com.zudon.app.domain.model.BodyProfile
import com.zudon.app.domain.model.ExerciseMechanics
import com.zudon.app.domain.model.LiftStyle
import com.zudon.app.domain.model.MeasuredRom
import com.zudon.app.domain.model.StyleRole
import com.zudon.app.domain.util.RomBook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The overhead press got its styles later than its sets: those without a style and Normal belong together. */
class OverheadPressStyleTest {
    private val press = 4
    private val normalId = LiftStyleEntity.PRESS_NORMAL_ID
    private val normal = LiftStyle(normalId, press, "Normal", StyleRole.GYM)
    private val wide = LiftStyle(900, press, "Wide", gripWidthCm = 90.0)
    private val mechanics = mapOf(press to ExerciseMechanics(press, "Overhead Press", defaultRomRatio = 0.3))
    private val profile = BodyProfile(measuredAtMs = 0, heightCm = 180.0)

    private fun book(styles: List<LiftStyle>, tapes: List<MeasuredRom> = emptyList(), videos: List<MeasuredRom> = emptyList()) =
        RomBook(mechanics, profile, tapes, videos, mapOf(press to styles))

    /** Normal as it is at first, and with a width typed in. */
    private val normals = listOf(normal, normal.copy(gripWidthCm = 55.0))

    @Test
    fun `no style and Normal are the same way of lifting, another style isn't`() = normals.forEach { normal ->
        val styles = listOf(normal, wide)
        assertEquals(setOf(null, normalId), LiftStyle.sameSetupIds(styles, null))
        assertEquals(setOf(null, normalId), LiftStyle.sameSetupIds(styles, normalId))
        assertEquals(setOf<Long?>(900L), LiftStyle.sameSetupIds(styles, 900L))
    }

    @Test
    fun `they have the same distance, wherever it was measured`() {
        val before = RomBook(mechanics, profile, emptyList(), emptyList(), emptyMap()).romFor(press)
        normals.forEach { normal ->
            val plain = book(listOf(normal))
            assertEquals(before, plain.romFor(press))
            assertEquals(before, plain.romFor(press, normalId))
            listOf(null, normalId).forEach { measuredWith ->
                val tape = book(listOf(normal), tapes = listOf(MeasuredRom(press, measuredWith, 61.0, 1)))
                val video = book(listOf(normal), videos = listOf(MeasuredRom(press, measuredWith, 62.0, 1)))
                listOf(null, normalId).forEach { styleId ->
                    assertEquals(61.0, tape.romFor(press, styleId)!!.result!!.romCm, 1e-9)
                    assertEquals(62.0, video.romFor(press, styleId)!!.result!!.romCm, 1e-9)
                    assertEquals(61.0, tape.usualRomCm(press, styleId, beforeMs = 9)!!, 1e-9)
                }
            }
        }
    }

    @Test
    fun `the width changes no distance`() {
        val rom = book(listOf(normal, wide)).romFor(press, 900L)!!
        assertEquals(54.0, rom.result!!.romCm, 1e-9)
        assertTrue(rom.fromNormal)
        assertNull(rom.grip)
    }

    @Test
    fun `with only Normal all analyses count as before, with a second style only its own`() {
        listOf(null, normalId).forEach { styleId ->
            assertNull(LiftStyle.comparableIds(emptyList(), styleId))
            assertNull(LiftStyle.comparableIds(listOf(normal), styleId))
            assertEquals(setOf(null, normalId), LiftStyle.comparableIds(listOf(normal, wide), styleId))
        }
        assertEquals(setOf<Long?>(900L), LiftStyle.comparableIds(listOf(normal, wide), 900L))
    }

    @Test
    fun `new sets get Normal for any reps`() {
        listOf(1, 5).forEach { assertEquals(normal, LiftStyle.forReps(listOf(wide, normal), it)) }
    }

    @Test
    fun `the other lifts keep their sets without a style apart`() {
        LiftStyleEntity.DEFAULTS.map { it.exerciseId }.distinct().filter { it != press }.forEach { exerciseId ->
            val styles = LiftStyleEntity.DEFAULTS.filter { it.exerciseId == exerciseId }
                .map { LiftStyle(it.id, exerciseId, it.name, StyleRole.valueOf(it.role), gripWidthCm = it.gripWidthCm) }
            assertNull(LiftStyle.withoutStyle(styles))
            assertEquals(setOf<Long?>(null), LiftStyle.sameSetupIds(styles, null))
            assertEquals(setOf<Long?>(null), LiftStyle.comparableIds(styles, null))
            styles.forEach { assertTrue(null !in LiftStyle.sameSetupIds(styles, it.id)) }
        }
    }

    @Test
    fun `the stance width doesn't split the styles of a squat or deadlift`() = listOf(1, 2).forEach { exerciseId ->
        val competition = LiftStyle(11, exerciseId, "Competition", StyleRole.COMPETITION, stanceWidthCm = 45.0)
        val gym = LiftStyle(12, exerciseId, "Gym", StyleRole.GYM)
        assertEquals(setOf<Long?>(11L, 12L), LiftStyle.sameSetupIds(listOf(competition, gym), 12L))
    }
}

package com.saiyanstrong.domain

import org.junit.Assert.assertNull
import com.saiyanstrong.domain.model.BarPosition
import com.saiyanstrong.domain.model.BenchArch
import com.saiyanstrong.domain.model.BodyProfile
import com.saiyanstrong.domain.model.ExerciseMechanics
import com.saiyanstrong.domain.model.LiftStyle
import com.saiyanstrong.domain.model.MeasuredRom
import com.saiyanstrong.domain.model.RomFormula
import com.saiyanstrong.domain.model.RomSource
import com.saiyanstrong.domain.model.StyleRole
import com.saiyanstrong.domain.util.RomBook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RomBookTest {
    private val mechanics = mapOf(
        1 to ExerciseMechanics(1, "Squat", defaultRomRatio = 0.32, romFormula = RomFormula.SQUAT),
        3 to ExerciseMechanics(3, "Bench", defaultRomRatio = 0.20)
    )
    private val profile = BodyProfile(
        measuredAtMs = 0, heightCm = 180.0, shoulderHeightCm = 150.0, kneeHeightCm = 50.0, hipHeightCm = 95.0
    )
    private val comp = LiftStyle(31, 3, "Competition", StyleRole.COMPETITION, arch = BenchArch.BIG)
    private val flat = LiftStyle(40, 3, "Flat", arch = BenchArch.FLAT)

    private fun book(tapes: List<MeasuredRom> = emptyList(), videos: List<MeasuredRom> = emptyList(), vararg styles: LiftStyle) =
        RomBook(mechanics, profile, tapes, videos, styles.groupBy { it.exerciseId })

    @Test fun `a filmed arch changes neither flat bench nor the normal number`() {
        val b = book(videos = listOf(MeasuredRom(3, 31, 25.0, 1)), styles = arrayOf(comp, flat))
        assertEquals(25.0, b.romFor(3, 31)!!.result!!.romCm, 1e-9)
        assertFalse(b.romFor(3, 31)!!.result!!.estimated)
        assertEquals(36.0, b.romFor(3)!!.result!!.romCm, 1e-9)
        val flatRom = b.romFor(3, 40)!!
        assertEquals(36.0, flatRom.result!!.romCm, 1e-9)
        assertTrue(flatRom.fromNormal)
        assertTrue(flatRom.result!!.estimated)
    }

    @Test fun `a style without its own number marks the measured normal one as an estimate`() {
        val b = book(tapes = listOf(MeasuredRom(3, null, 38.0, 1)), styles = arrayOf(comp))
        assertFalse(b.romFor(3)!!.result!!.estimated)
        assertTrue(b.romFor(3, 31)!!.result!!.estimated)
    }

    @Test fun `same settings share measurements, unnamed settings do not`() {
        val gym = LiftStyle(32, 3, "Gym", StyleRole.GYM, arch = BenchArch.BIG)
        val b = book(tapes = listOf(MeasuredRom(3, 31, 26.0, 1), MeasuredRom(3, 32, 27.0, 2)), styles = arrayOf(comp, gym, flat))
        assertEquals(27.0, b.romFor(3, 31)!!.result!!.romCm, 1e-9) // the newest tape
        val styles = listOf(LiftStyle(11, 1, "Competition", StyleRole.COMPETITION), LiftStyle(12, 1, "Gym", StyleRole.GYM), LiftStyle(50, 1, "High bar"))
        assertEquals(setOf<Long?>(11, 12), LiftStyle.sameSetupIds(styles, 11))
        assertEquals(setOf<Long?>(50), LiftStyle.sameSetupIds(styles, 50))
        assertEquals(setOf<Long?>(null), LiftStyle.sameSetupIds(styles, null))
    }

    @Test fun `a squat style uses its own depth`() {
        val high = LiftStyle(50, 1, "High bar", barPosition = BarPosition.HIGH_BAR, squatHipCm = 35.0)
        val rom = book(styles = arrayOf(high)).romFor(1, 50)!!
        assertEquals(95.0 - 35.0 + 0.18 * 55.0, rom.result!!.romCm, 1e-9)
        assertEquals(RomSource.BODY, rom.result!!.source)
        assertTrue(rom.fromStyleDepth)
    }

    @Test fun `usual rom is tape, then body, then three earlier videos, never the default`() {
        val videos = listOf(MeasuredRom(3, null, 90.0, 9), MeasuredRom(3, null, 38.0, 3), MeasuredRom(3, null, 36.0, 2), MeasuredRom(3, null, 37.0, 1))
        assertEquals(37.0, book(videos = videos).usualRomCm(3, null, beforeMs = 9)!!, 1e-9)
        assertNull(book(videos = videos).usualRomCm(3, null, beforeMs = 3))
        assertNull(book().usualRomCm(3, null, beforeMs = 9))
        assertEquals(40.0, book(tapes = listOf(MeasuredRom(3, null, 40.0, 1)), videos = videos).usualRomCm(3, null, beforeMs = 9)!!, 1e-9)
        val high = LiftStyle(50, 1, "High bar", barPosition = BarPosition.HIGH_BAR, squatHipCm = 35.0)
        assertEquals(95.0 - 35.0 + 0.18 * 55.0, book(styles = arrayOf(high)).usualRomCm(1, 50, beforeMs = 9)!!, 1e-9)
    }
}

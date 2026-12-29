package com.zudon.app.domain

import com.zudon.app.data.local.seed.ExerciseSeeder
import com.zudon.app.domain.model.BodyProfile
import com.zudon.app.domain.model.BodyWeightLog
import com.zudon.app.domain.model.ExerciseMechanics
import com.zudon.app.domain.model.GripSource
import com.zudon.app.domain.model.LiftStyle
import com.zudon.app.domain.model.MeasuredRom
import com.zudon.app.domain.model.RomSource
import com.zudon.app.domain.model.SetLog
import com.zudon.app.domain.model.StyleRole
import com.zudon.app.domain.model.StyledLift
import com.zudon.app.domain.util.BodyLengths
import com.zudon.app.domain.util.GripRom
import com.zudon.app.domain.util.RomBook
import com.zudon.app.domain.util.WorkContext
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The distance of a pull-up, chin-up or dip from its grip, with the real mechanics file. */
class GripRomTest {
    private val mechanics = Json { ignoreUnknownKeys = true }
        .decodeFromString<List<ExerciseMechanics>>(File("src/main/assets/exercise_mechanics.json").readText()).associateBy { it.id }
    private val profile = BodyProfile(0, heightCm = 180.0, upperArmCm = 33.0, forearmCm = 27.0)
    private val body = BodyLengths.from(profile)
    private val gripLifts = StyledLift.entries.filter { it.isGripLift }

    private fun style(exerciseId: Int, gripCm: Double?, id: Long = exerciseId * 10L + 3) = LiftStyle(id, exerciseId, "Wide", gripWidthCm = gripCm)

    private fun book(
        vararg styles: LiftStyle, profile: BodyProfile? = this.profile, tapes: List<MeasuredRom> = emptyList(), videos: List<MeasuredRom> = emptyList()
    ) = RomBook(mechanics, profile, tapes, videos, styles.groupBy { it.exerciseId })

    @Test fun `the table of the spec`() {
        val table = mapOf(35.0 to (60.0 to 33.0), 60.0 to (59.1 to 32.1), 85.0 to (55.8 to 28.8), 110.0 to (49.8 to 22.8))
        table.forEach { (gripCm, expected) ->
            gripLifts.forEach { lift ->
                val rom = book(style(lift.exerciseId, gripCm)).romFor(lift.exerciseId, lift.exerciseId * 10L + 3)!!
                val isPullUp = lift == StyledLift.PULL_UP || lift == StyledLift.CHIN_UP
                assertEquals("$lift $gripCm", if (isPullUp) expected.first else expected.second, rom.result!!.romCm, 0.05)
                assertTrue(rom.result!!.estimated)
                assertEquals(GripSource(gripCm, RomSource.BODY), rom.grip)
            }
        }
    }

    @Test fun `a grip as wide as the shoulders takes nothing away`() {
        assertEquals(0.0, GripRom.lostCm(0.21 * 180.0, body), 1e-9)
        assertEquals(60.0, GripRom.romCm(60.0, 0.21 * 180.0, body), 1e-9)
    }

    @Test fun `any grip has a result, never below 5 cm`() {
        listOf(0.0, 20.0, 120.0, 1_000.0).forEach { gripCm ->
            assertTrue("$gripCm", GripRom.lostCm(gripCm, body) in 0.0..body.armCm)
            assertTrue("$gripCm", GripRom.romCm(33.0, gripCm, body) >= 5.0)
        }
        assertEquals(5.0, GripRom.romCm(33.0, 1_000.0, body), 1e-9)
    }

    @Test fun `without arm lengths it goes from the height`() {
        val book = book(style(72, 85.0), style(68, 65.0), profile = BodyProfile(0, heightCm = 180.0))
        assertEquals(59.4, book.romFor(72)!!.result!!.romCm, 1e-9)
        assertEquals(36.0, book.romFor(68)!!.result!!.romCm, 1e-9)
        val pullUp = book.romFor(72, 723)!!
        assertEquals(59.4 - GripRom.lostCm(85.0, BodyLengths.from(BodyProfile(0, heightCm = 180.0))), pullUp.result!!.romCm, 1e-9)
        assertEquals(RomSource.DEFAULT, pullUp.result!!.source)
        assertEquals(RomSource.DEFAULT, pullUp.grip!!.normal)
    }

    @Test fun `without a height there is no result`() = assertNull(book(style(72, 85.0), profile = null).romFor(72, 723)!!.result)

    @Test fun `video, then tape, then the grip, then the normal distance`() {
        val videos = listOf(MeasuredRom(72, 723, 51.0, 2))
        val tapes = listOf(MeasuredRom(72, 723, 53.0, 1))
        fun rom(gripCm: Double?, tapes: List<MeasuredRom>, videos: List<MeasuredRom>) = book(style(72, gripCm), tapes = tapes, videos = videos).romFor(72, 723)!!
        assertEquals(51.0, rom(85.0, tapes, videos).result!!.romCm, 1e-9)
        val taped = rom(85.0, tapes, emptyList())
        assertEquals(53.0, taped.result!!.romCm, 1e-9)
        assertFalse(taped.result!!.estimated)
        assertNull(taped.grip)
        assertEquals(55.8, rom(85.0, emptyList(), emptyList()).result!!.romCm, 0.05)
        val normal = rom(null, emptyList(), emptyList())
        assertEquals(60.0, normal.result!!.romCm, 1e-9)
        assertTrue(normal.fromNormal)
    }

    @Test fun `a tape measurement without a style is the normal distance the grip is taken off`() {
        val rom = book(style(72, 85.0), tapes = listOf(MeasuredRom(72, null, 56.0, 1))).romFor(72, 723)!!
        assertEquals(56.0 - GripRom.lostCm(85.0, body), rom.result!!.romCm, 1e-9)
        assertEquals(RomSource.TAPE, rom.grip!!.normal)
        // It must not look measured.
        assertEquals(RomSource.BODY, rom.result!!.source)
        assertTrue(rom.result!!.estimated)
    }

    @Test fun `styles with the same width share their tape measurement`() {
        val normal = LiftStyle(721, 72, "Normal", StyleRole.GYM, gripWidthCm = 60.0)
        val book = book(normal, style(72, 60.0, id = 800), style(72, 85.0), tapes = listOf(MeasuredRom(72, 800, 57.0, 1)))
        assertEquals(57.0, book.romFor(72, 721)!!.result!!.romCm, 1e-9)
        assertEquals(55.8, book.romFor(72, 723)!!.result!!.romCm, 0.05)
    }

    @Test fun `the grip of a bench press doesn't change its distance`() {
        val rom = book(style(3, 81.0)).romFor(3, 33)!!
        assertEquals(36.0, rom.result!!.romCm, 1e-9)
        assertTrue(rom.fromNormal)
        assertNull(rom.grip)
    }

    @Test fun `old pull-ups without a style keep their kJ, a wide grip is less`() {
        val book = book(style(72, 85.0))
        val context = WorkContext(
            mechanics, roms = mapOf(72 to book.romFor(72)!!.result!!), bodyweights = listOf(BodyWeightLog(1, 0, 100.0)),
            styleRoms = mapOf(723L to book.romFor(72, 723)!!.result!!)
        )
        val old = SetLog(setNumber = 1, weightKg = 0.0, reps = 5, timestampMs = 0)
        // 95 kg × 9.81 × 0.6 m × 5 reps, as before there were grips
        assertEquals(2.79585, context.workFor(72, old).kilojoules!!, 1e-6)
        assertEquals(2.79585 * book.romFor(72, 723)!!.result!!.romCm / 60.0, context.workFor(72, old.copy(styleId = 723)).kilojoules!!, 1e-6)
    }

    @Test fun `every lift with styles is the exercise of that name, and only the grip lifts can't be filmed`() {
        val names = mapOf(
            StyledLift.SQUAT to "Squat (Barbell)", StyledLift.DEADLIFT to "Deadlift (Barbell)", StyledLift.BENCH to "Bench Press (Barbell)",
            StyledLift.OVERHEAD_PRESS to "Overhead Press (Barbell)",
            StyledLift.PULL_UP to "Pull-Up", StyledLift.CHIN_UP to "Chin-Up", StyledLift.DIPS_CHEST to "Dips (Chest)", StyledLift.DIPS_TRICEPS to "Dips (Triceps)"
        )
        StyledLift.entries.forEach { lift ->
            assertEquals(names[lift], ExerciseSeeder.DATA.single { it.id == lift.exerciseId }.name)
            assertEquals(names[lift], mechanics.getValue(lift.exerciseId).name)
            assertEquals("$lift", !lift.isGripLift, mechanics.getValue(lift.exerciseId).canFilm)
        }
    }
}

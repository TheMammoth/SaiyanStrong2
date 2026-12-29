package com.zudon.app.presentation.screens.barpath

import com.zudon.app.domain.model.BodyPoint
import com.zudon.app.domain.model.BodyProfile
import com.zudon.app.domain.model.FilmKind
import com.zudon.app.domain.model.LiftStyle
import com.zudon.app.domain.util.BodyScale
import com.zudon.app.domain.util.KnownArm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BodyTapsTest {
    private val known = KnownArm.of(BodyProfile(0, heightCm = 180.0, upperArmCm = 33.0, forearmCm = 27.0), FilmKind.PULL_UP)
    private val taps = BodyTaps(
        picture = null, atMs = 500,
        points = listOf(BodyPoint(400.0, 100.0), BodyPoint(400.0, 400.0), BodyPoint(420.0, 700.0), BodyPoint(770.0, 100.0))
    )
    private val pullUp = BarPathCaptureUiState(
        step = CaptureStep.BODY_CHECK, filmKind = FilmKind.PULL_UP, bodyTaps = taps, bodyCheck = BodyCheckUi().with(known),
        videoPath = "clip.mp4", trimStartMs = 1_000, trimEndMs = 9_000, weightKgInput = "110", rpe = 8f
    )

    @Test
    fun `between a plate, a dip and a pull-up the taps are useless`() {
        assertTrue(isOtherTrack(FilmKind.PLATE, FilmKind.DIP))
        assertTrue(isOtherTrack(FilmKind.PULL_UP, FilmKind.PLATE))
        assertTrue(isOtherTrack(FilmKind.PULL_UP, FilmKind.DIP))
        assertTrue(isOtherTrack(FilmKind.DIP, FilmKind.PULL_UP))
        // Pull-up and chin-up, or the two dips.
        assertFalse(isOtherTrack(FilmKind.PULL_UP, FilmKind.PULL_UP))
        assertFalse(isOtherTrack(FilmKind.DIP, FilmKind.DIP))
        assertFalse(isOtherTrack(FilmKind.PLATE, FilmKind.PLATE))
        assertFalse(isOtherTrack(null, FilmKind.PLATE))
    }

    @Test
    fun `another kind of exercise starts at its first tap and keeps weight, RPE and trim`() {
        listOf(pullUp.startedOver(FilmKind.PLATE), pullUp.copy(filmKind = FilmKind.PLATE).startedOver(FilmKind.DIP)).forEach {
            assertEquals(CaptureStep.PLAYER, it.step)
            assertNull(it.bodyTaps)
            assertEquals("clip.mp4", it.videoPath)
            assertEquals(1_000L to 9_000L, it.trimStartMs to it.trimEndMs)
            assertEquals("110", it.weightKgInput)
            assertEquals(8f, it.rpe)
        }
    }

    private val dipKnown = KnownArm.of(BodyProfile(0, heightCm = 180.0, upperArmCm = 33.0, forearmCm = 27.0), FilmKind.DIP)

    @Test
    fun `from pull-ups to dips and back the taps start over`() {
        val asDip = pullUp.startedOver(FilmKind.DIP, straightArms = pullUp.bodyTaps)
        assertEquals(CaptureStep.TAPS, asDip.step)
        assertEquals(FilmKind.DIP, asDip.filmKind)
        // The picture stays, its taps don't.
        assertEquals(500L, asDip.bodyTaps!!.atMs)
        assertTrue(asDip.bodyTaps!!.points.isEmpty())
        assertEquals("clip.mp4", asDip.videoPath)
        assertEquals(1_000L to 9_000L, asDip.trimStartMs to asDip.trimEndMs)
        assertEquals("110", asDip.weightKgInput)
        assertEquals(8f, asDip.rpe)
        assertEquals("60", asDip.bodyCheck.with(dipKnown).armInput)

        val again = asDip.copy(bodyTaps = taps, bodyCheck = asDip.bodyCheck.with(dipKnown)).startedOver(FilmKind.PULL_UP, straightArms = taps)
        assertEquals(CaptureStep.TAPS, again.step)
        assertTrue(again.bodyTaps!!.points.isEmpty())
        assertEquals("69", again.bodyCheck.with(known).armInput)
    }

    @Test
    fun `an arm typed to the wrist isn't used to the bar`() {
        val typed = pullUp.copy(filmKind = FilmKind.DIP, bodyCheck = BodyCheckUi().with(dipKnown).copy(armInput = "61"))
        assertEquals("69", typed.startedOver(FilmKind.PULL_UP, taps).bodyCheck.with(known).armInput)
        // "Tap again" for the same exercise keeps it.
        assertEquals("61", typed.startedOver(FilmKind.DIP).bodyCheck.with(dipKnown).armInput)
    }

    @Test
    fun `dips say wrist, pull-ups say hand`() {
        assertEquals("Tap your wrist", BodyWords.tapTitle(BodyScale.HAND, FilmKind.DIP))
        assertEquals("Tap your hand", BodyWords.tapTitle(BodyScale.HAND, FilmKind.PULL_UP))
        assertEquals("Arm, shoulder to wrist (cm)", BodyWords.armLabel(FilmKind.DIP))
        assertEquals("Arm, shoulder to bar (cm)", BodyWords.armLabel(FilmKind.PULL_UP))
        val dipTexts = (0 until 3).flatMap { listOf(BodyWords.pointName(it, FilmKind.DIP), BodyWords.tapText(it, FilmKind.DIP)) } +
            filmingTips(FilmKind.DIP) + BodyWords.wereTapsRight(FilmKind.DIP) + BodyWords.noHeight(FilmKind.DIP)
        assertTrue(dipTexts.none { "hand" in it.lowercase() })
    }

    @Test
    fun `a bodyweight the app filled in isn't the weight of a barbell`() {
        val filledIn = pullUp.copy(bodyCheck = pullUp.bodyCheck.copy(filledInKg = "110"))
        assertEquals("", filledIn.startedOver(FilmKind.PLATE).weightKgInput)
        assertEquals("110", filledIn.startedOver(FilmKind.DIP).weightKgInput)
        assertEquals("130", filledIn.copy(weightKgInput = "130").startedOver(FilmKind.PLATE).weightKgInput)
    }

    @Test
    fun `an arm typed by hand sets the scale`() {
        // Upper arm 33, forearm 27, and from the wrist to the bar 5% of his height.
        assertEquals("69", pullUp.bodyCheck.armInput)
        assertTrue(pullUp.bodyCheck.isArmFromMeasurements)
        assertEquals(85, pullUp.tappedGripCm())
        val typed = pullUp.copy(bodyCheck = pullUp.bodyCheck.copy(armInput = "66,0"))
        assertEquals(66.0, typed.bodyCheck.armCm!!, 0.0)
        assertFalse(typed.bodyCheck.isArmFromMeasurements)
        assertEquals(81, typed.tappedGripCm())
        // It stays when the measurements are read again.
        assertEquals("66,0", typed.bodyCheck.with(known).armInput)
        listOf("", "29", "111", "arm").forEach { assertNull(it, pullUp.bodyCheck.copy(armInput = it).armCm) }
    }

    @Test
    fun `dips use the width of their style, pull-ups don't`() {
        val wide = LiftStyle(id = 523, exerciseId = 52, name = "Wide", gripWidthCm = 65.0)
        assertEquals(0.58823 / 300, bodyMetersPerPixel(taps, FilmKind.DIP, 60.0, wide, known), 1e-7)
        assertEquals(0.6 / 300, bodyMetersPerPixel(taps, FilmKind.DIP, 60.0, null, known), 1e-12)
        assertEquals(0.6 / 300, bodyMetersPerPixel(taps, FilmKind.PULL_UP, 60.0, wide, known), 1e-12)
    }

    @Test
    fun `no grip width without the fourth tap`() {
        assertNull(pullUp.copy(bodyTaps = taps.copy(points = taps.points.take(3))).tappedGripCm())
        assertNull(pullUp.copy(filmKind = FilmKind.DIP).tappedGripCm())
        assertNull(pullUp.copy(bodyCheck = BodyCheckUi()).tappedGripCm())
    }

    @Test
    fun `back goes one step back on the new pages`() {
        listOf(CaptureStep.TAPS, CaptureStep.BODY_CHECK).forEach {
            assertEquals(BackAnswer.STEP_BACK, standaloneBackAnswer(BarPathCaptureUiState(step = it)))
            assertEquals(BackAnswer.ASK_THROW_AWAY, backAnswer(FilmPhase.READY, BarPathCaptureUiState(step = it)))
        }
    }

    @Test
    fun `no plate in the filming tips of a body lift`() {
        listOf(FilmKind.DIP, FilmKind.PULL_UP).forEach { kind ->
            assertTrue((filmingTips(kind) + filmingLine(kind)).none { "plate" in it })
        }
        assertTrue(filmingTips(FilmKind.PLATE).any { "plate" in it })
    }
}

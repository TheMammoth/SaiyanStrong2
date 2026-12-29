package com.zudon.app.presentation.screens.barpath

import com.zudon.app.domain.model.BodyPoint
import com.zudon.app.domain.model.BodyProfile
import com.zudon.app.domain.model.FilmKind
import com.zudon.app.domain.model.LiftStyle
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

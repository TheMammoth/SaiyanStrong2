package com.zudon.app.presentation.screens.barpath

import com.zudon.app.domain.model.BarPathAnalysis
import com.zudon.app.domain.model.BarPathSample
import com.zudon.app.domain.model.ExerciseMechanics
import com.zudon.app.domain.model.FilmKind
import com.zudon.app.domain.model.RepMetrics
import com.zudon.app.domain.model.VelocityAtHeight
import com.zudon.app.domain.model.VelocityZone
import com.zudon.app.domain.util.PhoneTilt
import com.zudon.app.domain.util.isBarInFront
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Locale

/** The group "Sideways path" in Details, with the numbers of Orest's deadlift: 5.4 cm to one side, 1.2 cm to the other. */
class SidewaysPathTest {
    private val metrics = RepMetrics(
        liftOffMs = 0, concentricEndMs = 1420, romCm = 58.0, fullLockoutCm = 58.0, meanConcentricVelocityMs = 0.41,
        peakVelocity = VelocityAtHeight(0.58, 21.0, 300), stickingPoint = null, secondPeak = null, driftMinCm = -5.4, driftMaxCm = 1.2,
        eccentricDurationMs = null, peakEccentricVelocityMs = null, series = emptyList()
    )
    private val analysis = BarPathAnalysis(0.58, 0.41, 900.0, 662.0, 58.0, 6.6, VelocityZone.ABSOLUTE_STRENGTH, metrics)

    private fun path(facesRight: Boolean?, isLeanUnknown: Boolean = false) = sidewaysPath(analysis, SidewaysView(facesRight, isLeanUnknown))
    private fun cm(value: Double) = "%.1f cm".format(value)
    private fun SidewaysPath.lines() = rows.map { it.label to it.value }

    @Test
    fun `facing the other way swaps in and out, the full width stays`() {
        assertEquals(
            listOf("In, to your body" to cm(5.4), "Out, away from you" to cm(1.2), "Full width, in + out" to cm(6.6)), path(facesRight = true).lines()
        )
        assertEquals(
            listOf("In, to your body" to cm(1.2), "Out, away from you" to cm(5.4), "Full width, in + out" to cm(6.6)), path(facesRight = false).lines()
        )
        assertEquals(listOf("In and out are the furthest points, measured from where the lift started."), path(facesRight = true).notes)
    }

    @Test
    fun `the full width is both sides together`() {
        val (inCm, outCm) = inAndOutCm(metrics, lifterFacesRight = true)
        assertEquals(inCm + outCm, fullWidthCm(metrics), 1e-9)
        assertEquals(analysis.barPathDeviationCm, fullWidthCm(metrics), 1e-9)
    }

    @Test
    fun `a lift without You face has left and right of the picture`() {
        val path = path(facesRight = null)
        assertEquals(listOf("To the left" to cm(5.4), "To the right" to cm(1.2), "Full width, left + right" to cm(6.6)), path.lines())
        assertEquals(listOf("Left and right of the picture are the furthest points, measured from where the lift started."), path.notes)
        val state = BarPathCaptureUiState(lifterFacesRight = false)
        assertEquals(null, state.copy(isBarInFront = false).sidewaysView.lifterFacesRight)
        assertEquals(false, state.copy(isBarInFront = true).sidewaysView.lifterFacesRight)
    }

    @Test
    fun `only an imported video says that the phone may have leaned`() {
        val text = "Imported video: if the phone leaned to one side, this can be about 1 cm off per degree."
        assertEquals(text, path(facesRight = true, isLeanUnknown = true).notes.last())
        assertFalse(text in path(facesRight = true).notes)

        val sample = BarPathSample(0, 0.0, 0.0)
        val measured = sample.copy(phoneLean = PhoneTilt(upDownDeg = 0.0, sidewaysDeg = 1.0))
        assertTrue(BarPathCaptureUiState(isImportedVideo = true, trackedSamples = listOf(sample)).isLeanUnknown)
        assertFalse(BarPathCaptureUiState(isImportedVideo = false, trackedSamples = listOf(measured)).isLeanUnknown)
        assertFalse(BarPathCaptureUiState(isImportedVideo = false, trackedSamples = listOf(sample)).isLeanUnknown)
        // Opened again: the saved track says it. Without the track nobody knows.
        assertTrue(BarPathCaptureUiState(isReopened = true, trackedSamples = listOf(sample)).isLeanUnknown)
        assertFalse(BarPathCaptureUiState(isReopened = true, trackedSamples = listOf(measured)).isLeanUnknown)
        assertFalse(BarPathCaptureUiState(isReopened = true).isLeanUnknown)
    }

    @Test
    fun `the number in that line goes with the height of the lift, in steps of half a cm`() {
        val before = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            // height × tan 1°: 0.17, 0.52, 1.01, 1.40, 2.09
            mapOf(10.0 to "0.5", 30.0 to "0.5", 58.0 to "1", 80.0 to "1.5", 120.0 to "2").forEach { (height, cm) ->
                assertTrue("$height", "about $cm cm off" in leanNote(height))
            }
        } finally {
            Locale.setDefault(before)
        }
    }

    @Test
    fun `a saved result with only the old numbers has just the width`() {
        assertEquals(listOf("Full width" to cm(6.6)), sidewaysPath(analysis.copy(metrics = null), SidewaysView(true, false)).lines())
    }

    @Test
    fun `the bar is in front in deadlifts, presses and curls, not in squats, bench and body lifts`() {
        val mechanics = Json { ignoreUnknownKeys = true }
            .decodeFromString<List<ExerciseMechanics>>(File("src/main/assets/exercise_mechanics.json").readText())
        val inFront = mechanics.filter { isBarInFront(it.id) }
        assertTrue(inFront.all { it.filmedBy == FilmKind.PLATE })
        val names = inFront.map { it.name }
        listOf("Deadlift (Barbell)", "Sumo Deadlift (Barbell)", "Overhead Press (Barbell)", "Curl (Barbell)").forEach { assertTrue(it, it in names) }
        assertTrue(names.none { "Squat" in it || "Bench" in it || "Dips" in it || "Pull-Up" in it || "Trap Bar" in it || "Behind" in it })
    }
}

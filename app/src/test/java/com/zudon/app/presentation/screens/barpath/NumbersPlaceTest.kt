package com.zudon.app.presentation.screens.barpath

import com.zudon.app.domain.model.BarPathSample
import com.zudon.app.domain.model.RepMetrics
import com.zudon.app.domain.model.VelocityAtHeight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NumbersPlaceTest {

    private val reps = listOf(
        RepMetrics(
            liftOffMs = 1000, concentricEndMs = 2000, romCm = 50.0, fullLockoutCm = 50.0, meanConcentricVelocityMs = 0.5,
            peakVelocity = VelocityAtHeight(0.8, 20.0, 1100), stickingPoint = null, secondPeak = null, driftMinCm = 0.0, driftMaxCm = 0.0,
            eccentricDurationMs = null, peakEccentricVelocityMs = null, series = emptyList()
        )
    )

    /** An upright video of 1080 × 1920: the label takes the top 180 px, the box is 520 × 430. */
    private val layout = NumbersLayout(FittedRect(22f, 180f, 1036f, 1718f), 520f, 430f, unit = 2.8f, isStrip = false)

    private fun lift(x: Double, fromY: Double, toY: Double) =
        (0..20).map { BarPathSample(timestampMs = 1000L + it * 50, xPx = x, yPx = fromY + (toY - fromY) * it / 20) }

    private fun corner(samples: List<BarPathSample>, plateRadiusPx: Double? = 150.0) =
        automaticCorner(layout, videoSpots(samples, reps, 1080, 1920, plateRadiusPx), readoutOnLeft(samples, reps, 1080))

    @Test
    fun `overhead press with the path at the top gets a bottom corner`() {
        assertEquals(NumbersPlace.BOTTOM_LEFT, corner(lift(600.0, 860.0, 230.0)))
        assertEquals(NumbersPlace.BOTTOM_RIGHT, corner(lift(480.0, 860.0, 230.0)))
    }

    @Test
    fun `deadlift with the path at the bottom keeps the top`() {
        assertEquals(NumbersPlace.TOP_LEFT, corner(lift(600.0, 1650.0, 1100.0)))
        assertEquals(NumbersPlace.TOP_RIGHT, corner(lift(480.0, 1650.0, 1100.0)))
    }

    @Test
    fun `without a path it stays at the top`() {
        assertEquals(NumbersPlace.TOP_LEFT, corner(emptyList()))
    }

    @Test
    fun `the plate counts, not only the line`() {
        // 80 px next to the box at the top: only a plate gets behind it.
        val samples = lift(622.0, 860.0, 230.0)
        assertEquals(NumbersPlace.TOP_LEFT, corner(samples, plateRadiusPx = null))
        assertEquals(NumbersPlace.BOTTOM_LEFT, corner(samples, plateRadiusPx = 150.0))
    }

    @Test
    fun `no free corner takes the one that covers least`() {
        val fromTopToBottom = lift(640.0, 1700.0, 300.0)
        val spots = videoSpots(fromTopToBottom, reps, 1080, 1920, 200.0)
        val corners = listOf(NumbersPlace.TOP_LEFT, NumbersPlace.TOP_RIGHT, NumbersPlace.BOTTOM_LEFT, NumbersPlace.BOTTOM_RIGHT)
        val covered = corners.associateWith { coveredBy(layout.boxAt(it), spots) }
        assertTrue(covered.values.all { it > 0.0 })
        val best = automaticCorner(layout, spots, onLeft = true)
        assertEquals(NumbersPlace.BOTTOM_LEFT, best)
        assertEquals(covered.values.min(), covered.getValue(best), 0.0)
    }

    @Test
    fun `only the reps count`() {
        val setup = BarPathSample(timestampMs = 100, xPx = 300.0, yPx = 300.0)
        val lost = BarPathSample(timestampMs = 1510, xPx = 300.0, yPx = 300.0, interpolated = true)
        assertEquals(NumbersPlace.TOP_LEFT, corner(listOf(setup, lost) + lift(600.0, 1650.0, 1100.0)))
    }

    @Test
    fun `a phone that moves later can bring the path behind the box`() {
        fun moved(up: Double) = doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, up, 0.0, 0.0, 1.0)
        val still = lift(300.0, 1300.0, 900.0).map { it.copy(stableXPx = it.xPx, stableYPx = it.yPx, homography = moved(0.0)) }
        val spots = videoSpots(still, reps, 1080, 1920, 50.0)
        assertEquals(0.0, coveredBy(layout.boxAt(NumbersPlace.TOP_LEFT), spots), 0.0)
        // After the lift everything in the picture is 500 px higher.
        val after = BarPathSample(timestampMs = 3000, xPx = 300.0, yPx = 400.0, stableXPx = 300.0, stableYPx = 900.0, homography = moved(500.0))
        val later = videoSpots(still + after, reps, 1080, 1920, 50.0)
        assertTrue(coveredBy(layout.boxAt(NumbersPlace.TOP_LEFT), later) > 0.0)
    }

    @Test
    fun `the box is inside the picture at every place and size`() {
        val sizes = listOf(1080f to 1920f, 720f to 1280f, 1080f to 1080f, 240f to 426f, 2160f to 3840f)
        sizes.forEach { (width, height) ->
            val scale = width / 1080f
            val room = FittedRect(40f + 22f * scale, 180f * scale, 1036f * scale, height - 202f * scale)
            val sized = NumbersLayout(room, 520f * scale, 430f * scale, unit = scale, isStrip = false)
            listOf(0f, 0.5f, 1f).forEach { across ->
                listOf(0f, 0.5f, 1f).forEach { down ->
                    val box = sized.boxAt(NumbersPlace(across, down))
                    assertTrue(box.left >= room.left - 0.01f && box.left + box.width <= room.left + room.width + 0.01f)
                    assertTrue(box.top >= room.top - 0.01f && box.top + box.height <= room.top + room.height + 0.01f)
                }
            }
        }
    }

    @Test
    fun `a finger outside the picture leaves the box at its edge`() {
        assertEquals(NumbersPlace.TOP_LEFT, layout.placeAt(-500f, -500f))
        assertEquals(NumbersPlace.BOTTOM_RIGHT, layout.placeAt(5000f, 5000f))
        // As big as its room: there is nowhere to go.
        assertEquals(NumbersPlace.TOP_LEFT, NumbersLayout(FittedRect(0f, 0f, 100f, 100f), 100f, 100f, 1f, false).placeAt(50f, 50f))
    }

    @Test
    fun `the same share is the same spot on the screen and in the export`() {
        val onScreen = NumbersLayout(FittedRect(7.333f, 60f, 345.333f, 572.667f), 173.333f, 143.333f, unit = 0.92f, isStrip = false)
        val dragged = onScreen.placeAt(100f, 300f)
        val screenBox = onScreen.boxAt(dragged)
        assertEquals(100f, screenBox.left, 0.01f)
        assertEquals(300f, screenBox.top, 0.01f)
        // The export is three times as big.
        val exported = layout.boxAt(dragged)
        assertEquals(300f, exported.left, 0.1f)
        assertEquals(900f, exported.top, 0.1f)
    }

    @Test
    fun `the strip goes to the nearest edge`() {
        val strip = NumbersLayout(FittedRect(0f, 118f, 1920f, 962f), 1920f, 148f, unit = 4.9f, isStrip = true)
        assertEquals(NumbersPlace.TOP_LEFT, strip.dropped(strip.placeAt(300f, 400f)))
        assertEquals(NumbersPlace.BOTTOM_LEFT, strip.dropped(strip.placeAt(-300f, 700f)))
        assertEquals(1080f - 148f, strip.boxAt(NumbersPlace.BOTTOM_LEFT).top, 0.01f)
        // The box stays where the finger left it.
        assertEquals(NumbersPlace(0.3f, 0.4f), layout.dropped(NumbersPlace(0.3f, 0.4f)))
    }

    @Test
    fun `a small box can be touched next to it too`() {
        val touch = FittedRect(100f, 100f, 200f, 20f).grownTo(48f)
        assertEquals(FittedRect(100f, 86f, 200f, 48f), touch)
        assertTrue(touch.contains(150f, 90f))
        assertTrue(!touch.contains(90f, 110f))
    }

    @Test
    fun `a new video starts at the automatic place`() {
        val state = BarPathCaptureUiState(videoPath = "a.mp4", movedNumbers = MovedNumbers("a.mp4", NumbersPlace(0.2f, 0.7f)))
        assertEquals(NumbersPlace(0.2f, 0.7f), state.numbersPlace)
        assertNull(state.copy(videoPath = "b.mp4").numbersPlace)
        // Another step and back with the same video keeps it.
        assertEquals(NumbersPlace(0.2f, 0.7f), state.withoutResult().numbersPlace)
    }

    @Test
    fun `size of the plate comes from the scale`() {
        val state = BarPathCaptureUiState(plateDiameterCm = "45", metersPerPixel = 0.0015)
        assertEquals(150.0, state.plateRadiusPx()!!, 1e-6)
        assertNull(state.copy(metersPerPixel = 0.0).plateRadiusPx())
    }

    @Test
    fun `TalkBack gets four corners for the box and two edges for the strip`() {
        assertEquals(5, numbersActions(isStrip = false).size)
        assertEquals(
            listOf("Move numbers to the top", "Move numbers to the bottom", "Back to the automatic place"), numbersActions(isStrip = true).map { it.first }
        )
        assertNull(numbersActions(isStrip = false).last().second)
    }
}

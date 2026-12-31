package com.zudon.app.domain.util

import com.zudon.app.domain.model.BarPathSample
import com.zudon.app.domain.usecase.AnalyzeVideoSetUseCase
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Frames on which the plate's outline jumped away and back, on a real 250 kg deadlift and on drawn tracks. */
class EdgeJumpsTest {
    private val useCase = AnalyzeVideoSetUseCase()

    /** docs/edge_jumps/deadlift_250_track.csv: the track as the app exported it, before the repair. */
    private val deadlift: List<BarPathSample> by lazy {
        val rows = File("../docs/edge_jumps/deadlift_250_track.csv").readLines().filter { it.isNotBlank() }.map { it.split(',') }
        val column = rows.first().withIndex().associate { (i, name) -> name to i }
        rows.drop(1).map { row ->
            fun text(name: String) = row[column.getValue(name)]
            fun number(name: String) = text(name).toDoubleOrNull()
            BarPathSample(
                timestampMs = text("t").toLong(), xPx = number("xImg")!!, yPx = number("yImg")!!,
                stableXPx = number("xRef"), stableYPx = number("yRef"), interpolated = text("lost") == "true",
                confidence = number("confidence"), edgeScore = number("edgeScore"), byEdge = text("method") == "edge",
                otherXPx = number("xOther"), otherYPx = number("yOther"),
            )
        }
    }

    @Test
    fun `exactly the 8 jumps of the deadlift are repaired`() {
        val cleaned = useCase.cleanTrack(deadlift, SCALE)
        assertEquals(JUMPS, cleaned.filter { it.interpolated }.map { it.timestampMs })
        cleaned.zip(deadlift).forEach { (now, before) ->
            if (now.interpolated) {
                assertTrue("moved back down at ${now.timestampMs}", now.stableYPx!! - before.stableYPx!! > 0.015 / SCALE)
            } else {
                assertEquals(before, now)
            }
        }
        // The bar bounces on the floor: real movement.
        assertTrue(cleaned.filter { it.timestampMs in 13198..13465 }.none { it.interpolated })
    }

    @Test
    fun `a repaired track stays as it is when it is opened again`() {
        val once = useCase.cleanTrack(deadlift, SCALE)
        assertEquals(once, useCase.cleanTrack(once, SCALE))
    }

    @Test
    fun `the numbers of the repaired deadlift`() {
        val reps = useCase.execute(useCase.cleanTrack(deadlift, SCALE), SCALE, massKg = 250.0)
        assertEquals(1, reps.size)
        val metrics = reps.single().analysis.metrics!!
        assertEquals(0.358, metrics.peakVelocity.velocityMs, 0.01)
        assertEquals(17.0, metrics.peakVelocity.heightCm, 3.0)
        assertEquals(0.29, metrics.stickingPoint!!.velocityMs, 0.015)
        assertEquals(29.0, metrics.stickingPoint!!.heightCm, 3.0)
        assertEquals(0.34, metrics.secondPeak!!.velocityMs, 0.015)
        assertEquals(42.0, metrics.secondPeak!!.heightCm, 3.0)
    }

    /** 1 px = 1 mm, a frame every 33 ms, the template 5 px beside the edge. */
    private fun sample(i: Int, y: Double, score: Double = 1.0, templateY: Double? = y) = BarPathSample(
        i * 33L, 500.0, y, stableXPx = 500.0, stableYPx = y, confidence = 0.9, edgeScore = score, byEdge = true,
        otherXPx = templateY?.let { 505.0 }, otherYPx = templateY,
    )

    private fun lostIn(samples: List<BarPathSample>) =
        EdgeJumps.markLost(samples, 0.001).withIndex().filter { it.value.interpolated }.map { it.index }

    @Test
    fun `another point after a new tap is no jump`() {
        assertEquals(emptyList<Int>(), lostIn((0 until 40).map { sample(it, 1000.0, templateY = if (it < 20) 1000.0 else 1030.0) }))
    }

    @Test
    fun `without a template only a doubtful edge that jumps away and back is lost`() {
        fun rising(score: Double) = (0 until 40).map { i ->
            val isJump = i == 20 || i == 21
            sample(i, 1000.0 - 10 * i - if (isJump) 22 else 0, if (isJump) score else 1.0, templateY = null)
        }
        assertEquals(listOf(20, 21), lostIn(rising(0.72)))
        assertEquals(emptyList<Int>(), lostIn(rising(0.98)))
    }

    @Test
    fun `a bar that turns on the floor stays, also with a blurred edge and no template`() {
        val falling = (0 until 40).map { i ->
            val y = if (i <= 20) 1000.0 + 40 * i else 1800.0 - 25 * (i - 20)
            sample(i, y, if (i == 20) 0.7 else 1.0, templateY = null)
        }
        assertEquals(emptyList<Int>(), lostIn(falling))
    }

    @Test
    fun `a clip that goes by the template keeps its frames when the edge jumps`() {
        val samples = (0 until 40).map { i ->
            sample(i, 1000.0, templateY = if (i == 20) 960.0 else 1000.0).copy(byEdge = false)
        }
        assertFalse(EdgeJumps.markLost(samples, 0.001).any { it.interpolated })
    }

    private companion object {
        /** m per px of this video, from its height_cm and yRef. */
        const val SCALE = 0.00060380
        val JUMPS = listOf(9666L, 9766L, 9866L, 9966L, 12398L, 12432L, 12632L, 12732L)
    }
}

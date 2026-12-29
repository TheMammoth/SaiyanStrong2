package com.zudon.app.util.barpath

import kotlin.math.hypot
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Point
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc

/** The repair of v0.168.1: the second look at a tap, the last step to the sharpest edge, and when HIDDEN is said. */
class PlateFinderRepairTest {

    private val finder = PlateFinder()

    private fun scene(): Mat {
        val m = Mat(H, W, CvType.CV_8UC1)
        Core.randu(m, 60.0, 120.0)
        Imgproc.GaussianBlur(m, m, Size(3.0, 3.0), 0.0)
        return m
    }

    private fun Mat.disc(x: Int, y: Int, radius: Int, brightness: Double, thickness: Int = -1) =
        Imgproc.circle(this, Point(x.toDouble(), y.toDouble()), radius, Scalar(brightness), thickness, Imgproc.LINE_AA)

    private fun Mat.toFrame(timestampMs: Long = 0L) = plateFrame(this, timestampMs, scale = 1.0).also { release() }

    /** A plate's edge as a thin line, 99 px, inside a wide soft shadow that is up to 17% bigger and off centre. */
    @Test
    fun `the second look finds the right circle when the first search stops on a wider one`() {
        Core.setRNGSeed(5)
        val m = scene()
        for (more in 7 downTo 0) m.disc(324, 241, 109 + more, 85.0 + 4 * more)
        m.disc(320, 250, 100, 115.0, thickness = 2)
        m.disc(320, 250, 14, 200.0)
        val found = finder.clearestAt(listOf(m.toFrame() to PlateTap(0L, 286.0, 289.0)))!!.outlines.single()
        assertEquals("x", 320.0, found.x, 3.0)
        assertEquals("y", 250.0, found.y, 3.0)
        assertEquals("a", 98.0, found.a, 4.0)
        assertEquals("b", 98.0, found.b, 4.0)
    }

    /** A plate of 100 px on a bar that goes up, with grey posts in front of it. */
    private fun rising(vararg postsX: Double): List<PlateFrame> {
        Core.setRNGSeed(5)
        return HEIGHTS.mapIndexed { i, y ->
            val m = scene()
            m.disc(320, y, 100, 25.0)
            m.disc(320, y, 14, 200.0)
            postsX.forEach { x -> Imgproc.rectangle(m, Point(x - 28, 0.0), Point(x + 28, H.toDouble()), Scalar(150.0), -1) }
            m.toFrame(timestampMs = i.toLong())
        }
    }

    private fun biggest(frames: List<PlateFrame>, followedRadius: Double = 100.0): BiggestPlate = runBlocking {
        val followed = PlateOutline(320.0, HEIGHTS.first().toDouble(), followedRadius, followedRadius)
        finder.biggestAround(followed, frames, HEIGHTS.map { 320.0 to it.toDouble() }, emptyList())!!
    }

    @Test
    fun `a clear plate is never called hidden`() {
        val clear = biggest(rising())
        assertFalse(clear.partHidden)
        assertTrue("seen ${clear.seenAllRound}", clear.seenAllRound >= PlateFinder.SURE_SEEN)
        assertEquals("a", 100.0, clear.a, 2.0)
        assertEquals("b", 100.0, clear.b, 2.0)

        // Followed inside the plate, where there's no edge at all: the plate itself is good enough, so that doesn't count.
        val goodAroundNothing = biggest(rising(), followedRadius = 60.0)
        assertEquals("a", 100.0, goodAroundNothing.a, 2.0)
        assertFalse(goodAroundNothing.partHidden)
    }

    @Test
    fun `one covered side is not hidden, two are`() {
        assertFalse(biggest(rising(236.0)).partHidden)
        for ((left, right) in listOf(236.0 to 404.0, 230.0 to 410.0, 240.0 to 400.0)) {
            assertTrue("posts at $left and $right", biggest(rising(left, right)).partHidden)
        }
    }

    private fun views() = rising().mapIndexed { i, frame -> PlateView(frame.edges, 320.0, HEIGHTS[i].toDouble()) }

    @Test
    fun `the last step goes to the edge and never further than its limits`() {
        val views = views()
        for (near in listOf(PlateOutline(3.0, -2.0, 103.0, 98.0), PlateOutline(-4.0, 3.0, 97.0, 97.0))) {
            val found = toSharpestEdge(views, near, score = 1.0, sideCovered = false)
            assertEquals("x", 0.0, found.x, 1.0)
            assertEquals("y", 0.0, found.y, 1.0)
            assertEquals("a", 100.5, found.a, 1.0)
            assertEquals("b", 100.5, found.b, 1.0)
        }

        val far = PlateOutline(12.0, -6.0, 106.0, 106.0)
        val moved = toSharpestEdge(views, far, score = 1.0, sideCovered = false)
        assertTrue("it moved", moved != far)
        assertTrue("size", maxOf(far.a - moved.a, far.b - moved.b) <= 0.04 * far.radius + 1e-6)
        assertTrue("centre", hypot(moved.x - far.x, moved.y - far.y) <= 0.08 * far.radius + 1e-6)
    }

    @Test
    fun `the last step leaves a plate with a less clear edge alone`() {
        val views = views()
        val near = PlateOutline(3.0, -2.0, 103.0, 98.0)
        assertEquals(near, toSharpestEdge(views, near, score = 0.969, sideCovered = false))
        assertTrue(toSharpestEdge(views, near, score = 0.97, sideCovered = false) != near)
    }

    private companion object {
        const val W = 640
        const val H = 480
        val HEIGHTS = listOf(300, 260, 220, 190)

        @BeforeClass
        @JvmStatic
        fun loadOpenCv() {
            nu.pattern.OpenCV.loadLocally()
        }
    }
}

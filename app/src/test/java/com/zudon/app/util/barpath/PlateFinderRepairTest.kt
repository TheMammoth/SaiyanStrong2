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

    private companion object {
        const val W = 640
        const val H = 480

        @BeforeClass
        @JvmStatic
        fun loadOpenCv() {
            nu.pattern.OpenCV.loadLocally()
        }
    }
}

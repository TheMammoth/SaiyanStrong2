package com.saiyanstrong.util.barpath

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
import kotlin.math.abs

/** Real OpenCV (desktop natives) on synthetic plates over a textured gym background. */
class PlateCircleDetectorTest {

    private fun scene(): Mat {
        val m = Mat(H, W, CvType.CV_8UC1)
        Core.randu(m, 60.0, 120.0)
        Imgproc.GaussianBlur(m, m, Size(3.0, 3.0), 0.0)
        return m
    }

    /** A dark bumper with a bright hub; [ry] < [rx] = viewed from slightly above (oval). */
    private fun drawPlate(m: Mat, cx: Double, cy: Double, rx: Double, ry: Double = rx) {
        Imgproc.ellipse(m, Point(cx, cy), Size(rx, ry), 0.0, 0.0, 360.0, Scalar(30.0), -1, Imgproc.LINE_AA)
        Imgproc.circle(m, Point(cx, cy), 20, Scalar(200.0), -1, Imgproc.LINE_AA)
    }

    @Test
    fun `finds the plate around a tap on the hub`() {
        val m = scene()
        drawPlate(m, 320.0, 250.0, 110.0)
        val c = detectPlateCircle(m, 324.0, 246.0)
        m.release()
        assertTrue(c.detected)
        assertEquals(320.0, c.centerX, 3.0)
        assertEquals(250.0, c.centerY, 3.0)
        assertEquals(110.0, c.radiusPx, 2.0)
    }

    @Test
    fun `oval plate uses the horizontal radius`() {
        val m = scene()
        drawPlate(m, 320.0, 250.0, rx = 110.0, ry = 95.0)
        val c = detectPlateCircle(m, 320.0, 250.0)
        m.release()
        assertTrue(c.detected)
        assertEquals(110.0, c.radiusPx, 2.0)
    }

    @Test
    fun `picks the plate under the tap when two are in view`() {
        val m = scene()
        drawPlate(m, 170.0, 250.0, 80.0)
        drawPlate(m, 470.0, 250.0, 80.0)
        val c = detectPlateCircle(m, 465.0, 255.0)
        m.release()
        assertTrue(c.detected)
        assertEquals(470.0, c.centerX, 3.0)
    }

    @Test
    fun `no plate falls back to a default circle at the tap`() {
        val m = scene()
        val c = detectPlateCircle(m, 300.0, 200.0)
        m.release()
        assertFalse(c.detected)
        assertEquals(300.0, c.centerX, 0.0)
        assertEquals(PlateCircleDetector.DEFAULT_RADIUS_WIDTH_FRACTION * W, c.radiusPx, 1e-9)
    }

    @Test
    fun `closest circle must contain the tap`() {
        val near = CircleCandidate(100.0, 100.0, 50.0)
        val far = CircleCandidate(400.0, 100.0, 50.0)
        assertEquals(near, closestCircle(listOf(far, near), 110.0, 95.0))
        assertNull(closestCircle(listOf(near, far), 250.0, 100.0))
    }

    @Test
    fun `horizontal radius from the strongest edges either side`() {
        val width = 200
        // Dark disc from x = 60 to x = 140 (radius 40 around 100) on a brighter background, 3 rows.
        val row = IntArray(width) { x -> if (x in 60..140) 30 else 100 }
        val gray = row + row + row
        assertEquals(40.0, horizontalRadius(gray, width, 3, centerX = 100.0, radius = 36.0)!!, 1.0)
        // Right edge cut off by the frame → the left side alone.
        val cut = IntArray(120) { x -> if (x >= 60) 30 else 100 }
        assertEquals(40.0, horizontalRadius(cut + cut + cut, 120, 3, centerX = 100.0, radius = 40.0)!!, 1.0)
        // Flat → nothing.
        assertNull(horizontalRadius(IntArray(600) { 80 }, 200, 3, centerX = 100.0, radius = 40.0))
    }

    @Test
    fun `scale from the plate diameter`() {
        val m = metersPerPixel(plateDiameterMeters = 0.45, diameterPx = 375.0)
        assertEquals(0.0012, m, 1e-12)
        assertEquals("1 px = 1.2 mm", scaleLabel(m))
        assertTrue(abs(1.0 / m - 833.333) < 0.01)
    }

    companion object {
        private const val W = 640
        private const val H = 480

        @BeforeClass
        @JvmStatic
        fun loadOpenCv() {
            nu.pattern.OpenCV.loadLocally()
            Core.setRNGSeed(5)
        }
    }
}

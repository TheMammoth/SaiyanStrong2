package com.saiyanstrong.util.barpath

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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
import kotlin.math.cos

/** Real OpenCV (desktop natives) on synthetic plates with a ring inside the rim. */
class PlateEllipseFitTest {

    private fun scene(): Mat {
        val m = Mat(480, 640, CvType.CV_8UC1)
        Core.randu(m, 80.0, 110.0)
        Imgproc.GaussianBlur(m, m, Size(5.0, 5.0), 0.0)
        return m
    }

    private fun plate(rx: Double, ry: Double, rotation: Double = 0.0): Mat = scene().also { m ->
        fun disc(share: Double, gray: Double) = Imgproc.ellipse(
            m, Point(320.0, 240.0), Size(rx * share, ry * share), rotation, 0.0, 360.0, Scalar(gray), -1, Imgproc.LINE_AA
        )
        disc(1.0, 30.0)
        disc(0.9, 65.0)
        disc(0.86, 35.0)
        disc(0.4, 170.0)
    }

    private fun fit(m: Mat, radius: Double): PlateEllipse? = fitPlateEllipse(m, 322.0, 238.0, radius).also { m.release() }

    @Test
    fun `longest axis is the true size at 0, 10, 20 and 30 degrees`() {
        for (deg in listOf(0.0, 10.0, 20.0, 30.0)) {
            val short = 130 * cos(Math.toRadians(deg))
            val turned = fit(plate(rx = short, ry = 130.0), radius = 126.0)!!
            assertEquals("turned $deg", 260.0, turned.longest, 5.0)
            val tilted = fit(plate(rx = 130.0, ry = short), radius = 126.0)!!
            assertEquals("tilted $deg", 260.0, tilted.longest, 5.0)
            if (deg >= 20.0) {
                assertTrue("turned $deg: the height is the long side", turned.height > turned.width)
                assertTrue("tilted $deg: the width is the long side", tilted.width > tilted.height)
            }
        }
    }

    @Test
    fun `starting on the inner ring still finds the rim`() {
        assertEquals(260.0, fit(plate(130.0, 130.0), radius = 117.0)!!.longest, 5.0)
    }

    @Test
    fun `slanted outline keeps its rotation`() {
        val e = fit(plate(rx = 130.0, ry = 112.0, rotation = 30.0), radius = 122.0)
        assertNotNull(e)
        assertEquals(30.0, e!!.rotationDeg, 5.0)
        assertEquals(224.0, e.height, 6.0)
    }

    @Test
    fun `no plate gives nothing`() {
        val blank = Mat(480, 640, CvType.CV_8UC1, Scalar(90.0))
        assertNull(fit(blank, radius = 120.0))
    }

    companion object {
        @BeforeClass
        @JvmStatic
        fun loadOpenCv() {
            nu.pattern.OpenCV.loadLocally()
            Core.setRNGSeed(5)
        }
    }
}

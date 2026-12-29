package com.zudon.app.util.barpath

import com.zudon.app.data.video.AnalysisFrame
import com.zudon.app.domain.model.BodyPoint
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.Point
import org.opencv.core.Scalar
import org.opencv.imgproc.Imgproc
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/** The belt of a pull-up or a dip, followed as a pattern with the real OpenCV path: a drawn body that goes up and down and leans. */
class BeltFollowTest {

    /** Where the tapped spot on the belt is, and how far the body leans. */
    private class Pose(val timestampUs: Long, val x: Double, val y: Double, val leanDeg: Double)

    /** Two reps: 20 cm up, leaning by 25° at the top, and back. */
    private val poses = List(41) { i ->
        val share = sin(i * PI / 20).let { it * it }
        Pose(i * 33_333L, 320 + 8 * sin(i / 9.0), 200 + 60 * share, 25 * share)
    }

    private fun render(pose: Pose): Mat {
        val frame = Mat()
        background.copyTo(frame)
        val lean = pose.leanDeg * PI / 180
        /** From the tapped spot, in cm. */
        fun box(left: Double, top: Double, right: Double, bottom: Double, value: Double) {
            val corners = listOf(left to top, right to top, right to bottom, left to bottom).map { (dx, dy) ->
                Point(
                    ((pose.x + (dx * cos(lean) - dy * sin(lean)) * PX_PER_CM) * 16).roundToInt().toDouble(),
                    ((pose.y + (dx * sin(lean) + dy * cos(lean)) * PX_PER_CM) * 16).roundToInt().toDouble()
                )
            }
            Imgproc.fillConvexPoly(frame, MatOfPoint(*corners.toTypedArray()), Scalar(value), Imgproc.LINE_AA, 4)
        }
        box(-3.0, -30.0, 21.0, -2.0, 225.0) // shirt
        box(-3.0, 2.0, 21.0, 25.0, 150.0) // shorts
        box(-3.0, -2.0, 21.0, 2.0, 25.0) // the side of a dark belt
        box(1.0, -3.0, 2.5, 3.0, 90.0) // a loop
        return frame
    }

    private val frames: Flow<AnalysisFrame> = flow {
        poses.forEachIndexed { i, pose ->
            val frame = render(pose)
            try {
                emit(AnalysisFrame(i, pose.timestampUs, frame, frame.cols(), frame.rows(), 1.0))
            } finally {
                frame.release()
            }
        }
    }

    private val mark = beltMark(BodyPoint(poses[0].x, poses[0].y), PX_PER_CM, atMs = 1)

    @Test
    fun `the pattern goes 6 cm to each side and the mask 22 cm, without a plate`() {
        assertEquals(6 * PX_PER_CM, PlateHubTracker.TEMPLATE_RADIUS_FACTOR * mark.plateRadiusPx!!, 1e-9)
        assertEquals(22 * PX_PER_CM, mark.maskRadiusPx!!, 1e-9)
        assertNull(mark.outline)
        assertTrue(mark.laterTaps.isEmpty())
    }

    @Test
    fun `a belt that leans by 25 degrees and back is followed within 2 cm`() = runBlocking {
        val result = trackHub(
            frames, ReferenceTap(mark.atMs * 1000, mark.xPx, mark.yPx), plateRadiusPx = mark.plateRadiusPx, maskRadiusPx = mark.maskRadiusPx
        )
        assertTrue("$result", result is HubTrackResult.Success)
        val points = (result as HubTrackResult.Success).points
        assertEquals(poses.size, points.size)
        points.zip(poses).forEach { (point, pose) ->
            val offCm = hypot(point.xImg - pose.x, point.yImg - pose.y) / PX_PER_CM
            assertFalse("lost at ${pose.leanDeg}°", point.isLost)
            assertTrue("$offCm cm off at ${pose.leanDeg}°", offCm < 2.0)
        }
    }

    companion object {
        private const val PX_PER_CM = 3.0
        private lateinit var background: Mat

        @BeforeClass
        @JvmStatic
        fun loadOpenCv() {
            nu.pattern.OpenCV.loadLocally()
            background = Mat(480, 640, CvType.CV_8UC1)
            Core.setRNGSeed(7)
            Core.randu(background, 50.0, 130.0)
            Imgproc.GaussianBlur(background, background, org.opencv.core.Size(3.0, 3.0), 0.0)
        }

        @AfterClass
        @JvmStatic
        fun release() = background.release()
    }
}

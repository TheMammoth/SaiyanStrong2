package com.saiyanstrong.util.barpath

import com.saiyanstrong.data.video.AnalysisFrame
import com.saiyanstrong.domain.model.CameraModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Point
import org.opencv.core.Rect
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import java.util.Random
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Real OpenCV (desktop natives) on synthetic hand-held footage: a static textured gym, a plate
 * rising through it, a textured "lifter" moving next to the plate (inside the masked band), and
 * every frame warped by a known camera shake. The compensated hub point must land back on the
 * plate's true position in the reference (first) frame.
 */
class CameraMotionCompensatorTest {

    private data class Shot(val timestampUs: Long, val plateX: Double, val plateY: Double, val camera: DoubleArray, val flatBackground: Boolean = false)

    /**
     * Camera = rotation about the centre + translation; identity at frame 0 (the reference).
     * [speed] 1 = fast jitter that changes direction every few frames; 0.2 = slow hand-held sway.
     */
    private fun shake(i: Int, amplitude: Double = 1.0, speed: Double = 1.0): DoubleArray {
        val angle = Math.toRadians(0.6 * sin(0.9 * speed * i)) * amplitude
        val dx = 10.0 * sin(0.7 * speed * i) * amplitude
        val dy = 7.0 * sin(1.1 * speed * i) * amplitude
        val c = cos(angle)
        val s = sin(angle)
        val cx = W / 2.0
        val cy = H / 2.0
        return doubleArrayOf(c, -s, cx - c * cx + s * cy + dx, s, c, cy - s * cx - c * cy + dy, 0.0, 0.0, 1.0)
    }

    private fun shots(count: Int = 24, amplitude: Double = 1.0, speed: Double = 1.0): List<Shot> {
        var ts = 0L
        return List(count) { i ->
            Shot(ts, 320.0 + 4.0 * sin(i / 4.0), 400.0 - 9.0 * i, shake(i, amplitude, speed)).also {
                ts += if (i % 2 == 0) 33_333 else 50_000
            }
        }
    }

    private fun render(shot: Shot): Mat {
        val world = Mat()
        if (shot.flatBackground) Mat(H, W, CvType.CV_8UC1, Scalar(90.0)).copyTo(world) else background.copyTo(world)
        // The lifter: a big textured block beside the plate that moves differently from the camera.
        val lifterX = (shot.plateX + 50).toInt()
        val lifterY = (shot.plateY - 150).toInt().coerceIn(0, H - LIFTER_H)
        val roi = world.submat(Rect(lifterX, lifterY, LIFTER_W, LIFTER_H))
        lifter.copyTo(roi)
        roi.release()
        fun circle(dx: Double, dy: Double, radius: Double, value: Double) = Imgproc.circle(
            world, Point((shot.plateX + dx) * 16, (shot.plateY + dy) * 16), (radius * 16).toInt(), Scalar(value), -1, Imgproc.LINE_AA, 4,
        )
        circle(0.0, 0.0, 40.0, 200.0)
        circle(0.0, 0.0, 12.0, 40.0)
        circle(22.0, -8.0, 5.0, 120.0)
        val camera = Mat(3, 3, CvType.CV_64F)
        camera.put(0, 0, *shot.camera)
        val frame = Mat()
        Imgproc.warpPerspective(world, frame, camera, Size(W.toDouble(), H.toDouble()), Imgproc.INTER_LINEAR)
        camera.release()
        world.release()
        return frame
    }

    private fun framesOf(shots: List<Shot>): Flow<AnalysisFrame> = flow {
        shots.forEachIndexed { i, s ->
            val m = render(s)
            try {
                emit(AnalysisFrame(i, s.timestampUs, m, W, H, 1.0))
            } finally {
                m.release()
            }
        }
    }

    private fun track(shots: List<Shot>, orbStride: Int = 1, timings: StageTimings? = null): HubTrackResult.Success {
        val result = runBlocking {
            trackHub(framesOf(shots), ReferenceTap(0, shots[0].plateX, shots[0].plateY), orbStride = orbStride, timings = timings)
        }
        assertTrue("expected success, got $result", result is HubTrackResult.Success)
        return result as HubTrackResult.Success
    }

    @Test
    fun `camera shake is removed from the hub point`() {
        val shots = shots()
        val points = track(shots).points
        var maxRawError = 0.0
        points.zip(shots).forEach { (p, s) ->
            assertFalse("low stability at ${s.timestampUs}", p.lowStability)
            val compensatedError = hypot(p.xRef - s.plateX, p.yRef - s.plateY)
            assertTrue("compensated error $compensatedError at ${s.timestampUs}", compensatedError < 1.0)
            maxRawError = maxOf(maxRawError, hypot(p.xImg - s.plateX, p.yImg - s.plateY))
        }
        assertTrue("the shake should move the raw point (max $maxRawError px)", maxRawError > 8.0)
    }

    @Test
    fun `no camera motion leaves the point unchanged`() {
        val shots = shots(amplitude = 0.0)
        track(shots).points.forEach { p ->
            assertEquals(p.xImg, p.xRef, 0.5)
            assertEquals(p.yImg, p.yRef, 0.5)
        }
    }

    @Test
    fun `ORB every second frame interpolates the homography in between`() {
        // Slow sway: interpolation holds. (With the fast jitter above it misses by ~5 px on the
        // skipped frames — every-2nd-frame mode only suits shake that's slow vs the frame rate.)
        val shots = shots(count = 25, speed = 0.2)  // ends on a frame that runs ORB
        val timings = StageTimings()
        val points = track(shots, orbStride = 2, timings = timings).points
        assertEquals(12, timings.orbFrames)
        points.zip(shots).forEach { (p, s) ->
            assertTrue("compensated error at ${s.timestampUs}", hypot(p.xRef - s.plateX, p.yRef - s.plateY) < 1.0)
        }
    }

    @Test
    fun `featureless frames are LOW_STABILITY and reuse the last good homography`() {
        val shots = shots(amplitude = 0.0).mapIndexed { i, s -> if (i in 8..10) s.copy(flatBackground = true) else s }
        val points = track(shots).points
        assertEquals(listOf(8, 9, 10), points.indices.filter { points[it].lowStability })
        (8..10).forEach { i ->
            // Last good homography here is ~identity (camera still), so the point barely moves.
            assertEquals(points[i].xImg, points[i].xRef, 0.5)
            assertEquals(points[i].yImg, points[i].yRef, 0.5)
        }
    }

    @Test
    fun `samples carry raw position for the overlay and compensated for the physics`() {
        val shots = shots()
        val result = track(shots)
        val samples = toSamples(result)
        samples.zip(result.points).forEach { (s, p) ->
            assertEquals(p.xImg, s.xPx, 1e-9)
            assertEquals(p.yRef, s.stableYPx!!, 1e-9)
        }
    }

    @Test
    fun `mask band is two plate diameters wide and clamped to the frame`() {
        assertEquals(200 to 440, maskBand(640, 320.0, 60.0))
        assertEquals(0 to 150, maskBand(640, 30.0, 60.0))
    }

    @Test
    fun `background in one corner uses the simple camera model and stays accurate`() {
        // Everything but the top-left corner is blank, so a homography could bend freely at the plate.
        fun cornerOnly(camera: DoubleArray): Mat {
            val world = Mat(H, W, CvType.CV_8UC1, Scalar(90.0))
            val corner = Rect(0, 0, 230, 220)
            val from = background.submat(corner)
            val to = world.submat(corner)
            from.copyTo(to)
            val matrix = Mat(3, 3, CvType.CV_64F)
            matrix.put(0, 0, *camera)
            val frame = Mat()
            Imgproc.warpPerspective(world, frame, matrix, Size(W.toDouble(), H.toDouble()))
            listOf(from, to, world, matrix).forEach { it.release() }
            return frame
        }
        val camera = shake(3)
        val reference = cornerOnly(Homography.IDENTITY)
        val moved = cornerOnly(camera)
        val estimate = CameraMotionCompensator(reference, 440.0, 60.0).use { it.estimate(moved, 440.0) }
        assertEquals(CameraModel.SIMILARITY, estimate.model)
        assertEquals(1, estimate.quarters)
        val (x, y) = Homography.apply(camera, 440.0, 300.0)
        val (backX, backY) = Homography.apply(estimate.homography!!, x, y)
        assertTrue(hypot(backX - 440.0, backY - 300.0) < 2.0)
        reference.release()
        moved.release()
    }

    @Test
    fun `a quarter counts from five points`() {
        val topLeft = List(5) { Point(10.0 + it, 10.0) }
        val bottomRight = List(4) { Point(600.0 + it, 400.0) }
        assertEquals(1, quartersCovered(topLeft + bottomRight, W, H))
        assertEquals(2, quartersCovered(topLeft + bottomRight + Point(610.0, 410.0), W, H))
    }

    @Test
    fun `homography helpers`() {
        val shift = doubleArrayOf(1.0, 0.0, 5.0, 0.0, 1.0, -3.0, 0.0, 0.0, 1.0)
        assertEquals(15.0 to 17.0, Homography.apply(shift, 10.0, 20.0))
        val doubled = DoubleArray(9) { shift[it] * 2 }
        assertEquals(15.0 to 17.0, Homography.apply(Homography.normalize(doubled), 10.0, 20.0))
        val half = Homography.lerp(Homography.IDENTITY, shift, 0.5)
        assertEquals(12.5 to 18.5, Homography.apply(half, 10.0, 20.0))
    }

    @Test
    fun `skipped homographies are interpolated in time and clamped at the ends`() {
        val shift = doubleArrayOf(1.0, 0.0, 30.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0)
        val filled = interpolateHomographies(
            listOf(0L, 10L, 40L, 50L),
            listOf(null, Homography.IDENTITY, null, shift),
        )
        assertEquals(Homography.IDENTITY.toList(), filled[0].toList())  // before the first known
        assertEquals(22.5, filled[2][2], 1e-9)  // 30 µs of 40 → 3/4 of the 30 px shift
        assertEquals(shift.toList(), filled[3].toList())
    }

    companion object {
        private const val W = 640
        private const val H = 480
        private const val LIFTER_W = 90
        private const val LIFTER_H = 220
        private lateinit var background: Mat
        private lateinit var lifter: Mat

        @BeforeClass
        @JvmStatic
        fun loadOpenCv() {
            nu.pattern.OpenCV.loadLocally()
            Core.setRNGSeed(11)
            background = Mat(H, W, CvType.CV_8UC1)
            Core.randu(background, 60.0, 120.0)
            Imgproc.GaussianBlur(background, background, Size(3.0, 3.0), 0.0)
            // Rack, plates on the wall, windows: hard-edged shapes give ORB stable corners.
            val random = Random(3)
            repeat(120) {
                val x = random.nextInt(W - 20)
                val y = random.nextInt(H - 20)
                Imgproc.rectangle(
                    background, Point(x.toDouble(), y.toDouble()),
                    Point((x + 6 + random.nextInt(30)).toDouble(), (y + 6 + random.nextInt(30)).toDouble()),
                    Scalar(random.nextInt(256).toDouble()), -1,
                )
            }
            lifter = Mat(LIFTER_H, LIFTER_W, CvType.CV_8UC1)
            Core.randu(lifter, 0.0, 255.0)
        }

        @AfterClass
        @JvmStatic
        fun release() {
            background.release()
            lifter.release()
        }
    }
}

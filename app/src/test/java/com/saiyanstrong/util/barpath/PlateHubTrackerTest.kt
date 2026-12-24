package com.saiyanstrong.util.barpath

import com.saiyanstrong.data.video.AnalysisFrame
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
import org.opencv.core.Scalar
import org.opencv.imgproc.Imgproc
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Runs the real OpenCV path (desktop natives) on synthetic video: a textured "plate" moving over a
 * static noisy background, drawn anti-aliased at sub-pixel positions, with uneven frame intervals.
 */
class PlateHubTrackerTest {

    private data class Truth(val timestampUs: Long, val x: Double, val y: Double, val visible: Boolean = true)

    /** Rising [speed] px/frame from [startY] with a little sideways drift; 33 ms / 50 ms alternating gaps. */
    private fun liftPath(count: Int = 30, speed: Double = 9.3, startY: Double = 400.0): List<Truth> {
        var ts = 0L
        return List(count) { i ->
            val t = Truth(ts, 320.0 + 6.0 * sin(i / 5.0), startY - speed * i)
            ts += if (i % 2 == 0) 33_333 else 50_000
            t
        }
    }

    private fun render(t: Truth, scale: Double = 1.0): Mat {
        val frame = Mat()
        background.copyTo(frame)
        if (t.visible) {
            // shift = 4: coordinates in 1/16 px, so the plate sits at true sub-pixel positions.
            fun circle(dx: Double, dy: Double, radius: Double, value: Double) = Imgproc.circle(
                frame, Point((t.x + dx) * 16, (t.y + dy) * 16), (radius * 16).toInt(), Scalar(value), -1, Imgproc.LINE_AA, 4,
            )
            circle(0.0, 0.0, 40.0, 200.0)   // plate
            circle(0.0, 0.0, 12.0, 40.0)    // hub
            circle(22.0, -8.0, 5.0, 120.0)  // a mark on the plate, so the pattern isn't symmetric
        }
        if (scale == 1.0) return frame
        val scaled = Mat()
        Imgproc.resize(frame, scaled, org.opencv.core.Size(), scale, scale, Imgproc.INTER_AREA)
        frame.release()
        return scaled
    }

    private fun framesOf(path: List<Truth>, scale: Double = 1.0): Flow<AnalysisFrame> = flow {
        path.forEachIndexed { i, t ->
            val m = render(t, scale)
            try {
                emit(AnalysisFrame(i, t.timestampUs, m, m.cols(), m.rows(), scale))
            } finally {
                m.release()
            }
        }
    }

    private fun success(result: HubTrackResult): HubTrackResult.Success {
        assertTrue("expected success, got $result", result is HubTrackResult.Success)
        return result as HubTrackResult.Success
    }

    @Test
    fun `tracks a moving plate forwards with sub-pixel accuracy`() = runBlocking {
        val path = liftPath()
        val result = success(trackHub(framesOf(path), ReferenceTap(0, path[0].x, path[0].y)))

        assertEquals(path.size, result.points.size)
        result.points.zip(path).forEach { (p, t) ->
            assertEquals(t.timestampUs, p.timestampUs)
            assertFalse("lost at ${t.timestampUs}", p.isLost)
            assertTrue("score ${p.confidence}", p.confidence > 0.7)
            assertTrue("error ${hypot(p.xImg - t.x, p.yImg - t.y)} at ${t.timestampUs}", hypot(p.xImg - t.x, p.yImg - t.y) < 0.35)
        }
    }

    @Test
    fun `reference in the middle tracks backwards to the start too`() = runBlocking {
        val path = liftPath()
        val ref = path[15]
        val points = mutableListOf<TrackPoint>()
        val result = success(trackHub(framesOf(path), ReferenceTap(ref.timestampUs, ref.x, ref.y), onPoint = { points += it }))

        assertEquals(path.size, result.points.size)
        assertEquals(path.map { it.timestampUs }, result.points.map { it.timestampUs })  // sorted output
        result.points.zip(path).forEach { (p, t) ->
            assertTrue("error at ${t.timestampUs}", hypot(p.xImg - t.x, p.yImg - t.y) < 0.35)
        }
        assertEquals(path.size, points.size)  // every point was also streamed
    }

    @Test
    fun `tap between frames uses the last frame at or before it`() = runBlocking {
        val path = liftPath()
        // Tap 10 ms after frame 4: the player shows frame 4, so the tap is on frame 4's plate.
        val tap = ReferenceTap(path[4].timestampUs + 10_000, path[4].x, path[4].y)
        val result = success(trackHub(framesOf(path), tap))
        val ref = result.points.single { it.timestampUs == path[4].timestampUs }
        assertEquals(1.0, ref.confidence, 0.0)
        assertEquals(path[4].y, ref.yImg, 1e-9)
    }

    @Test
    fun `downscaled frames take the tap in source pixels`() = runBlocking {
        val path = liftPath(12)
        val result = success(trackHub(framesOf(path, scale = 0.5), ReferenceTap(0, path[0].x, path[0].y)))
        assertEquals(0.5, result.scale, 0.0)
        val samples = toSamples(result)
        samples.zip(path).forEach { (s, t) ->
            assertTrue("source-px error at ${t.timestampUs}", hypot(s.xPx - t.x, s.yPx - t.y) < 1.0)
        }
    }

    @Test
    fun `missing frames are marked lost and the doubled window re-finds the plate`() = runBlocking {
        // 20 px/frame: after 3 lost frames the plate is ~80 px from the last good point, beyond the
        // normal ~52 px margin — reachable only because the margin doubled for each lost frame.
        val path = liftPath(count = 20, speed = 20.0, startY = 440.0)
            .mapIndexed { i, t -> if (i in 10..12) t.copy(visible = false) else t }
        val result = success(trackHub(framesOf(path), ReferenceTap(0, path[0].x, path[0].y)))

        val lastGood = result.points[9]
        (10..12).forEach { i ->
            val p = result.points[i]
            assertTrue("frame $i should be lost (score ${p.confidence})", p.isLost)
            assertEquals(lastGood.xImg, p.xImg, 0.0)  // held at the last good position
            assertEquals(lastGood.yImg, p.yImg, 0.0)
        }
        val back = result.points[13]
        assertFalse(back.isLost)
        assertTrue(hypot(back.xImg - path[13].x, back.yImg - path[13].y) < 0.35)
    }

    @Test
    fun `five consecutive lost frames is a tracking failure`() = runBlocking {
        val path = liftPath().mapIndexed { i, t -> if (i in 10..14) t.copy(visible = false) else t }
        val result = trackHub(framesOf(path), ReferenceTap(0, path[0].x, path[0].y))
        assertTrue(result is HubTrackResult.Failure)
        assertEquals(path[14].timestampUs, (result as HubTrackResult.Failure).atTimestampUs)
    }

    @Test
    fun `at 60 fps five lost frames are too short to give up, ten are not`() = runBlocking {
        fun path(lost: IntRange) = liftPath(count = 40, speed = 4.0)
            .mapIndexed { i, t -> t.copy(timestampUs = i * 16_667L, visible = i !in lost) }
        suspend fun run(lost: IntRange) = path(lost).let { trackHub(framesOf(it), ReferenceTap(0, it[0].x, it[0].y)) }
        assertTrue(run(10..14) is HubTrackResult.Success)
        assertTrue(run(10..19) is HubTrackResult.Failure)
    }

    @Test
    fun `four lost frames is not a failure`() = runBlocking {
        val path = liftPath().mapIndexed { i, t -> if (i in 10..13) t.copy(visible = false) else t }
        success(trackHub(framesOf(path), ReferenceTap(0, path[0].x, path[0].y)))
        Unit
    }

    @Test
    fun `tap too close to the edge fails`() = runBlocking {
        val path = liftPath(3)
        val result = trackHub(framesOf(path), ReferenceTap(0, 5.0, 5.0))
        assertTrue(result is HubTrackResult.Failure)
    }

    /** The drawn plate has a radius of 40 px. */
    private suspend fun byEdge(path: List<Truth>, laterTaps: List<ReferenceTap> = emptyList()) = trackHub(
        framesOf(path), ReferenceTap(0, path[0].x, path[0].y), plateRadiusPx = 40.0,
        outline = PlateOutline(path[0].x, path[0].y, 40.0, 40.0), laterTaps = laterTaps,
    )

    @Test
    fun `with an outline the plate's edge gives the position and the pattern stands beside it`() = runBlocking {
        val path = liftPath()
        success(byEdge(path)).points.zip(path).forEach { (p, t) ->
            assertTrue("by edge at ${t.timestampUs}", p.byEdge)
            assertFalse("lost at ${t.timestampUs}", p.isLost)
            assertTrue("error at ${t.timestampUs}", hypot(p.xImg - t.x, p.yImg - t.y) < 1.0)
            assertTrue("other at ${t.timestampUs}", p.other?.let { (x, y) -> hypot(x - t.x, y - t.y) < 1.0 } == true)
        }
    }

    @Test
    fun `covered for a second is no reason to ask, two seconds are`() = runBlocking {
        fun path(lost: IntRange) = List(120) { i -> Truth(i * 33_333L, 320.0, 240.0 + 20 * sin(i / 9.0), visible = i !in lost) }
        val short = success(byEdge(path(30..59))).points
        assertTrue(short.subList(32, 58).all { it.isLost })
        assertTrue(short.takeLast(30).none { it.isLost })
        assertTrue(byEdge(path(30..90)) is HubTrackResult.Failure)
    }

    @Test
    fun `goes on from a later tap`() = runBlocking {
        // The plate jumps out of reach at frame 20, as when the clip was cut.
        val path = List(40) { i -> Truth(i * 33_333L, if (i < 20) 200.0 else 450.0, 240.0) }
        val points = success(byEdge(path, listOf(ReferenceTap(path[20].timestampUs, 450.0, 240.0)))).points
        assertTrue(points.zip(path).all { (p, t) -> !p.isLost && hypot(p.xImg - t.x, p.yImg - t.y) < 1.0 })
    }

    @Test
    fun `lost points are interpolated and flagged`() {
        val points = listOf(
            TrackPoint(0, 10.0, 100.0, 0.9),
            TrackPoint(33_333, 10.0, 100.0, 0.2),
            TrackPoint(66_666, 30.0, 80.0, 0.9),
        )
        val samples = toSamples(HubTrackResult.Success(points, scale = 0.5))
        assertEquals(listOf(false, true, false), samples.map { it.interpolated })
        assertEquals(40.0, samples[1].xPx, 1e-9)   // midpoint 20 img px → 40 source px
        assertEquals(180.0, samples[1].yPx, 1e-9)  // midpoint 90 img px → 180 source px
        assertEquals(33L, samples[1].timestampMs)
    }

    @Test
    fun `parabola offset finds the vertex`() {
        assertEquals(0.0, parabolaPeakOffset(0.5, 1.0, 0.5), 1e-12)
        // f(x) = 1 - (x - 0.2)²: f(-1)=-0.44, f(0)=0.96, f(1)=0.36 → vertex at +0.2
        assertEquals(0.2, parabolaPeakOffset(-0.44, 0.96, 0.36), 1e-9)
        assertEquals(0.0, parabolaPeakOffset(1.0, 0.5, 1.0), 0.0)  // a valley, not a peak
        assertTrue(abs(parabolaPeakOffset(0.0, 1.0, 0.999)) <= 0.5)
    }

    @Test
    fun `search margin scales with the frame interval and doubles per lost frame`() {
        assertEquals(0.9 * 50.0, searchMarginPx(50.0, 33_333, 0), 1e-2)
        assertEquals(0.9 * 50.0 / 2, searchMarginPx(50.0, 16_667, 0), 1e-2)
        assertEquals(4 * searchMarginPx(50.0, 33_333, 0), searchMarginPx(50.0, 33_333, 2), 1e-9)
    }

    companion object {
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

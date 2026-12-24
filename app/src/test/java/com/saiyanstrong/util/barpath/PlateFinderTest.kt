package com.saiyanstrong.util.barpath

import kotlinx.coroutines.runBlocking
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

/** Real OpenCV (desktop natives) on plates drawn over a textured gym background. */
class PlateFinderTest {

    private val finder = PlateFinder()

    private fun scene(): Mat {
        val m = Mat(H, W, CvType.CV_8UC1)
        Core.randu(m, 60.0, 120.0)
        Imgproc.GaussianBlur(m, m, Size(3.0, 3.0), 0.0)
        return m
    }

    /** A plate with a bright bar end. */
    private fun drawPlate(m: Mat, x: Double, y: Double, radius: Double, brightness: Double = 25.0) {
        Imgproc.circle(m, Point(x, y), radius.toInt(), Scalar(brightness), -1, Imgproc.LINE_AA)
        Imgproc.circle(m, Point(x, y), 14, Scalar(200.0), -1, Imgproc.LINE_AA)
    }

    /** [picture] with the light turned down to [light], rounded to whole brightness steps as a camera does. */
    private fun frameOf(picture: Mat, light: Double = 1.0, timestampMs: Long = 0L): PlateFrame {
        val dimmed = Mat()
        picture.convertTo(dimmed, CvType.CV_8UC1, light)
        return plateFrame(dimmed, timestampMs, scale = 1.0).also { dimmed.release() }
    }

    private fun assertOutline(x: Double, y: Double, radius: Double, found: PlateOutline) {
        assertEquals("x", x, found.x, 3.0)
        assertEquals("y", y, found.y, 3.0)
        assertEquals("a", radius, found.a, 4.0)
        assertEquals("b", radius, found.b, 4.0)
    }

    @Test
    fun `a tap far from the middle gives the plate and its centre`() {
        val m = scene()
        drawPlate(m, 320.0, 250.0, 100.0)
        val found = finder.clearestAt(listOf(frameOf(m) to PlateTap(0L, 375.0, 200.0)))
        m.release()
        assertNotNull(found)
        assertOutline(320.0, 250.0, 100.0, found!!.outlines.single())
    }

    @Test
    fun `the same plate in the dark gives the same outline`() {
        val m = scene()
        drawPlate(m, 320.0, 250.0, 100.0)
        for (light in listOf(1.0, 0.25, 0.10)) {
            val found = finder.clearestAt(listOf(frameOf(m, light) to PlateTap(0L, 350.0, 270.0)))
            assertNotNull("light $light", found)
            assertOutline(320.0, 250.0, 100.0, found!!.outlines.single())
        }
        m.release()
    }

    @Test
    fun `a tap on the small plate in front leads to the biggest one behind it`() = runBlocking {
        val frames = (0L..2L).map { t ->
            val m = scene()
            drawPlate(m, 320.0, 250.0, 120.0)
            drawPlate(m, 320.0, 250.0, 62.0, brightness = 120.0)
            frameOf(m, timestampMs = t).also { m.release() }
        }
        val tap = PlateTap(0L, 345.0, 250.0)
        val followed = finder.clearestAt(listOf(frames[0] to tap))!!.outlines.single()
        val biggest = finder.biggestAround(followed, frames, frames.map { followed.x to followed.y }, listOf(tap))!!
        assertOutline(320.0, 250.0, 120.0, biggest.outlineAt(followed.x, followed.y))
        assertTrue("seen ${biggest.seenAllRound}", biggest.seenAllRound >= PlateFinder.SURE_SEEN)
        assertNull(plateWarning(biggest, listOf(followed), listOf(followed), W, H, foundAtEveryTap = true))
    }

    /** A bar that goes up, with a plate of 100 px behind one or two grey posts. */
    private fun behindPosts(vararg postsX: Double): Pair<BiggestPlate, List<PlateFrame>> = runBlocking {
        val heights = listOf(300.0, 260.0, 220.0, 190.0)
        val frames = heights.mapIndexed { i, y ->
            val m = scene()
            drawPlate(m, 320.0, y, 100.0)
            postsX.forEach { x -> Imgproc.rectangle(m, Point(x - 28, 0.0), Point(x + 28, H.toDouble()), Scalar(150.0), -1) }
            frameOf(m, timestampMs = i.toLong()).also { m.release() }
        }
        finder.biggestAround(PlateOutline(320.0, 300.0, 100.0, 100.0), frames, heights.map { 320.0 to it }, emptyList())!! to frames
    }

    @Test
    fun `one side behind a post is fine, both sides are not`() {
        val (oneSide, _) = behindPosts(236.0)
        assertTrue("side covered", oneSide.sideCovered)
        assertEquals("height", 100.0, oneSide.b, 3.0)
        val outline = oneSide.outlineAt(320.0, 250.0)
        assertNull(plateWarning(oneSide, listOf(outline), listOf(outline), W, H, foundAtEveryTap = true))

        val (bothSides, _) = behindPosts(236.0, 404.0)
        assertEquals(PlateWarning.HIDDEN, plateWarning(bothSides, listOf(outline), listOf(outline), W, H, foundAtEveryTap = true))
    }

    @Test
    fun `a plate a third outside the picture gives the warning`() {
        val m = scene()
        drawPlate(m, 34.0, 250.0, 100.0)
        val outline = finder.clearestAt(listOf(frameOf(m) to PlateTap(0L, 60.0, 250.0)))!!.outlines.single()
        m.release()
        assertEquals(PlateWarning.OUT_OF_PICTURE, plateWarning(SURE, listOf(outline), listOf(outline), W, H, foundAtEveryTap = true))
    }

    @Test
    fun `what makes the app unsure`() {
        val inside = PlateOutline(320.0, 250.0, 100.0, 98.0)
        val cutOff = inside.copy(x = 90.0)
        fun warning(plate: BiggestPlate, outlines: List<PlateOutline> = List(20) { inside }, everyTap: Boolean = true, byHand: Boolean = false) =
            plateWarning(plate, outlines, listOf(inside), W, H, everyTap, byHand)
        assertNull(warning(SURE))
        assertEquals(PlateWarning.HIDDEN, warning(SURE.copy(partHidden = true)))
        assertEquals(PlateWarning.UNSURE, warning(SURE.copy(seenAllRound = 0.8)))
        assertEquals(PlateWarning.UNSURE, warning(SURE, everyTap = false))
        assertNull("drawn by hand", warning(SURE.copy(seenAllRound = 0.5, partHidden = true), byHand = true))
        assertNull("one frame of 20 at the edge", warning(SURE, List(19) { inside } + cutOff))
        assertEquals(PlateWarning.OUT_OF_PICTURE, warning(SURE, List(15) { inside } + List(5) { cutOff }, byHand = true))
    }

    @Test
    fun `scale from the plate diameter`() {
        val m = metersPerPixel(plateDiameterMeters = 0.45, diameterPx = 375.0)
        assertEquals(0.0012, m, 1e-12)
        assertEquals("1 px = 1.2 mm", scaleLabel(m))
    }

    companion object {
        private const val W = 640
        private const val H = 480
        private val SURE = BiggestPlate(0.0, 0.0, 100.0, 98.0, 0.0, seenAllRound = 0.95, partHidden = false)

        @BeforeClass
        @JvmStatic
        fun loadOpenCv() {
            nu.pattern.OpenCV.loadLocally()
            Core.setRNGSeed(5)
        }
    }
}

package com.zudon.app.util.barpath

import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.Point
import org.opencv.core.Scalar
import org.opencv.imgproc.Imgproc

/**
 * Stacks of plates with a known size, drawn with perspective: 12 frames of a bar that goes down and up again. The background is
 * made of grey blocks: on a flat one every score is 1 and nothing can be told apart. The same scenes were tried in Python first.
 */
class StackFinderTest {

    /** [from] and [to] along the bar, towards the camera's side (m). */
    private class Disc(val from: Double, val to: Double, val radius: Double, val brightness: Double)

    /** The camera is [turnDeg] off the side, 3.5 m away; there 45 cm are 150 px. */
    private class Camera(turnDeg: Double) {
        private val c = cos(Math.toRadians(turnDeg))
        private val s = sin(Math.toRadians(turnDeg))

        fun see(along: Double, up: Double, forward: Double): Point {
            val perMetre = 150 / 0.45 * DISTANCE / (DISTANCE - along * c - forward * s)
            return Point(W / 2 + perMetre * (forward * c - along * s), H / 2 - perMetre * up)
        }
    }

    /** A clip, the plate at the tap and where it was in every frame. */
    private class Clip(val frames: List<PlateFrame>, val followed: PlateOutline, val centres: List<Pair<Double, Double>>, val tap: PlateTap, val truePx: Double)

    private fun background(random: Random): Mat {
        val picture = Mat(H, W, CvType.CV_8UC1, Scalar(50.0))
        repeat(2500) {
            val x = random.nextInt(W)
            val y = random.nextInt(H)
            val width = 8 + random.nextInt(60)
            val height = 8 + random.nextInt(60)
            val grey = Scalar(40.0 + random.nextInt(100))
            val corner = Point((x - width / 2).toDouble(), (y - height / 2).toDouble())
            Imgproc.rectangle(picture, corner, Point((x + width / 2).toDouble(), (y + height / 2).toDouble()), grey, -1)
        }
        return picture
    }

    private fun Mat.draw(camera: Camera, up: Double, disc: Disc) {
        for (step in 0..16) {
            val along = disc.from + (disc.to - disc.from) * step / 16
            val edge = MatOfPoint(*Array(180) {
                val angle = 2 * PI * it / 180
                val at = camera.see(along, up + disc.radius * sin(angle), disc.radius * cos(angle))
                Point(Math.rint(at.x * 16), Math.rint(at.y * 16)) // sixteenths of a px
            })
            Imgproc.fillConvexPoly(this, edge, Scalar(disc.brightness + if (step == 16) 12 else 0), Imgproc.LINE_AA, 4)
            edge.release()
        }
    }

    /** [plates] of 45 cm, 4 cm thick, with a small one in front when there's more than one. */
    private fun clip(seed: Long, turnDeg: Double, plates: Int = 3): Clip {
        val camera = Camera(turnDeg)
        val big = List(plates) { i -> Disc(0.04 * (i - plates / 2.0) - 0.02, 0.04 * (i - plates / 2.0) + 0.02, 0.225, 28.0 + 6 * (i % 2)) }
        val front = big.last().to
        val discs = big + (if (plates > 1) listOf(Disc(front, front + 0.03, 0.1, 60.0)) else emptyList()) +
            Disc(front + 0.03, front + 0.1, 0.025, 190.0)
        val background = background(Random(seed))
        val heights = List(6) { 0.3 - 0.08 * it } + List(6) { -0.08 + 0.072 * it }
        val frames = heights.mapIndexed { i, up ->
            val picture = background.clone()
            discs.forEach { picture.draw(camera, up, it) }
            plateFrame(picture, i.toLong(), scale = 1.0).also { picture.release() }
        }
        background.release()

        val seen = heights.map { camera.see(front, it, 0.0) }
        val tap = PlateTap(0L, seen[0].x + 20, seen[0].y + 10)
        val followed = finder.clearestAt(listOf(frames[0] to tap))!!.outlines.single()
        val centres = seen.map { it.x + followed.x - seen[0].x to it.y + followed.y - seen[0].y }
        val middle = (big.first().from + front) / 2
        val truePx = heights.map { camera.see(middle, it - 0.225, 0.0).y - camera.see(middle, it + 0.225, 0.0).y }.average()
        return Clip(frames, followed, centres, tap, truePx)
    }

    private fun Clip.biggest(): BiggestPlate =
        runBlocking { finder.biggestAround(followed, frames, centres, listOf(tap), log = ::println)!! }

    private val BiggestPlate.ovalPx: Double get() = PlateStack(0.0, 0.0, a, b, rotation, 0.0).verticalPx

    private fun off(foundPx: Double, truePx: Double) = abs(foundPx / truePx - 1)

    private fun assertRight(name: String, stack: PlateStack?, oval: BiggestPlate, truePx: Double) {
        assertNotNull("$name: no stack", stack)
        val stackOff = off(stack!!.verticalPx, truePx)
        assertTrue("$name: stack ${stack.verticalPx} px, true $truePx", stackOff < 0.02)
        assertTrue("$name: oval ${oval.ovalPx} px, stack ${stack.verticalPx}, true $truePx", stackOff < off(oval.ovalPx, truePx))
    }

    @Test
    fun `three plates from 40 degrees off the side get their real size`() {
        // One oval around these is 22 to 25 degrees, just under the limit, so the search itself is asked.
        for (seed in listOf(3L, 5L)) {
            val clip = clip(seed, turnDeg = 40.0)
            val oval = clip.biggest()
            val views = clip.frames.mapIndexed { i, frame -> PlateView(frame.edges, clip.centres[i].first, clip.centres[i].second) }
            val picked = PlateOutline(oval.offsetX, oval.offsetY, oval.a, oval.b, oval.rotation)
            val stack = oval.stack ?: runBlocking { findStack(views, picked, emptyList(), W, ::println) }
            assertRight("scene $seed", stack, oval, clip.truePx)
        }
    }

    @Test
    fun `from 45 degrees off the side the finder takes the stack by itself`() {
        val clip = clip(seed = 3L, turnDeg = 45.0)
        val plate = clip.biggest()
        assertRight("45 degrees", plate.stack, plate, clip.truePx)
        assertFalse(plate.partHidden)
    }

    @Test
    fun `with one frame there is no stack`() {
        val clip = clip(seed = 3L, turnDeg = 45.0)
        val plate = runBlocking { finder.biggestAround(clip.followed, clip.frames.take(1), clip.centres.take(1), listOf(clip.tap))!! }
        assertNull(plate.stack)
    }

    @Test
    fun `from the side a stack is not even tried`() {
        for (turnDeg in listOf(0.0, 10.0)) {
            val clip = clip(seed = 3L, turnDeg = turnDeg)
            var tried = false
            val plate = runBlocking { finder.biggestAround(clip.followed, clip.frames, clip.centres, listOf(clip.tap), log = { tried = true })!! }
            assertFalse("$turnDeg degrees", tried)
            assertNull(plate.stack)
        }
    }

    @Test
    fun `one plate from 30 degrees off the side is right with both shapes`() {
        val clip = clip(seed = 3L, turnDeg = 30.0, plates = 1)
        val plate = clip.biggest()
        val foundPx = plate.stack?.verticalPx ?: plate.ovalPx
        assertTrue("found $foundPx px, true ${clip.truePx}", off(foundPx, clip.truePx) < 0.04)
    }

    @Test
    fun `when a stack is taken`() {
        val stack = PlateStack(0.0, 0.0, 55.0, 75.0, 0.0, 30.0) // 43 degrees
        assertTrue(isBetter(StackFit(stack, 0.80), ovalScore = 0.76))
        assertFalse("too little gain", isBetter(StackFit(stack, 0.80), ovalScore = 0.775))
        assertFalse("not clear", isBetter(StackFit(stack, 0.74), ovalScore = 0.60))
        assertFalse("not at an angle", isBetter(StackFit(stack.copy(a = 69.0), 0.80), ovalScore = 0.60))
    }

    @Test
    fun `an oval is turned upright before the search`() {
        fun assertUpright(a: Double, b: Double, rotation: Double, outline: PlateOutline) {
            val upright = outline.upright()
            assertEquals(a, upright.a, 1e-9)
            assertEquals(b, upright.b, 1e-9)
            assertEquals(rotation, upright.rotation, 1e-9)
        }
        assertUpright(60.0, 75.0, 0.1, PlateOutline(1.0, 2.0, 60.0, 75.0, 0.1))
        assertUpright(60.0, 75.0, 0.1, PlateOutline(1.0, 2.0, 75.0, 60.0, 0.1 - PI / 2))
        assertUpright(60.0, 75.0, 0.1, PlateOutline(1.0, 2.0, 60.0, 75.0, 0.1 + 3 * PI))
        assertUpright(75.0, 74.0, 0.1, PlateOutline(1.0, 2.0, 75.0, 74.0, 0.1))
        assertUpright(60.0, 75.0, 0.69, PlateOutline(1.0, 2.0, 60.0, 75.0, 1.2))
    }

    private companion object {
        const val W = 720
        const val H = 960
        const val DISTANCE = 3.5
        val finder = PlateFinder()

        @BeforeClass
        @JvmStatic
        fun loadOpenCv() {
            nu.pattern.OpenCV.loadLocally()
        }
    }
}

package com.zudon.app.domain.util

import com.zudon.app.domain.model.LiftType
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** The man of the two presses with other lengths, against the numbers of the reference (docs/bendable_man_spec.md, section 2). */
class PressManTest {
    /** Everything in mm. [picture] = points 0, 100 and 200 of the outline of the body, y up from the middle of the picture. */
    @Serializable
    private class Check(
        val shL: List<Double>, val elL: List<Double>, val wrL: List<Double>, val hipL: List<Double>, val knL: List<Double>, val anL: List<Double>,
        val bar: List<Double>, val grip: Double, val picture: List<List<Double>>
    )

    private val checks = Json.decodeFromString<Map<String, Check>>(
        checkNotNull(javaClass.classLoader?.getResource("bendable_man_check.json")).readText()
    )
    private val cases = mapOf(
        "same" to PressLengths(),
        "arms" to PressLengths(upperArm = 1.2, forearm = 0.9),
        "all" to PressLengths(
            thigh = 1.2, shin = 0.9, torso = 1.1, upperArm = 0.85, forearm = 1.15, shoulder = 1.2, hip = 1.3, foot = 1.2, heightCm = 170.0, gripCm = 70.0
        )
    )
    private val figures = PressFiles.figures

    /** Share of the height: the drawn man, and both ends of the slider. */
    private val sliders: List<Triple<Double, ClosedFloatingPointRange<Double>, PressLengths.(Double) -> PressLengths>> = listOf(
        Triple(0.23, 0.17..0.30) { copy(thigh = it) }, Triple(0.27, 0.19..0.33) { copy(shin = it) },
        Triple(0.29, 0.22..0.35) { copy(torso = it) }, Triple(0.186, 0.15..0.225) { copy(upperArm = it) },
        Triple(0.146, 0.115..0.18) { copy(forearm = it) }, Triple(0.09, 0.07..0.115) { copy(shoulder = it) },
        Triple(0.07, 0.05..0.105) { copy(hip = it) }, Triple(0.10, 0.07..0.14) { copy(foot = it) }
    )
    private val atTheEnds: List<PressLengths> = listOf(150.0, 183.0, 205.0).flatMap { height ->
        val balanced = PressLengths(heightCm = height)
        val each = sliders.flatMap { (drawn, range, with) -> listOf(range.start, range.endInclusive).map { balanced.with(it / drawn) } }
        val lowest = sliders.fold(balanced) { all, (drawn, range, with) -> all.with(range.start / drawn) }
        val highest = sliders.fold(balanced) { all, (drawn, range, with) -> all.with(range.endInclusive / drawn) }
        each + balanced + lowest + highest
    }

    @Test fun `joints and points are where the reference has them`() {
        assertEquals(18, checks.size)
        checks.forEach { (name, check) ->
            val (lift, case, frame) = name.split(" ")
            val man = PressMan(figures.getValue(LiftType.valueOf(lift)), cases.getValue(case))
            val joints = man.jointsAt(frame.toInt())
            val left = joints.left
            listOf(
                check.shL to left.shoulder, check.elL to left.elbow, check.wrL to left.wrist, check.hipL to left.hip, check.knL to left.knee,
                check.anL to left.ankle, check.bar to joints.bar
            ).forEachIndexed { index, (expected, found) ->
                listOf(found.x, found.y, found.z).forEachIndexed { axis, metres -> assertEquals("$name, joint $index", expected[axis], metres * 1000, 1.0) }
            }
            assertEquals("$name, grip", check.grip, man.gripCm / 2 * PressPoser.DRAWN_HEIGHT * 1000 / man.lengths.heightCm, 1.0)
            val points = man.picture(frame.toInt()).man
            check.picture.forEachIndexed { index, (x, y) ->
                assertEquals("$name, point $index", x, points[200 * index] * 10.0, 1.0)
                assertEquals("$name, point $index", y, points[200 * index + 1] * 10.0, 1.0)
            }
        }
    }

    @Test fun `both files are whole`() = PressFiles.drawings.forEach { (lift, drawing) ->
        assertEquals("$lift", PressFigure.FRAMES, drawing.frames.size)
        assertEquals("$lift", lift == LiftType.BENCH, drawing.bench.isNotEmpty())
        figures.getValue(lift).frames.forEach { frame ->
            assertTrue("$lift", !frame.isLine(0) && (0 until frame.pathCount).any(frame::isLine) && frame.barPointCount > 0)
            for (point in 0 until frame.pointCount) {
                val links = frame.linkStart[point] until frame.linkStart[point + 1]
                assertEquals("$lift $point", 1f, links.sumOf { frame.share[it].toDouble() }.toFloat(), 1e-4f)
                assertTrue("$lift $point", links.all { frame.bone[it] in 0..13 })
            }
        }
    }

    @Test fun `every slider at both ends, and all of them together, is a whole man`() = figures.forEach { (lift, figure) ->
        atTheEnds.forEach { lengths ->
            val man = PressMan(figure, lengths)
            repeat(PressFigure.FRAMES) { frame ->
                val name = "$lift $frame $lengths"
                val joints = man.jointsAt(frame)
                val drawn = figure.frames[frame].joints
                listOf(joints.left to drawn.left, joints.right to drawn.right).forEach { (side, old) ->
                    val arm = old.upperArm * lengths.upperArm + old.forearm * lengths.forearm
                    assertTrue("$name: arm", (side.wrist - side.shoulder).length <= arm)
                    assertEquals("$name: upper arm", old.upperArm * lengths.upperArm, side.upperArm, 1e-6)
                    assertEquals("$name: forearm", old.forearm * lengths.forearm, side.forearm, 1e-3)
                    assertEquals("$name: foot", old.ankle.y, side.ankle.y, 1e-9)
                    assertEquals("$name: toe", old.toe.y, side.toe.y, 1e-9)
                }
                val picture = man.picture(frame)
                assertTrue(name, picture.man.all(Float::isFinite) && picture.bar.all(Float::isFinite))
            }
            assertTrue("$lift $lengths", man.wayCm.isFinite() && man.wayCm > 10 && man.gripCm > 20)
            assertTrue("$lift $lengths", (man.way + man.straightUp.toList()).all { it.x.isFinite() && it.y.isFinite() })
        }
    }

    @Test fun `he never leaves the picture, high or wide`() = figures.forEach { (lift, figure) ->
        atTheEnds.forEach { lengths ->
            val man = PressMan(figure, lengths)
            val all = (0 until PressFigure.FRAMES step 4).flatMap { man.picture(it).let { picture -> listOf(picture.man, picture.bar) } } + figure.bench
            val ways = man.way + (0 until PressFigure.FRAMES).map(man::floorAt)
            val highest = maxOf(all.maxOf { points -> points.indices.filter { it % 2 == 1 }.maxOf { points[it] } }, ways.maxOf { it.y })
            val lowest = minOf(all.minOf { points -> points.indices.filter { it % 2 == 1 }.minOf { points[it] } }, ways.minOf { it.y })
            val aside = maxOf(all.maxOf { points -> points.indices.filter { it % 2 == 0 }.maxOf { abs(points[it]) } }, ways.maxOf { abs(it.x) })
            listOf(500f to 1000f, 800f to 1000f, 1000f to 926f, 1000f to 862f, 1600f to 1000f).forEach { (width, height) ->
                val scale = man.view.scale(width, height)
                val feet = height * (1 - PressView.FLOOR_SHARE)
                val name = "$lift $width x $height $lengths"
                assertTrue("$name: top", feet - (highest - man.feetY) * scale >= 0)
                assertTrue("$name: bottom", feet - (lowest - man.feetY) * scale <= height)
                assertTrue("$name: side", aside * scale <= width / 2)
            }
        }
    }

    @Test fun `men in one view are equally big`() {
        val figure = figures.getValue(LiftType.OVERHEAD_PRESS)
        val short = PressMan(figure, PressLengths(thigh = 0.8, upperArm = 0.85))
        val long = PressMan(figure, PressLengths(thigh = 1.2, upperArm = 1.2))
        val both = short.view.with(long.view)
        assertEquals(minOf(short.view.scale(300f, 300f), long.view.scale(300f, 300f)), both.scale(300f, 300f), 1e-6f)
    }

    @Test fun `the balanced man moves the bar the app's normal distance at any height`() = listOf(150.0, 183.0, 205.0).forEach { height ->
        assertEquals(0.20 * height, PressMan(figures.getValue(LiftType.BENCH), PressLengths(heightCm = height)).wayCm, 1e-6)
        assertEquals(0.332 * height, PressMan(figures.getValue(LiftType.OVERHEAD_PRESS), PressLengths(heightCm = height)).wayCm, 1e-6)
    }

    @Test fun `longer arms move the bar further, shorter ones less`() = figures.values.forEach { figure ->
        val normal = PressMan(figure, PressLengths()).wayCm
        assertTrue(PressMan(figure, PressLengths(upperArm = 1.06, forearm = 1.06)).wayCm > normal + 1)
        assertTrue(PressMan(figure, PressLengths(upperArm = 0.94, forearm = 0.94)).wayCm < normal - 1)
    }

    @Test fun `the bench grip stops at 81 cm unless he has his own`() {
        val bench = figures.getValue(LiftType.BENCH)
        val wide = PressLengths(upperArm = 1.2, shoulder = 1.27)
        assertEquals(81.0, PressMan(bench, wide).gripCm, 0.01)
        assertEquals(88.0, PressMan(bench, wide.copy(gripCm = 88.0)).gripCm, 0.0)
        assertEquals(56.0, PressMan(figures.getValue(LiftType.OVERHEAD_PRESS), PressLengths()).gripCm, 0.5)
    }

    @Test fun `a picture is worked out once`() {
        val man = PressMan(figures.getValue(LiftType.BENCH), PressLengths())
        assertNull(man.readyPicture(3))
        val picture = man.picture(3)
        assertNotNull(man.readyPicture(3))
        assertSame(picture, man.picture(3))
    }
}

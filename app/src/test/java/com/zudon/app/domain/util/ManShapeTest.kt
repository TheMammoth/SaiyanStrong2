package com.zudon.app.domain.util

import com.zudon.app.domain.model.Archetype
import com.zudon.app.domain.model.LiftType
import com.zudon.app.domain.model.SideManDrawing
import com.zudon.app.domain.model.SideManPart
import com.zudon.app.domain.model.SideManTone
import com.zudon.app.presentation.screens.biomechanics.CustomProportionsViewModel
import com.zudon.app.presentation.screens.biomechanics.leanText
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Checks the real side_man.json with the numbers of docs/side_man_v2_spec.md. */
class ManShapeTest {
    private val drawing = Json { ignoreUnknownKeys = true }
        .decodeFromString<SideManDrawing>(File("src/main/assets/biomechanics/side_man.json").readText())
    private val figure = ManFigure(drawing)
    private val bones = ManBones()
    private val points = FloatArray(2 * figure.mostPoints)
    private val ratios = CustomProportionsViewModel.DEFAULT_RATIOS
    private val lifts = listOf(LiftType.SQUAT, LiftType.DEADLIFT)
    private val wholeRep = (0..100).map { it / 100f }

    private val squatBottom = ManPose(
        SidePoint(0.0, 7.1), SidePoint(24.7, 49.882), SidePoint(-17.3, 49.882), SidePoint(7.621, 96.657), SidePoint(6.588, 94.719),
        leanDeg = 28.047, isBarOnBack = true, heightCm = 183.0
    )
    private val deadliftStart = ManPose(
        SidePoint(0.0, 7.1), SidePoint(10.248, 55.425), SidePoint(-31.609, 58.891), SidePoint(10.248, 91.403), SidePoint(6.588, 22.5),
        leanDeg = 52.162, isBarOnBack = false, heightCm = 183.0
    )

    private fun shapesOf(lift: LiftType) =
        if (lift == LiftType.SQUAT) listOf(figure.trunkSquat, figure.leg, figure.upperArm, figure.forearm)
        else listOf(figure.trunkDeadlift, figure.leg, figure.armDeadlift)

    /** Points 0, 20 and 40 of the outline. */
    private fun check(name: String, shape: ManShape, pose: ManPose, vararg expected: Double) {
        bones.put(pose)
        shape.move(bones, points)
        assertTrue(name, shape.isBody(0) && shape.firstPoint(0) == 0)
        listOf(0, 20, 40).forEachIndexed { index, point ->
            assertEquals("$name, x of point $point", expected[2 * index], points[2 * point].toDouble(), 0.05)
            assertEquals("$name, y of point $point", expected[2 * index + 1], points[2 * point + 1].toDouble(), 0.05)
        }
    }

    @Test fun `the bottom of the squat is where the reference has it`() {
        check("leg", figure.leg, squatBottom, -11.56, 65.64, 15.86, 44.90, -4.09, 5.12)
        check("trunk", figure.trunkSquat, squatBottom, 39.40, 125.52, 9.64, 105.51, -7.91, 77.87)
        check("upper arm", figure.upperArm, squatBottom, 16.99, 98.14, -4.79, 79.55, 9.03, 76.53)
        check("forearm", figure.forearm, squatBottom, -1.00, 79.08, 7.04, 90.56, 6.83, 95.07)
    }

    @Test fun `the start of the deadlift is where the reference has it`() {
        check("leg", figure.leg, deadliftStart, -21.10, 71.88, 1.01, 51.08, -3.74, 4.69)
        check("trunk", figure.trunkDeadlift, deadliftStart, 43.56, 116.45, 13.32, 102.12, -20.48, 76.64)
        check("arm", figure.armDeadlift, deadliftStart, 8.29, 98.67, 4.43, 56.76, -1.16, 18.99)
    }

    @Test fun `every bone is known and every point is carried whole`() = drawing.parts.forEach { (name, part) ->
        val known = ManBone.entries.map { it.fileName }
        part.bones.forEach { assertTrue("$name: ${it.name}", it.name in known) }
        assertEquals(name, part.bones.size, part.bones.distinctBy { it.name }.size)
        assertEquals(name, SideManTone.BODY, part.paths.first().tone)
        part.paths.forEach { path ->
            assertEquals(name, path.points.size, 2 * path.weights.size)
            path.weights.forEach { links ->
                assertEquals(name, 1.0, links.sumOf { it[1] }, 1e-6)
                assertTrue(name, links.all { it[0].toInt() in part.bones.indices })
            }
        }
    }

    @Test fun `the outline of the leg has points with and without a gap to the trunk`() {
        val outline = 0 until figure.leg.firstPoint(1)
        assertTrue(outline.any(figure.leg::isOnBack))
        assertFalse(outline.all(figure.leg::isOnBack))
    }

    @Test fun `the leg on the other side stands behind`() {
        bones.put(squatBottom, ManBones.FAR_KNEE_BACK, ManBones.FAR_ANKLE_BACK)
        val thigh = ManBone.THIGH.ordinal
        val shin = ManBone.SHIN.ordinal
        val foot = ManBone.FOOT.ordinal
        assertEquals(-17.3, bones.fromX[thigh], 1e-9)
        assertEquals(20.7, bones.fromX[shin], 1e-9)
        assertEquals(-5.0, bones.fromX[foot], 1e-9)
    }

    @Test fun `muscle lines are filled all the same way round`() = drawing.parts.forEach { (name, part) ->
        val shape = ManShape(part)
        val atRest = restOf(part, shape)
        for (path in 0 until shape.pathCount) if (!shape.isBody(path)) {
            val places = shape.firstPoint(path) until shape.firstPoint(path + 1)
            val area = places.sumOf { point ->
                val next = if (point == places.last) places.first else point + 1
                (atRest[2 * point] * atRest[2 * next + 1] - atRest[2 * next] * atRest[2 * point + 1]).toDouble()
            }
            assertTrue("$name $path", area > -0.01)
        }
    }

    /** With every bone where it is in the drawing nothing moves; the head is put on the back, so it's a check of that too. */
    private fun restOf(part: SideManPart, shape: ManShape): FloatArray {
        val rest = ManBones()
        part.bones.forEach {
            val index = ManBone.of(it.name).ordinal
            val x = it.to[0] - it.from[0]
            val y = it.to[1] - it.from[1]
            rest.length[index] = kotlin.math.hypot(x, y)
            rest.fromX[index] = it.from[0]
            rest.fromY[index] = it.from[1]
            rest.directionX[index] = x / rest.length[index]
            rest.directionY[index] = y / rest.length[index]
        }
        return FloatArray(2 * shape.pointCount).also { shape.move(rest, it) }
    }

    @Test fun `with the bones of the drawing nothing moves`() = drawing.parts.forEach { (name, part) ->
        val shape = ManShape(part)
        val atRest = restOf(part, shape)
        part.paths.first().points.forEachIndexed { index, place -> assertEquals("$name $index", place, atRest[index].toDouble(), 0.02) }
    }

    /** Nothing is NaN and his head is under the top edge, also in the smallest picture, and not over the side. */
    private fun checkWholeRep(name: String, lengths: BodyLengths, lift: LiftType, places: List<Float> = wholeRep) {
        val motion = buildMotion(lengths, lift)
        val viewCm = SideMan.viewHeightCm(motion)
        places.forEach { place ->
            val pose = motion.manAt!!(place)
            bones.put(pose)
            shapesOf(lift).forEachIndexed { index, shape ->
                shape.move(bones, points)
                var top = 0f
                var front = 0f
                for (point in 0 until shape.pointCount) {
                    assertTrue("$name $lift at $place", points[2 * point].isFinite() && points[2 * point + 1].isFinite())
                    front = maxOf(front, points[2 * point])
                    top = maxOf(top, points[2 * point + 1])
                }
                if (index == 0) {
                    assertTrue("$name $lift at $place: head at $top of $viewCm", top < viewCm * (1 - SideManSizes.FLOOR_SHARE))
                    // The narrowest picture is 0.6 of its height, its middle 2 cm behind the ankle.
                    assertTrue("$name $lift at $place: head $front to the front of $viewCm", front + 2 < viewCm * 0.3)
                }
            }
        }
    }

    @Test fun `all body types are whole over the rep`() = lifts.forEach { lift ->
        listOf(150.0, 183.0, 205.0).forEach { heightCm ->
            (Archetype.FIXED + Archetype.CUSTOM).forEach { checkWholeRep("$it $heightCm", BuildLengths.of(it, heightCm, ratios), lift) }
        }
    }

    @Test fun `me is whole over the rep`() = lifts.forEach { lift ->
        // Without "stops early", as the app draws the user.
        val motion = BodyStickmanBuilder.build(BuildLengths.proportional(178.0), lift, romCm = null)
        wholeRep.forEach { place ->
            bones.put(motion.manAt!!(place))
            shapesOf(lift).forEach { shape ->
                shape.move(bones, points)
                assertTrue("$lift at $place", (0 until 2 * shape.pointCount).all { points[it].isFinite() })
            }
        }
    }

    @Test fun `the ends of the custom sliders are whole over the rep`() {
        val places = (0..20).map { it / 20f }
        for (thigh in listOf(0.14f, 0.32f)) for (shin in listOf(0.16f, 0.34f)) for (back in listOf(0.20f, 0.36f))
            for (hip in listOf(0.05f, 0.14f)) for (foot in listOf(0.06f, 0.16f)) lifts.forEach { lift ->
                val own = ratios.copy(thighRatio = thigh, shankRatio = shin, torsoRatio = back, hipHalfRatio = hip, footLenRatio = foot)
                checkWholeRep("$thigh $shin $back $hip $foot", BuildLengths.custom(own, 183.0), lift, places)
            }
    }

    @Test fun `the ends of all eight sliders are whole over the rep`() {
        val places = (0..10).map { it / 10f }
        val men = Limb.entries.fold(listOf(ratios)) { all, limb ->
            all.flatMap { listOf(limb.put(it, limb.range.start), limb.put(it, limb.range.endInclusive)) }
        }
        assertEquals(256, men.size)
        men.forEach { own -> lifts.forEach { checkWholeRep("$own", BuildLengths.custom(own, 183.0), it, places) } }
    }

    @Test fun `all of them are at the same moment of the squat`() = wholeRep.forEach { place ->
        val thighs = (Archetype.FIXED + Archetype.CUSTOM).map { type ->
            val pose = buildMotion(BuildLengths.of(type, 183.0, ratios), LiftType.SQUAT).manAt!!(place)
            Math.toDegrees(kotlin.math.atan2(pose.knee.x - pose.hip.x, pose.hip.y - pose.knee.y))
        }
        thighs.forEach { assertEquals("at $place", thighs.first(), it, 0.01) }
    }

    @Test fun `the card says how far the back leans in the chosen lift`() {
        val squat = buildMotion(BuildLengths.proportional(183.0), LiftType.SQUAT).leanText()!!.text
        val deadlift = buildMotion(BuildLengths.proportional(183.0), LiftType.DEADLIFT).leanText()!!.text
        assertEquals("28° forward", squat)
        assertEquals("52° forward", deadlift)
    }
}

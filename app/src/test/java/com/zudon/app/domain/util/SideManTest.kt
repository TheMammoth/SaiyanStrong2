package com.zudon.app.domain.util

import com.zudon.app.domain.model.Archetype
import com.zudon.app.domain.model.LiftType
import com.zudon.app.presentation.components.startOf
import com.zudon.app.presentation.screens.biomechanics.CustomProportionsViewModel
import com.zudon.app.presentation.screens.biomechanics.shownBuild
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SideManTest {
    private val ratios = CustomProportionsViewModel.DEFAULT_RATIOS
    private val places = (0..100).map { it / 100f }

    private fun squat(type: Archetype, custom: com.zudon.app.domain.model.LimbRatios = ratios) =
        buildMotion(BuildLengths.of(type, 183.0, custom), LiftType.SQUAT)

    private fun leanOf(type: Archetype) = squat(type).torsoLeanDeg!!

    @Test fun `the back leans as in the preview`() {
        assertEquals(45.0, leanOf(Archetype.LONG_FEMUR), 1.0)
        assertEquals(16.0, leanOf(Archetype.SHORT_FEMUR), 1.0)
        assertEquals(28.0, leanOf(Archetype.PROPORTIONAL), 1.0)
        assertEquals(18.0, leanOf(Archetype.WIDE_HIP), 1.0)
    }

    @Test fun `short leans less than wide, proportional and long`() {
        val leans = listOf(Archetype.SHORT_FEMUR, Archetype.WIDE_HIP, Archetype.PROPORTIONAL, Archetype.LONG_FEMUR).map(::leanOf)
        assertEquals(leans.sorted(), leans)
        assertEquals(4, leans.distinct().size)
    }

    @Test fun `the bar stays over the middle of the foot`() = (Archetype.FIXED + Archetype.CUSTOM).forEach { type ->
        places.forEach { assertEquals("$type at $it", 0.036 * 183, squat(type).manAt!!(it).bar.x, 1e-6) }
    }

    @Test fun `the elbow is always below and behind the bar`() = (Archetype.FIXED + Archetype.CUSTOM).forEach { type ->
        places.forEach {
            val pose = squat(type).manAt!!(it)
            val elbow = SideMan.elbowOf(pose)
            assertTrue("$type at $it", elbow.y < pose.bar.y && elbow.x < pose.bar.x)
        }
    }

    @Test fun `own lengths that can't reach level thighs still squat`() {
        val body = squat(Archetype.CUSTOM, ratios.copy(thighRatio = 0.32f, shankRatio = 0.16f, torsoRatio = 0.20f))
        assertTrue(body.barTravelCm!! > 5)
        val bars = places.map { body.manAt!!(it).bar.y }
        assertTrue(bars.zipWithNext().all { (a, b) -> kotlin.math.abs(a - b) < 5 })
    }

    @Test fun `without motion he stands at the bottom of the squat and at the start of the deadlift`() {
        assertEquals(0.5f, startOf(isMoving = false, RepTiming.stillProgress(LiftType.SQUAT)))
        assertEquals(0f, startOf(isMoving = false, RepTiming.stillProgress(LiftType.DEADLIFT)))
        assertEquals(0f, startOf(isMoving = true, RepTiming.stillProgress(LiftType.SQUAT)))
    }

    @Test fun `play goes on from where the slider is`() {
        assertEquals(0f, RepTiming.progressAt(0f))
        assertEquals(0.5f, RepTiming.progressAt(0.45f * RepTiming.ROUND_SECONDS))
        assertEquals(1f, RepTiming.progressAt(0.95f * RepTiming.ROUND_SECONDS))
        places.forEach { assertEquals(it, RepTiming.progressAt(RepTiming.secondsAt(it)), 0.002f) }
    }

    @Test fun `me is chosen with measurements until another one is picked`() {
        assertEquals(Archetype.PROPORTIONAL, shownBuild(picked = null, hasBodyProfile = false))
        assertEquals(Archetype.ME, shownBuild(picked = null, hasBodyProfile = true))
        assertEquals(Archetype.LONG_FEMUR, shownBuild(picked = Archetype.LONG_FEMUR, hasBodyProfile = true))
        assertEquals(Archetype.PROPORTIONAL, shownBuild(picked = Archetype.ME, hasBodyProfile = false))
    }

    @Test fun `only four exercises have a moving model`() {
        assertEquals(listOf(1, 19, 116, 117), (1..150).filter { movingModelOf(it) != null })
        assertNotNull(movingModelOf(116)!!.boxUnder)
    }

    @Test fun `the arm has to fit together`() {
        fun note(shoulder: Double?, knuckle: Double?, upperArm: Double?, forearm: Double?) = ArmCheck.noteFor(
            listOf(
                BodyField.HEIGHT to 183.0, BodyField.SHOULDER_HEIGHT to shoulder, BodyField.KNUCKLE_HEIGHT to knuckle,
                BodyField.UPPER_ARM to upperArm, BodyField.FOREARM to forearm
            ).mapNotNull { (field, value) -> value?.let { field to it } }.toMap()
        )
        assertNotNull(note(146.0, 86.0, 37.0, 29.0))
        assertEquals(null, note(146.0, 72.0, 37.0, 29.0))
        assertEquals(null, note(null, 86.0, 37.0, 29.0))
        assertEquals(null, note(146.0, null, 37.0, 29.0))
        assertEquals(null, note(146.0, 86.0, null, 29.0))
        assertEquals(null, note(146.0, 86.0, 37.0, null))
    }
}

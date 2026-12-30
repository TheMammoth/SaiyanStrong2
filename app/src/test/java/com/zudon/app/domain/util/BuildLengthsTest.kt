package com.zudon.app.domain.util

import com.zudon.app.domain.model.Archetype
import com.zudon.app.domain.model.BodyProfile
import com.zudon.app.domain.model.LiftType
import com.zudon.app.domain.model.LimbRatios
import com.zudon.app.domain.model.RomResult
import com.zudon.app.domain.model.RomSource
import com.zudon.app.presentation.screens.biomechanics.CustomProportionsViewModel
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The eight lengths of every man (docs/bendable_man_spec.md, section 4). */
class BuildLengthsTest {
    private val balanced = CustomProportionsViewModel.DEFAULT_RATIOS
    private val height = 183.0
    private val me = BodyProfile(measuredAtMs = 0, heightCm = height)

    private fun of(type: Archetype) = BuildLengths.of(type, height, balanced)

    private fun travelOf(ratios: LimbRatios) = buildMotion(BuildLengths.custom(ratios, height), LiftType.DEADLIFT).barTravelCm!!

    @Test fun `a Custom saved before the arms had sliders still loads`() {
        val old = """{"thighRatio":0.32,"shankRatio":0.16,"torsoRatio":0.29,"headNeckRatio":0.16,"footLenRatio":0.1,"shoulderHalfRatio":0.14,
            "hipHalfRatio":0.07,"kneeHalfRatio":0.05,"ankleHalfRatio":0.045,"barRiseRatio":0.04,"gripHalfRatio":0.12}"""
        val ratios = Json { ignoreUnknownKeys = true }.decodeFromString<LimbRatios>(old).inSliderRange()
        assertEquals(0.186f, ratios.upperArmRatio)
        assertEquals(0.146f, ratios.forearmRatio)
        assertEquals(listOf(0.30f, 0.19f, 0.29f, 0.115f, 0.07f), listOf(Limb.THIGH, Limb.SHIN, Limb.BACK, Limb.SHOULDER_WIDTH, Limb.HIP_WIDTH).map { it.of(ratios) })
    }

    @Test fun `a slider only changes its own length`() = Limb.entries.forEach { limb ->
        assertEquals(limb.label, limb.balanced, limb.of(balanced))
        val changed = limb.put(balanced, limb.range.endInclusive)
        assertEquals(limb.label, limb.range.endInclusive, limb.of(changed))
        Limb.entries.filter { it != limb }.forEach { assertEquals("${limb.label}, ${it.label}", it.of(balanced), it.of(changed)) }
        assertEquals(limb.label, limb.range.start, limb.of(limb.put(balanced, 0f)))
    }

    @Test fun `the numbers next to the sliders are cm of his height`() {
        assertEquals(42, Limb.THIGH.shownCm(balanced, height))
        assertEquals(33, Limb.SHOULDER_WIDTH.shownCm(balanced, height))
        assertEquals(27, Limb.FOOT.shownCm(balanced, height))
    }

    @Test fun `the balanced man pulls as before, longer arms and wider hips change the way`() {
        assertEquals(0.382 * height, of(Archetype.PROPORTIONAL).armCm, 1e-6)
        assertTrue(of(Archetype.LONG_FEMUR).armCm > of(Archetype.PROPORTIONAL).armCm)
        assertTrue(of(Archetype.WIDE_HIP).armCm < of(Archetype.PROPORTIONAL).armCm)
        val normal = travelOf(balanced)
        assertTrue(travelOf(balanced.copy(upperArmRatio = 0.2f)) < normal)
        assertTrue(travelOf(balanced.copy(forearmRatio = 0.16f)) < normal)
        assertTrue(travelOf(balanced.copy(hipHalfRatio = 0.1f)) > normal)
        assertTrue(travelOf(balanced.copy(shoulderHalfRatio = 0.075f)) > normal)
    }

    @Test fun `in the squat a longer forearm only moves the elbow`() {
        val normal = buildMotion(BuildLengths.custom(balanced, height), LiftType.SQUAT).manAt!!(0.5f)
        val long = buildMotion(BuildLengths.custom(balanced.copy(forearmRatio = 0.18f), height), LiftType.SQUAT).manAt!!(0.5f)
        assertEquals(1.0, normal.forearmShare, 1e-6)
        assertEquals(normal, long.copy(forearmShare = normal.forearmShare))
        assertTrue(SideMan.elbowOf(long).y < SideMan.elbowOf(normal).y)
    }

    @Test fun `my forearm is the measured one, else from the knuckle height, else an average one`() {
        assertEquals(29.0, BodyLengths.from(me.copy(forearmCm = 29.0, upperArmCm = 35.0, shoulderHeightCm = 150.0, knuckleHeightCm = 78.0)).forearmCm, 1e-9)
        val fromKnuckles = BodyLengths.from(me.copy(upperArmCm = 35.0, shoulderHeightCm = 150.0, knuckleHeightCm = 78.0))
        assertEquals(150.0 - 78.0 - 35.0 - 0.05 * height, fromKnuckles.forearmCm, 1e-9)
        assertFalse(fromKnuckles.isUpperArmEstimated)
        assertEquals(72.0, fromKnuckles.armCm, 1e-9)
        val average = BodyLengths.from(me)
        assertEquals(0.146 * height, average.forearmCm, 1e-9)
        assertTrue(average.isUpperArmEstimated)
    }

    @Test fun `my lengths stay inside the sliders, only in the drawing`() {
        val body = BodyLengths.from(me.copy(kneeHeightCm = 63.0, hipHeightCm = 85.0))
        assertEquals(22.0, body.thighCm, 1e-9)
        assertEquals(0.17 / 0.23, body.pressLengths().thigh, 1e-6)
        assertEquals(Limb.THIGH.range.start, BuildLengths.ratiosOf(body, balanced).thighRatio)
    }

    @Test fun `change these lengths starts with the lengths of that man`() {
        val long = BuildLengths.ratiosOf(of(Archetype.LONG_FEMUR), balanced)
        assertEquals(listOf(0.26f, 0.24f, 0.26f, 0.197f, 0.155f, 0.09f, 0.07f, 0.10f), Limb.entries.map { Math.round(it.of(long) * 1000) / 1000f })
        assertEquals(0.105f, BuildLengths.ratiosOf(of(Archetype.WIDE_HIP), balanced).hipHalfRatio, 1e-6f)
        val again = BuildLengths.custom(long, height)
        assertEquals(of(Archetype.LONG_FEMUR).thighCm, again.thighCm, 1e-3)
        assertEquals(of(Archetype.LONG_FEMUR).armCm, again.armCm, 1e-3)
    }

    @Test fun `the lengths of the sliders are kept and come back`() {
        val moved = Limb.entries.fold(balanced) { ratios, limb -> limb.put(ratios, limb.range.endInclusive - 0.01f) }
        assertEquals(moved, balanced.withLengthShares(moved.lengthShares()))
        assertEquals(Limb.entries.map { it.balanced }, balanced.lengthShares().toList())
    }

    @Test fun `the numbers under a press`() {
        val bench = PressFiles.figures.getValue(LiftType.BENCH)
        val body = BodyLengths.from(me)
        val drawn = pressMotion(body, LiftType.BENCH, bench).pressNumbers(0)!!
        assertEquals(37.0, drawn.wayCm, 0.0)
        assertTrue(drawn.isWayEstimated && drawn.isGripEstimated)
        val mine = pressMotion(body, LiftType.BENCH, bench, gripCm = 71.5, appWay = RomResult(32.5, RomSource.TAPE, estimated = false)).pressNumbers(0)!!
        assertEquals(32.5, mine.wayCm, 0.0)
        assertEquals(71.5, mine.gripCm, 0.0)
        assertFalse(mine.isWayEstimated || mine.isGripEstimated)
        val broken = pressMotion(body, LiftType.BENCH, figure = null)
        assertNull(broken.pressNumbers(0))
        assertEquals(3, broken.ticks.size)
    }

    @Test fun `the bar moves as far as in the preview`() {
        fun way(type: Archetype, lift: LiftType) = buildMotion(of(type), lift, PressFiles.figures.getValue(lift)).pressNumbers(0)!!.wayCm.toInt()
        val types = listOf(Archetype.LONG_FEMUR, Archetype.SHORT_FEMUR, Archetype.PROPORTIONAL)
        assertEquals(listOf(64, 58, 61), types.map { way(it, LiftType.OVERHEAD_PRESS) })
        assertEquals(listOf(40, 33, 37), types.map { way(it, LiftType.BENCH) })
    }
}

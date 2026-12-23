package com.saiyanstrong.domain

import com.saiyanstrong.domain.model.BodyProfile
import com.saiyanstrong.domain.model.DemandJoint
import com.saiyanstrong.domain.model.LiftType
import com.saiyanstrong.domain.util.BodyLengths
import com.saiyanstrong.domain.util.BodyStickmanBuilder
import com.saiyanstrong.domain.util.JointDemand
import com.saiyanstrong.domain.util.StickPoint
import com.saiyanstrong.domain.util.StickingPattern
import com.saiyanstrong.domain.util.WeakPointFinder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeakPointFinderTest {
    private fun at(percent: Int) = StickPoint(heightCm = percent * 0.6, romCm = 60.0, massKg = 200.0)

    @Test fun `fewer than three heavy sets makes no claim`() {
        assertEquals(StickingPattern.NeedsSets(3), WeakPointFinder.find(emptyList()))
        assertEquals(StickingPattern.NeedsSets(1), WeakPointFinder.find(listOf(at(50), at(50))))
    }

    @Test fun `three close sticking points are a pattern and the odd one is left out`() {
        val found = WeakPointFinder.find(listOf(at(60), at(10), at(55), null, at(65))) as StickingPattern.Found
        assertEquals(0.60, found.fraction, 1e-9)
        assertEquals(36.0, found.heightCm, 1e-9)
        assertEquals(3, found.matching)
        assertEquals(5, found.sets)
    }

    @Test fun `exactly 15 percent apart still counts, more does not`() {
        assertTrue(WeakPointFinder.find(listOf(at(50), at(55), at(65))) is StickingPattern.Found)
        assertEquals(StickingPattern.Scattered(3), WeakPointFinder.find(listOf(at(50), at(55), at(66))))
    }

    @Test fun `mostly sets without a slow point`() {
        assertEquals(StickingPattern.NoClearPoint(4), WeakPointFinder.find(listOf(at(50), null, null, at(50))))
    }

    @Test fun `the joint is only named when every possible drawing agrees`() {
        fun d(hip: Double, knee: Double) = JointDemand(hip, knee, 0.0)
        assertEquals(DemandJoint.HIPS, WeakPointFinder.hardestJoint(listOf(d(60.0, 40.0), d(70.0, 30.0))))
        assertEquals(DemandJoint.KNEES, WeakPointFinder.hardestJoint(listOf(d(40.0, 60.0))))
        assertNull(WeakPointFinder.hardestJoint(listOf(d(60.0, 40.0), d(45.0, 55.0))))
        assertNull(WeakPointFinder.hardestJoint(listOf(d(0.0, 0.0))))
    }

    @Test fun `demand falls on the way up a squat`() {
        val profile = BodyProfile(measuredAtMs = 0, heightCm = 183.0, kneeTravelCm = 20.0)
        val motion = BodyStickmanBuilder.build(BodyLengths.from(profile), LiftType.SQUAT, 65.0)
        fun hip(fraction: Double) = WeakPointFinder.demandAt(motion, LiftType.SQUAT, fraction, 200.0, 100.0)!!.hipNm
        assertTrue(hip(0.2) > hip(0.6))
        assertTrue(hip(0.6) > hip(0.95))
    }
}

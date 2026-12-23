package com.saiyanstrong.domain

import com.saiyanstrong.domain.model.BarPosition
import com.saiyanstrong.domain.model.BodyProfile
import com.saiyanstrong.domain.model.LiftType
import com.saiyanstrong.domain.model.NodeId
import com.saiyanstrong.domain.util.BodyLengths
import com.saiyanstrong.domain.util.BodyStickmanBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BodyStickmanBuilderTest {
    private val profile = BodyProfile(
        measuredAtMs = 0, heightCm = 183.0, knuckleHeightCm = 78.0, shoulderHeightCm = 150.0,
        kneeHeightCm = 50.0, hipHeightCm = 95.0, squatHipCm = 40.0
    )
    private val body = BodyLengths.from(profile)

    @Test fun `the squat matches the app's distance with the bar over mid-foot`() {
        val motion = BodyStickmanBuilder.build(body, LiftType.SQUAT, 65.0, BarPosition.LOW_BAR)
        assertEquals(65.0, motion.barTravelCm!!, 1.0)
        val bars = (0..50).map { i -> motion.nodesAt(i / 50f).first { it.id == NodeId.BAR }.x }
        assertEquals(bars.min(), bars.max(), 1e-3f)
    }

    @Test fun `low bar leans further forward than high bar`() {
        val high = BodyStickmanBuilder.build(body, LiftType.SQUAT, 65.0, BarPosition.HIGH_BAR)
        val low = BodyStickmanBuilder.build(body, LiftType.SQUAT, 65.0, BarPosition.LOW_BAR)
        assertTrue(low.torsoLeanDeg!! > high.torsoLeanDeg!!)
    }

    @Test fun `the deadlift goes from plate height to the knuckles`() {
        assertEquals(78.0 - 22.5, BodyStickmanBuilder.build(body, LiftType.DEADLIFT, null).barTravelCm!!, 1.0)
    }

    @Test fun `impossible and missing lengths are estimated and named`() {
        val b = BodyLengths.from(profile.copy(shoulderHeightCm = 178.0, kneeHeightCm = null))
        assertEquals(listOf("knee height", "shoulder height"), b.estimated)
        assertEquals(0.818 * 183, b.shoulderCm, 0.01)
    }
}

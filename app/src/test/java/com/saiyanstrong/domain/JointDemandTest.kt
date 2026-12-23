package com.saiyanstrong.domain

import com.saiyanstrong.domain.model.BodyProfile
import com.saiyanstrong.domain.model.LiftType
import com.saiyanstrong.domain.util.BodyLengths
import com.saiyanstrong.domain.util.BodyStickmanBuilder
import com.saiyanstrong.domain.util.JointDemandCalculator
import com.saiyanstrong.domain.util.SideView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JointDemandTest {
    private val profile = BodyProfile(
        measuredAtMs = 0, heightCm = 183.0, knuckleHeightCm = 78.0, shoulderHeightCm = 150.0,
        kneeHeightCm = 50.0, hipHeightCm = 95.0, squatHipCm = 40.0
    )

    @Test fun `the bar alone is weight times distance`() {
        // Bar over 0, hips 20 cm behind it, knees 15 cm in front, back joint 12% of the way to the shoulders.
        val d = JointDemandCalculator.at(SideView(kneeX = 15.0, hipX = -20.0, shoulderX = 5.0, headX = 10.0, barX = 0.0), 100.0, 0.0)
        assertEquals(196.2, d.hipNm, 0.01)
        assertEquals(147.15, d.kneeNm, 0.01)
        assertEquals(166.77, d.backNm, 0.01)
        assertEquals(20.0 / 35.0, d.hipShare, 1e-6)
    }

    @Test fun `more knee travel moves the squat from the hips to the knees`() {
        fun share(travel: Double): Double {
            val body = BodyLengths.from(profile.copy(kneeTravelCm = travel))
            return JointDemandCalculator.hardest(BodyStickmanBuilder.build(body, LiftType.SQUAT, 65.0), 200.0, 100.0)!!.hipShare
        }
        assertTrue(share(15.0) > share(21.0))
        assertTrue(share(21.0) > share(27.0))
    }

    @Test fun `the squat is drawn with the measured knee travel`() {
        val body = BodyLengths.from(profile.copy(kneeTravelCm = 20.0))
        val side = BodyStickmanBuilder.build(body, LiftType.SQUAT, 65.0).sideAt!!(0.5f)
        assertEquals(20.0, side.kneeX, 0.1)
    }
}

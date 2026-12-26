package com.saiyanstrong.presentation.screens.biomechanics

import com.saiyanstrong.domain.model.BiomechanicsPhase
import com.saiyanstrong.domain.model.PoseAngles
import com.saiyanstrong.domain.model.StickmanKeyframe
import org.junit.Assert.assertEquals
import org.junit.Test

class PhaseTicksTest {

    private fun frames(vararg phases: BiomechanicsPhase) =
        phases.map { StickmanKeyframe(it, PoseAngles(hipAngleDeg = 100f, kneeAngleDeg = 76f, torsoAngleDeg = 40f)) }

    @Test
    fun `a squat is at the bottom in the middle and stands at both ends`() {
        val ticks = phaseTicks(
            frames(
                BiomechanicsPhase.STANDING, BiomechanicsPhase.DESCENT_MID, BiomechanicsPhase.PARALLEL, BiomechanicsPhase.BOTTOM,
                BiomechanicsPhase.ASCENT_STICK, BiomechanicsPhase.ASCENT_MID, BiomechanicsPhase.STANDING
            )
        )
        assertEquals(listOf("STAND", "PARALLEL", "BOTTOM", "GRIND", "STAND"), ticks.map { it.label })
        assertEquals(0f, ticks.first().fraction, 0f)
        assertEquals(0.5f, ticks[2].fraction, 0f)
        assertEquals(1f, ticks.last().fraction, 0f)
    }

    @Test
    fun `without a movement there are no names`() {
        assertEquals(emptyList<Any>(), phaseTicks(emptyList()))
        assertEquals(emptyList<Any>(), phaseTicks(frames(BiomechanicsPhase.STANDING)))
    }
}

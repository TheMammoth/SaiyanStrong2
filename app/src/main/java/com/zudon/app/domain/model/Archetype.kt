package com.zudon.app.domain.model

import kotlinx.serialization.Serializable

/**
 * 4 fixed body-proportion archetypes, plus [CUSTOM] — a 5th, permanent option where the user
 * dials in their own exact proportions via live sliders (femur/shin/torso/shoulder/hip/foot
 * ratios), persisted as [LimbRatios] via [com.zudon.app.domain.repository.UserRepository].
 */
@Serializable
enum class Archetype {
    LONG_FEMUR, SHORT_FEMUR, PROPORTIONAL, WIDE_HIP, CUSTOM,
    /** The user's own body, from their measurements: no JSON entry, see [com.zudon.app.domain.usecase.GetMyStickmanUseCase]. */
    ME;

    companion object {
        /** The four built-in body types. */
        val FIXED = listOf(LONG_FEMUR, SHORT_FEMUR, PROPORTIONAL, WIDE_HIP)
    }
}

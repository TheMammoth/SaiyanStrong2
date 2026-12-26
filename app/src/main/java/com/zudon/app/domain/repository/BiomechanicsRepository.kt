package com.zudon.app.domain.repository

import com.zudon.app.domain.model.Archetype
import com.zudon.app.domain.model.ArchetypeAnimation
import com.zudon.app.domain.model.ArchetypeInfo
import com.zudon.app.domain.model.LiftType

interface BiomechanicsRepository {
    /** @throws IllegalStateException if no keyframe content exists for this archetype/lift
     * pairing (currently true for every DEADLIFT entry — Phase 1 ships SQUAT only, and the
     * UI never requests DEADLIFT since its Lift Selector button stays disabled). */
    suspend fun getAnimation(archetype: Archetype, lift: LiftType): ArchetypeAnimation

    suspend fun getArchetypeInfoList(): List<ArchetypeInfo>

    fun getSupportedArchetypes(): List<Archetype>
}

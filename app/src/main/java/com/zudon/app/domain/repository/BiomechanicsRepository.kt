package com.zudon.app.domain.repository

import com.zudon.app.domain.model.Archetype
import com.zudon.app.domain.model.ArchetypeAnimation
import com.zudon.app.domain.model.ArchetypeInfo
import com.zudon.app.domain.model.LiftType
import com.zudon.app.domain.model.TurnedMen
import com.zudon.app.domain.util.ManFigure

interface BiomechanicsRepository {
    /** @throws IllegalStateException if no keyframe content exists for this archetype/lift
     * pairing (currently true for every DEADLIFT entry — Phase 1 ships SQUAT only, and the
     * UI never requests DEADLIFT since its Lift Selector button stays disabled). */
    suspend fun getAnimation(archetype: Archetype, lift: LiftType): ArchetypeAnimation

    suspend fun getArchetypeInfoList(): List<ArchetypeInfo>

    fun getSupportedArchetypes(): List<Archetype>

    /** The man for the squat and the deadlift, read and prepared once. Null = the file is broken. */
    suspend fun getManFigure(): ManFigure?

    /** The two presses from 45 degrees, read once. Null = the file is broken. */
    suspend fun getTurnedMen(): TurnedMen?

    /** The WebP file with all frames of a press. Null = missing. */
    suspend fun getTurnedPicture(file: String): ByteArray?
}

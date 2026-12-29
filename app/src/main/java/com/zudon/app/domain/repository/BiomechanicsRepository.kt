package com.zudon.app.domain.repository

import com.zudon.app.domain.model.Archetype
import com.zudon.app.domain.model.ArchetypeInfo
import com.zudon.app.domain.model.BuildTexts
import com.zudon.app.domain.model.LiftType
import com.zudon.app.domain.model.TurnedMen
import com.zudon.app.domain.util.ManFigure
import com.zudon.app.domain.util.PressFigure

interface BiomechanicsRepository {
    /** @throws IllegalStateException if there are none for this pair: only the four built-in body types have some. */
    suspend fun getBuildTexts(archetype: Archetype, lift: LiftType): BuildTexts

    suspend fun getArchetypeInfoList(): List<ArchetypeInfo>

    fun getSupportedArchetypes(): List<Archetype>

    /** The man for the squat and the deadlift, read and prepared once. Null = the file is broken. */
    suspend fun getManFigure(): ManFigure?

    /** The man of a press, read when it is opened for the first time and then kept. Null = the file is broken, or [lift] is no press. */
    suspend fun getPressFigure(lift: LiftType): PressFigure?

    /** The two presses from 45 degrees, read once. Null = the file is broken. */
    suspend fun getTurnedMen(): TurnedMen?

    /** The WebP file with all frames of a press. Null = missing. */
    suspend fun getTurnedPicture(file: String): ByteArray?
}

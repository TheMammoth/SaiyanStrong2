package com.zudon.app.domain.repository

import com.zudon.app.domain.model.ExerciseDrawings
import com.zudon.app.domain.model.ExerciseMotions
import com.zudon.app.domain.model.MuscleMap

interface ExerciseDrawingRepository {
    /** Null = the file can't be read. */
    suspend fun get(): ExerciseDrawings?

    /** How the exercises move. Null = the file can't be read. */
    suspend fun getMotions(): ExerciseMotions?

    /** The man with all his muscles, front and back. Null = the file can't be read. */
    suspend fun getMuscleMap(): MuscleMap?

    /** The WebP file with all frames of a motion. Null = missing. */
    suspend fun getMotionPicture(name: String): ByteArray?
}

package com.zudon.app.domain.repository

import com.zudon.app.domain.model.ExerciseDrawings
import com.zudon.app.domain.model.ExerciseMotions

interface ExerciseDrawingRepository {
    /** Null = the file can't be read. */
    suspend fun get(): ExerciseDrawings?

    /** How the exercises move. Null = the file can't be read. */
    suspend fun getMotions(): ExerciseMotions?

    /** The WebP file with all frames of a motion. Null = missing. */
    suspend fun getMotionPicture(name: String): ByteArray?
}

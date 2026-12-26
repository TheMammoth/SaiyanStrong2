package com.zudon.app.domain.repository

import com.zudon.app.domain.model.ExerciseDrawings

interface ExerciseDrawingRepository {
    /** Null = the file can't be read. */
    suspend fun get(): ExerciseDrawings?
}

package com.saiyanstrong.domain.repository

import com.saiyanstrong.domain.model.ExerciseDrawings

interface ExerciseDrawingRepository {
    /** Null = the file can't be read. */
    suspend fun get(): ExerciseDrawings?
}

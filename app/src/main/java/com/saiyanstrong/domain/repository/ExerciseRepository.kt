package com.saiyanstrong.domain.repository

import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.ExerciseUsage
import kotlinx.coroutines.flow.Flow

interface ExerciseRepository {
    fun getAllExercises(): Flow<List<Exercise>>
    fun getExerciseById(exerciseId: Int): Flow<Exercise?>
    fun getExerciseUsage(): Flow<Map<Int, ExerciseUsage>>
    suspend fun setRestTimerSec(exerciseId: Int, seconds: Int?)
    /** null = back to the automatic max. */
    suspend fun setFixedMaxKg(exerciseId: Int, maxKg: Double?)
    /** Exercise id → the user's own note. */
    fun getExerciseNotes(): Flow<Map<Int, String>>
    /** A blank note is removed. */
    suspend fun setExerciseNote(exerciseId: Int, note: String)
}

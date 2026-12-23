package com.saiyanstrong.domain.repository

import com.saiyanstrong.domain.model.TapeRom
import kotlinx.coroutines.flow.Flow

/** Measured ranges of motion per exercise: by tape (stored) and from saved video analyses. */
interface ExerciseRomRepository {
    fun getTapeRom(exerciseId: Int): Flow<TapeRom?>
    suspend fun saveTapeRom(exerciseId: Int, rom: TapeRom)
    suspend fun removeTapeRom(exerciseId: Int)
    /** ROMs (cm) of the last [limit] Measured/Estimated analyses, newest first. */
    fun getVideoRomsCm(exerciseId: Int, limit: Int): Flow<List<Double>>
    /** Exercise id → tape ROM (cm), all exercises. */
    fun getAllTapeRomsCm(): Flow<Map<Int, Double>>
    /** Exercise id → ROMs (cm) of its Measured/Estimated analyses, newest first. */
    fun getAllVideoRomsCm(): Flow<Map<Int, List<Double>>>
}

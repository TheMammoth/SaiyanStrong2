package com.saiyanstrong.domain.repository

import com.saiyanstrong.domain.model.MeasuredRom
import com.saiyanstrong.domain.model.TapeRom
import kotlinx.coroutines.flow.Flow

/** Measured ranges of motion: by tape (stored) and from saved video analyses. */
interface ExerciseRomRepository {
    /** All tape measurements, one per exercise and style. */
    fun getTapeRoms(): Flow<List<MeasuredRom>>
    /** ROMs of all Measured/Estimated analyses, newest first, with the style of their set. */
    fun getVideoRoms(): Flow<List<MeasuredRom>>
    /** [styleId] null = the lift's normal ROM. */
    suspend fun saveTapeRom(exerciseId: Int, styleId: Long?, rom: TapeRom)
    suspend fun removeTapeRoms(exerciseId: Int, styleIds: Set<Long?>)
}

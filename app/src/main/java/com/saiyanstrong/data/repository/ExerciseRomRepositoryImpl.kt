package com.saiyanstrong.data.repository

import com.saiyanstrong.data.local.dao.ExerciseRomDao
import com.saiyanstrong.data.local.dao.VideoAnalysisDao
import com.saiyanstrong.data.local.entity.ExerciseRomEntity
import com.saiyanstrong.domain.model.RomSource
import com.saiyanstrong.domain.model.TapeRom
import com.saiyanstrong.domain.repository.ExerciseRomRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ExerciseRomRepositoryImpl @Inject constructor(
    private val exerciseRomDao: ExerciseRomDao,
    private val videoAnalysisDao: VideoAnalysisDao
) : ExerciseRomRepository {

    override fun getTapeRom(exerciseId: Int): Flow<TapeRom?> =
        exerciseRomDao.getForExercise(exerciseId).map { row -> row?.let { TapeRom(it.romCm, it.measuredAtMs) } }

    override suspend fun saveTapeRom(exerciseId: Int, rom: TapeRom) =
        exerciseRomDao.upsert(ExerciseRomEntity(exerciseId, rom.romCm, RomSource.TAPE.name, rom.measuredAtMs))

    override suspend fun removeTapeRom(exerciseId: Int) = exerciseRomDao.deleteForExercise(exerciseId)

    override fun getVideoRomsCm(exerciseId: Int, limit: Int): Flow<List<Double>> =
        videoAnalysisDao.getRecentRomsCm(exerciseId, limit)

    override fun getAllTapeRomsCm(): Flow<Map<Int, Double>> =
        exerciseRomDao.getAll().map { rows -> rows.associate { it.exerciseId to it.romCm } }

    override fun getAllVideoRomsCm(): Flow<Map<Int, List<Double>>> =
        videoAnalysisDao.getAllRomRows().map { rows -> rows.groupBy({ it.exerciseId }, { it.romCm }) }
}

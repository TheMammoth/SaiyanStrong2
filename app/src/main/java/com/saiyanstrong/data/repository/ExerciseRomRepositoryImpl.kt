package com.saiyanstrong.data.repository

import com.saiyanstrong.data.local.dao.ExerciseRomDao
import com.saiyanstrong.data.local.dao.VideoAnalysisDao
import com.saiyanstrong.data.local.entity.ExerciseRomEntity
import com.saiyanstrong.domain.model.MeasuredRom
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

    override fun getTapeRoms(): Flow<List<MeasuredRom>> = exerciseRomDao.getAll().map { rows ->
        rows.map { MeasuredRom(it.exerciseId, it.styleId.takeIf { id -> id != NO_STYLE }, it.romCm, it.measuredAtMs) }
    }

    override fun getVideoRoms(): Flow<List<MeasuredRom>> = videoAnalysisDao.getAllRomRows().map { rows ->
        rows.map { MeasuredRom(it.exerciseId, it.styleId, it.romCm, it.createdAtMs) }
    }

    override suspend fun saveTapeRom(exerciseId: Int, styleId: Long?, rom: TapeRom) = exerciseRomDao.upsert(
        ExerciseRomEntity(exerciseId, styleId ?: NO_STYLE, rom.romCm, RomSource.TAPE.name, rom.measuredAtMs)
    )

    override suspend fun removeTapeRoms(exerciseId: Int, styleIds: Set<Long?>) =
        exerciseRomDao.delete(exerciseId, styleIds.map { it ?: NO_STYLE })

    private companion object {
        const val NO_STYLE = 0L
    }
}

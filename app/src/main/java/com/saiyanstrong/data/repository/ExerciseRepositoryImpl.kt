package com.saiyanstrong.data.repository

import com.saiyanstrong.data.local.dao.ExerciseDao
import com.saiyanstrong.data.local.dao.ExerciseLogDao
import com.saiyanstrong.data.local.entity.ExerciseNoteEntity
import com.saiyanstrong.data.mapper.toDomain
import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.ExerciseUsage
import com.saiyanstrong.domain.repository.ExerciseRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ExerciseRepositoryImpl @Inject constructor(
    private val exerciseDao: ExerciseDao,
    private val exerciseLogDao: ExerciseLogDao
) : ExerciseRepository {

    override fun getAllExercises(): Flow<List<Exercise>> =
        exerciseDao.getAll().map { entities -> entities.map { it.toDomain() } }

    override fun getExerciseById(exerciseId: Int): Flow<Exercise?> =
        exerciseDao.getById(exerciseId).map { it?.toDomain() }

    override fun getExerciseUsage(): Flow<Map<Int, ExerciseUsage>> =
        exerciseLogDao.getUsage().map { rows -> rows.associate { it.exerciseId to ExerciseUsage(it.count, it.lastUsedMs) } }

    override suspend fun setRestTimerSec(exerciseId: Int, seconds: Int?) =
        exerciseDao.updateRestTimer(exerciseId, seconds)

    override suspend fun setFixedMaxKg(exerciseId: Int, maxKg: Double?) =
        exerciseDao.updateFixedMax(exerciseId, maxKg)

    override fun getExerciseNotes(): Flow<Map<Int, String>> =
        exerciseDao.getNotes().map { notes -> notes.associate { it.exerciseId to it.note } }

    override suspend fun setExerciseNote(exerciseId: Int, note: String) {
        val text = note.trim()
        if (text.isEmpty()) exerciseDao.deleteNote(exerciseId)
        else exerciseDao.insertNotes(listOf(ExerciseNoteEntity(exerciseId, text, System.currentTimeMillis())))
    }
}

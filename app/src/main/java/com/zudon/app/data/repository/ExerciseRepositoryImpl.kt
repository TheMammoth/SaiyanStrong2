package com.zudon.app.data.repository

import com.zudon.app.data.local.dao.ExerciseDao
import com.zudon.app.data.local.dao.ExerciseLogDao
import com.zudon.app.data.local.entity.ExerciseNoteEntity
import com.zudon.app.data.mapper.toDomain
import com.zudon.app.domain.model.Exercise
import com.zudon.app.domain.model.ExerciseUsage
import com.zudon.app.domain.repository.ExerciseRepository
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

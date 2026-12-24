package com.saiyanstrong.data.repository

import android.content.Context
import android.util.Log
import com.saiyanstrong.domain.model.BuiltInProgram
import com.saiyanstrong.domain.repository.BuiltInProgramRepository
import com.saiyanstrong.domain.repository.ExerciseRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/** Reads `assets/programs/library.json` once. */
@Singleton
class BuiltInProgramRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val exerciseRepository: ExerciseRepository
) : BuiltInProgramRepository {
    private val mutex = Mutex()
    private var cached: List<BuiltInProgram>? = null
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun getPrograms(): List<BuiltInProgram> {
        val programs = mutex.withLock {
            cached ?: withContext(Dispatchers.IO) {
                runCatching {
                    context.assets.open(ASSET).bufferedReader().use { json.decodeFromString<List<BuiltInProgram>>(it.readText()) }
                }.onFailure { Log.e(TAG, "Can't read $ASSET", it) }.getOrNull()
            }.also { cached = it }
        }.orEmpty()
        val knownIds = exerciseRepository.getAllExercises().first().map { it.id }.toSet()
        return programs.map { it.withOnly(knownIds) }
    }

    private fun BuiltInProgram.withOnly(knownIds: Set<Int>): BuiltInProgram {
        val missing = days.flatMap { it.exercises }.map { it.id }.filterNot { it in knownIds }.distinct()
        if (missing.isEmpty()) return this
        Log.w(TAG, "$key: skipped unknown exercises $missing")
        return copy(
            startKg = startKg.filter { it.id in knownIds },
            maxExerciseIds = maxExerciseIds.filter { it in knownIds },
            days = days.map { day -> day.copy(exercises = day.exercises.filter { it.id in knownIds }) }
        )
    }

    private companion object {
        const val ASSET = "programs/library.json"
        const val TAG = "BuiltInPrograms"
    }
}

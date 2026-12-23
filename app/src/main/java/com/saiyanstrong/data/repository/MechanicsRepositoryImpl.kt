package com.saiyanstrong.data.repository

import android.content.Context
import com.saiyanstrong.domain.model.ExerciseMechanics
import com.saiyanstrong.domain.repository.MechanicsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

private const val MECHANICS_ASSET = "exercise_mechanics.json"

/** Reads assets/exercise_mechanics.json once and keeps it in memory. Edit the JSON to tune values. */
@Singleton
class MechanicsRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : MechanicsRepository {

    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()
    private var cache: Map<Int, ExerciseMechanics>? = null

    override suspend fun getAll(): Map<Int, ExerciseMechanics> = withContext(Dispatchers.IO) {
        mutex.withLock {
            cache ?: runCatching {
                val text = context.assets.open(MECHANICS_ASSET).bufferedReader().use { it.readText() }
                json.decodeFromString<List<ExerciseMechanics>>(text).associateBy { it.id }
            }.getOrDefault(emptyMap()).also { cache = it }
        }
    }

    override suspend fun get(exerciseId: Int): ExerciseMechanics? = getAll()[exerciseId]
}

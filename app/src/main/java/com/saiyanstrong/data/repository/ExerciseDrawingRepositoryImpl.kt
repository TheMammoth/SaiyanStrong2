package com.saiyanstrong.data.repository

import android.content.Context
import com.saiyanstrong.domain.model.ExerciseDrawings
import com.saiyanstrong.domain.repository.ExerciseDrawingRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

private const val ASSET = "exercise_drawings.json"

/** Reads assets/exercise_drawings.json once and keeps it in memory. */
@Singleton
class ExerciseDrawingRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : ExerciseDrawingRepository {

    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()
    private var cache: ExerciseDrawings? = null

    override suspend fun get(): ExerciseDrawings? = withContext(Dispatchers.IO) {
        mutex.withLock {
            cache ?: runCatching {
                json.decodeFromString<ExerciseDrawings>(context.assets.open(ASSET).bufferedReader().use { it.readText() })
            }.getOrNull().also { cache = it }
        }
    }
}

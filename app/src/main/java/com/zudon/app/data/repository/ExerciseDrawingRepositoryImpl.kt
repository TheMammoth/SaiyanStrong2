package com.zudon.app.data.repository

import android.content.Context
import com.zudon.app.domain.model.ExerciseDrawings
import com.zudon.app.domain.model.ExerciseMotions
import com.zudon.app.domain.model.MuscleMap
import com.zudon.app.domain.repository.ExerciseDrawingRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

private const val DRAWINGS = "exercise_drawings.json"
private const val MOTIONS = "exercise_motion.json"
private const val MUSCLES = "muscle_map.json"
private const val MOTION_PICTURES = "exercise_motion"

/** Reads the three JSON files of the assets once and keeps them in memory; the pictures are read each time. */
@Singleton
class ExerciseDrawingRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : ExerciseDrawingRepository {

    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()
    private var drawings: ExerciseDrawings? = null
    private var motions: ExerciseMotions? = null
    private var muscleMap: MuscleMap? = null

    override suspend fun get(): ExerciseDrawings? = withContext(Dispatchers.IO) {
        mutex.withLock { drawings ?: read<ExerciseDrawings>(DRAWINGS).also { drawings = it } }
    }

    override suspend fun getMotions(): ExerciseMotions? = withContext(Dispatchers.IO) {
        mutex.withLock { motions ?: read<ExerciseMotions>(MOTIONS).also { motions = it } }
    }

    override suspend fun getMuscleMap(): MuscleMap? = withContext(Dispatchers.IO) {
        mutex.withLock { muscleMap ?: read<MuscleMap>(MUSCLES).also { muscleMap = it } }
    }

    override suspend fun getMotionPicture(name: String): ByteArray? = withContext(Dispatchers.IO) {
        runCatching { context.assets.open("$MOTION_PICTURES/$name.webp").use { it.readBytes() } }.getOrNull()
    }

    private inline fun <reified T> read(asset: String): T? = runCatching {
        json.decodeFromString<T>(context.assets.open(asset).bufferedReader().use { it.readText() })
    }.getOrNull()
}

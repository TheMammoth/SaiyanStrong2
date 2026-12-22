package com.saiyanstrong.data.repository

import android.content.Context
import com.saiyanstrong.domain.model.MilestoneDef
import com.saiyanstrong.domain.repository.MilestoneRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/** Reads `assets/recaps/milestones.json` once. A broken file means no milestones, never a crash. */
@Singleton
class MilestoneRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
) : MilestoneRepository {
    private val mutex = Mutex()
    private var cached: List<MilestoneDef>? = null
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun getMilestones(): List<MilestoneDef> = mutex.withLock {
        cached ?: withContext(Dispatchers.IO) {
            runCatching {
                context.assets.open(ASSET).bufferedReader().use { json.decodeFromString<List<MilestoneDef>>(it.readText()) }
            }.getOrDefault(emptyList())
        }.also { cached = it }
    }

    private companion object {
        const val ASSET = "recaps/milestones.json"
    }
}

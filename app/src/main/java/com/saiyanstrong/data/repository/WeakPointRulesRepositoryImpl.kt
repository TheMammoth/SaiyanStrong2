package com.saiyanstrong.data.repository

import android.content.Context
import com.saiyanstrong.domain.model.WeakPointRules
import com.saiyanstrong.domain.repository.WeakPointRulesRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/** Reads `assets/weak_point_rules.json` once. */
@Singleton
class WeakPointRulesRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
) : WeakPointRulesRepository {
    private val mutex = Mutex()
    private var cached: WeakPointRules? = null
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun getRules(): WeakPointRules? = mutex.withLock {
        cached ?: withContext(Dispatchers.IO) {
            runCatching {
                context.assets.open(ASSET).bufferedReader().use { json.decodeFromString<WeakPointRules>(it.readText()) }
            }.getOrNull()
        }.also { cached = it }
    }

    private companion object {
        const val ASSET = "weak_point_rules.json"
    }
}

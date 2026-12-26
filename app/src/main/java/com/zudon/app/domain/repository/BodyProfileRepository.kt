package com.zudon.app.domain.repository

import com.zudon.app.domain.model.BodyProfile
import kotlinx.coroutines.flow.Flow

/** Body measurements for Work (kJ). Each save adds a row; the newest one is used. */
interface BodyProfileRepository {
    fun getLatest(): Flow<BodyProfile?>
    suspend fun save(profile: BodyProfile)
}

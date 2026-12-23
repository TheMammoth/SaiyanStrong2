package com.saiyanstrong.domain.repository

import com.saiyanstrong.domain.model.LiftStyle
import kotlinx.coroutines.flow.Flow

/** Styles (modifiers) of the competition lifts. */
interface LiftStyleRepository {
    /** Exercise id → its styles, removed ones included (old sets may still use them). */
    fun getAll(): Flow<Map<Int, List<LiftStyle>>>
    /** Adds ([LiftStyle.id] 0) or updates a style. */
    suspend fun save(style: LiftStyle)
    /** Hides a style; sets that use it keep it. */
    suspend fun archive(styleId: Long)
    /** Brings back all removed styles of a lift. */
    suspend fun restoreRemoved(exerciseId: Int)
}

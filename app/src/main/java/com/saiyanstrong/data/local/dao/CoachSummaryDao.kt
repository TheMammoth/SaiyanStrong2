package com.saiyanstrong.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.saiyanstrong.data.local.entity.CoachSummaryEntity

@Dao
interface CoachSummaryDao {
    @Query("SELECT summary FROM coach_summaries WHERE request_hash = :requestHash")
    suspend fun getSummary(requestHash: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: CoachSummaryEntity)
}

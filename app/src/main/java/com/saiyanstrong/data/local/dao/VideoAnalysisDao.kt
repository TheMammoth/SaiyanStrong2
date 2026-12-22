package com.saiyanstrong.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.saiyanstrong.data.local.entity.VideoAnalysisEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface VideoAnalysisDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(analysis: VideoAnalysisEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(analyses: List<VideoAnalysisEntity>)

    @Query("SELECT * FROM video_analyses WHERE set_log_id = :setLogId")
    suspend fun getForSetLog(setLogId: Long): VideoAnalysisEntity?

    @Query("SELECT * FROM video_analyses")
    fun getAll(): Flow<List<VideoAnalysisEntity>>

    @Query("DELETE FROM video_analyses WHERE set_log_id = :setLogId")
    suspend fun deleteForSetLog(setLogId: Long)

    @Query("DELETE FROM video_analyses")
    suspend fun deleteAll()
}

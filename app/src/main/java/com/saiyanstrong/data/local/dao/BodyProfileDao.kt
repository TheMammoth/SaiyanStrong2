package com.saiyanstrong.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.saiyanstrong.data.local.entity.BodyProfileEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BodyProfileDao {
    @Query("SELECT * FROM body_profiles ORDER BY measured_at_ms DESC, id DESC LIMIT 1")
    fun getLatest(): Flow<BodyProfileEntity?>

    @Query("SELECT * FROM body_profiles ORDER BY measured_at_ms DESC")
    fun getAll(): Flow<List<BodyProfileEntity>>

    @Insert
    suspend fun insert(profile: BodyProfileEntity): Long

    @Insert
    suspend fun insertAll(profiles: List<BodyProfileEntity>)

    @Query("DELETE FROM body_profiles")
    suspend fun deleteAll()
}

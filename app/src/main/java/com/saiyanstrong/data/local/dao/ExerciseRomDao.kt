package com.saiyanstrong.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.saiyanstrong.data.local.entity.ExerciseRomEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ExerciseRomDao {
    @Query("SELECT * FROM exercise_roms")
    fun getAll(): Flow<List<ExerciseRomEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rom: ExerciseRomEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(roms: List<ExerciseRomEntity>)

    @Query("DELETE FROM exercise_roms WHERE exercise_id = :exerciseId AND style_id IN (:styleIds)")
    suspend fun delete(exerciseId: Int, styleIds: List<Long>)

    @Query("DELETE FROM exercise_roms")
    suspend fun deleteAll()
}

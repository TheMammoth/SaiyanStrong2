package com.saiyanstrong.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.saiyanstrong.data.local.entity.ExerciseEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ExerciseDao {
    @Query("SELECT * FROM exercises ORDER BY name ASC")
    fun getAll(): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercises WHERE id = :exerciseId")
    fun getById(exerciseId: Int): Flow<ExerciseEntity?>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(exercises: List<ExerciseEntity>)

    @Query("UPDATE exercises SET rest_timer_sec = :seconds WHERE id = :exerciseId")
    suspend fun updateRestTimer(exerciseId: Int, seconds: Int?)

    @Query("UPDATE exercises SET fixed_max_kg = :maxKg WHERE id = :exerciseId")
    suspend fun updateFixedMax(exerciseId: Int, maxKg: Double?)

    @Query("UPDATE exercises SET fixed_max_kg = NULL")
    suspend fun clearFixedMaxes()
}

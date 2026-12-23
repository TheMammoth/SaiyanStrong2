package com.saiyanstrong.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.saiyanstrong.data.local.entity.ExerciseEntity
import com.saiyanstrong.data.local.entity.ExerciseNoteEntity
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

    @Query("SELECT * FROM exercise_notes")
    fun getNotes(): Flow<List<ExerciseNoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotes(notes: List<ExerciseNoteEntity>)

    @Query("DELETE FROM exercise_notes WHERE exercise_id = :exerciseId")
    suspend fun deleteNote(exerciseId: Int)

    @Query("DELETE FROM exercise_notes")
    suspend fun deleteAllNotes()
}

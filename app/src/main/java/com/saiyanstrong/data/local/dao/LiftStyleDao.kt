package com.saiyanstrong.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.saiyanstrong.data.local.entity.LiftStyleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LiftStyleDao {
    @Query("SELECT * FROM lift_styles ORDER BY id")
    fun getAll(): Flow<List<LiftStyleEntity>>

    @Insert
    suspend fun insert(style: LiftStyleEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMissing(styles: List<LiftStyleEntity>)

    @Update
    suspend fun update(style: LiftStyleEntity)

    @Query("UPDATE lift_styles SET archived = 1 WHERE id = :id")
    suspend fun archive(id: Long)

    @Query("UPDATE lift_styles SET archived = 0 WHERE exercise_id = :exerciseId")
    suspend fun restoreForExercise(exerciseId: Int)

    @Query("DELETE FROM lift_styles")
    suspend fun deleteAll()
}

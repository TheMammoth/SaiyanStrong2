package com.saiyanstrong.data.local.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.saiyanstrong.data.local.entity.ExerciseLogEntity
import kotlinx.coroutines.flow.Flow

data class ExerciseUsageRow(
    @ColumnInfo(name = "exercise_id") val exerciseId: Int,
    val count: Int,
    @ColumnInfo(name = "last_used_ms") val lastUsedMs: Long
)

@Dao
interface ExerciseLogDao {
    @Query("SELECT * FROM exercise_logs WHERE session_id = :sessionId ORDER BY order_index ASC")
    fun getForSession(sessionId: Long): Flow<List<ExerciseLogEntity>>

    @Insert
    suspend fun insert(exerciseLog: ExerciseLogEntity): Long

    @Insert
    suspend fun insertAll(exerciseLogs: List<ExerciseLogEntity>)

    @Update
    suspend fun update(exerciseLog: ExerciseLogEntity)

    /** Its sets go with it: move them first. */
    @Query("DELETE FROM exercise_logs WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM exercise_logs WHERE session_id = :sessionId")
    suspend fun deleteForSession(sessionId: Long)

    @Query("DELETE FROM exercise_logs")
    suspend fun deleteAll()

    @Query("SELECT * FROM exercise_logs")
    fun getAll(): Flow<List<ExerciseLogEntity>>

    @Query("""
        SELECT el.id FROM exercise_logs el
        INNER JOIN sessions s ON el.session_id = s.id
        WHERE el.exercise_id = :exerciseId
        ORDER BY s.date_ms DESC
        LIMIT 1
    """)
    suspend fun getMostRecentExerciseLogId(exerciseId: Int): Long?

    @Query("""
        SELECT el.exercise_id, COUNT(*) AS count, MAX(s.date_ms) AS last_used_ms
        FROM exercise_logs el
        INNER JOIN sessions s ON el.session_id = s.id
        GROUP BY el.exercise_id
    """)
    fun getUsage(): Flow<List<ExerciseUsageRow>>
}

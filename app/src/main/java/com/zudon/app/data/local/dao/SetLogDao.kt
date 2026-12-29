package com.zudon.app.data.local.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.zudon.app.data.local.entity.SetLogEntity
import kotlinx.coroutines.flow.Flow

data class SetContext(val sessionId: Long, val exerciseId: Int)

data class SetWithDate(
    val id: Long,
    @ColumnInfo(name = "date_ms") val dateMs: Long,
    @ColumnInfo(name = "session_id") val sessionId: Long,
    @ColumnInfo(name = "weight_kg") val weightKg: Double,
    val reps: Int,
    @ColumnInfo(name = "is_failure") val isFailure: Boolean,
    @ColumnInfo(name = "style_id") val styleId: Long?,
    @ColumnInfo(name = "set_type") val setType: String
)

@Dao
interface SetLogDao {
    @Query("SELECT * FROM set_logs WHERE exercise_log_id = :exerciseLogId ORDER BY set_number ASC")
    fun getForExerciseLog(exerciseLogId: Long): Flow<List<SetLogEntity>>

    @Insert
    suspend fun insert(setLog: SetLogEntity): Long

    @Query("SELECT rpe FROM set_logs WHERE id = :setLogId")
    suspend fun getRpe(setLogId: Long): Float?

    @Insert
    suspend fun insertAll(setLogs: List<SetLogEntity>)

    @Query("DELETE FROM set_logs WHERE exercise_log_id IN (SELECT id FROM exercise_logs WHERE session_id = :sessionId)")
    suspend fun deleteForSession(sessionId: Long)

    @Query("DELETE FROM set_logs")
    suspend fun deleteAll()

    @Query("UPDATE set_logs SET weight_kg = :weightKg, reps = :reps, is_failure = :isFailure, volume_kg = :volumeKg WHERE id = :id")
    suspend fun update(id: Long, weightKg: Double, reps: Int, isFailure: Boolean, volumeKg: Double)

    @Query("DELETE FROM set_logs WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE set_logs SET set_type = :setType WHERE id = :id")
    suspend fun updateSetType(id: Long, setType: String)

    @Query("UPDATE set_logs SET style_id = :styleId WHERE id = :id")
    suspend fun updateStyle(id: Long, styleId: Long?)

    @Query("UPDATE set_logs SET exercise_log_id = :exerciseLogId, set_number = :setNumber WHERE id = :id")
    suspend fun place(id: Long, exerciseLogId: Long, setNumber: Int)

    @Query("SELECT * FROM set_logs WHERE id = :id")
    suspend fun getById(id: Long): SetLogEntity?

    @Query(
        "SELECT el.session_id AS sessionId, el.exercise_id AS exerciseId FROM set_logs sl " +
            "JOIN exercise_logs el ON el.id = sl.exercise_log_id WHERE sl.id = :id"
    )
    suspend fun getSetContext(id: Long): SetContext?

    /** The sets in the same exercise log as set [id], itself too (that exercise's sets in its session), in the order of the list. */
    @Query("SELECT * FROM set_logs WHERE exercise_log_id = (SELECT exercise_log_id FROM set_logs WHERE id = :id) ORDER BY set_number ASC")
    suspend fun getSiblings(id: Long): List<SetLogEntity>

    @Query("SELECT * FROM set_logs")
    fun getAll(): Flow<List<SetLogEntity>>

    @Query("""
        SELECT sl.id, s.date_ms, s.id AS session_id, sl.weight_kg, sl.reps, sl.is_failure, sl.style_id, sl.set_type
        FROM set_logs sl
        INNER JOIN exercise_logs el ON sl.exercise_log_id = el.id
        INNER JOIN sessions s ON el.session_id = s.id
        WHERE el.exercise_id = :exerciseId
        ORDER BY s.date_ms ASC, sl.set_number ASC
    """)
    fun getHistoryForExercise(exerciseId: Int): Flow<List<SetWithDate>>
}

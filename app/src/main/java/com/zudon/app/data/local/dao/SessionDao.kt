package com.zudon.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.zudon.app.data.local.entity.SessionEntity
import com.zudon.app.domain.model.PhoneContent
import com.zudon.app.domain.model.WorkoutPower
import kotlinx.coroutines.flow.Flow

@Dao
interface SessionDao {
    @Query("SELECT * FROM sessions ORDER BY date_ms DESC")
    fun getAll(): Flow<List<SessionEntity>>

    @Query("SELECT * FROM sessions WHERE id = :sessionId")
    fun getById(sessionId: Long): Flow<SessionEntity?>

    @Query("SELECT id FROM sessions WHERE date_ms = :dateMs LIMIT 1")
    suspend fun getIdByDate(dateMs: Long): Long?

    @Insert
    suspend fun insert(session: SessionEntity): Long

    @Insert
    suspend fun insertAll(sessions: List<SessionEntity>)

    @Query("DELETE FROM sessions WHERE id = :sessionId")
    suspend fun deleteById(sessionId: Long)

    @Query("DELETE FROM sessions")
    suspend fun deleteAll()

    @Query("UPDATE sessions SET title = :title WHERE id = :id")
    suspend fun updateTitle(id: Long, title: String)

    @Query("UPDATE sessions SET date_ms = :dateMs, duration_ms = :durationMs WHERE id = :id")
    suspend fun updateTimes(id: Long, dateMs: Long, durationMs: Long)

    @Query("UPDATE sessions SET title = :title, notes = :notes WHERE id = :id")
    suspend fun updateNameAndNote(id: Long, title: String, notes: String)

    @Query("UPDATE sessions SET total_volume_kg = :totalVolumeKg, power_earned = :powerEarned WHERE id = :id")
    suspend fun updateTotals(id: Long, totalVolumeKg: Double, powerEarned: Int)

    @Query("SELECT COALESCE(SUM(power_earned), 0) FROM sessions")
    fun getTotalPowerEarned(): Flow<Int>

    @Query("SELECT date_ms AS dateMs, power_earned AS power FROM sessions ORDER BY date_ms")
    fun getWorkoutPowers(): Flow<List<WorkoutPower>>

    @Query(
        """
        SELECT (SELECT COUNT(*) FROM sessions) AS workouts,
               (SELECT COUNT(*) FROM set_logs) AS sets,
               (SELECT COUNT(*) FROM templates WHERE id NOT IN (SELECT template_id FROM program_days)) AS templates,
               (SELECT COUNT(*) FROM programs) AS programs,
               (SELECT COUNT(*) FROM body_weight_logs) AS bodyWeights,
               (SELECT COUNT(*) FROM video_analyses) AS analyses,
               (SELECT COALESCE(SUM(power_earned), 0) FROM sessions) AS powerLevel
        """
    )
    fun getPhoneContent(): Flow<PhoneContent>
}

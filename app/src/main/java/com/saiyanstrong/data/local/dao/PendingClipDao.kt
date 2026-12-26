package com.saiyanstrong.data.local.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.saiyanstrong.data.local.entity.PendingClipEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PendingClipDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(clip: PendingClipEntity)

    @Query("SELECT * FROM pending_clips ORDER BY filmed_ms")
    fun getAll(): Flow<List<PendingClipEntity>>

    @Query("SELECT * FROM pending_clips WHERE file_name = :fileName")
    suspend fun get(fileName: String): PendingClipEntity?

    @Query("UPDATE pending_clips SET trim_start_ms = :startMs, trim_end_ms = :endMs WHERE file_name = :fileName")
    suspend fun updateTrim(fileName: String, startMs: Long, endMs: Long)

    @Query("UPDATE pending_clips SET ask_ms = :askMs WHERE file_name IN (:fileNames)")
    suspend fun updateAsk(fileNames: List<String>, askMs: Long)

    @Query("UPDATE pending_clips SET set_log_id = :setLogId WHERE id = :id")
    suspend fun linkToSet(id: Long, setLogId: Long)

    @Query("UPDATE pending_clips SET exercise_id = :exerciseId WHERE set_log_id = :setLogId")
    suspend fun changeExerciseOfSet(setLogId: Long, exerciseId: Int)

    @Query("DELETE FROM pending_clips WHERE file_name = :fileName")
    suspend fun delete(fileName: String)

    /** The sets a clip without a set can belong to. */
    @Query(
        "SELECT s.id AS id, e.exercise_id AS exercise_id, s.timestamp_ms AS timestamp_ms FROM set_logs s " +
            "JOIN exercise_logs e ON e.id = s.exercise_log_id WHERE s.timestamp_ms IN (SELECT set_ms FROM pending_clips WHERE set_log_id IS NULL)"
    )
    suspend fun getSetsAtClipTimes(): List<ClipSetRow>

    /** An analysis gets the time its clip was filmed. [inWorkout] = those of the running workout; they have no set yet. */
    @Query("SELECT EXISTS(SELECT 1 FROM video_analyses WHERE created_at_ms = :filmedMs AND (set_log_id IS NOT NULL OR id IN (:inWorkout)))")
    suspend fun isAnalysed(filmedMs: Long, inWorkout: List<Long>): Boolean
}

data class ClipSetRow(
    val id: Long, @ColumnInfo(name = "exercise_id") val exerciseId: Int, @ColumnInfo(name = "timestamp_ms") val timestampMs: Long
)

package com.saiyanstrong.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.saiyanstrong.data.local.entity.ProgramDayEntity
import com.saiyanstrong.data.local.entity.ProgramEntity
import com.saiyanstrong.data.local.entity.ProgramRunEntity
import com.saiyanstrong.data.local.entity.ProgramRunLoadEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProgramDao {
    @Query("SELECT * FROM programs ORDER BY created_ms DESC")
    fun getPrograms(): Flow<List<ProgramEntity>>

    @Query("SELECT * FROM program_days ORDER BY week, day")
    fun getDays(): Flow<List<ProgramDayEntity>>

    @Query("SELECT * FROM program_days WHERE program_id = :programId ORDER BY week, day")
    suspend fun getDaysOf(programId: Long): List<ProgramDayEntity>

    @Query("SELECT * FROM program_runs")
    fun getRuns(): Flow<List<ProgramRunEntity>>

    @Query("SELECT * FROM program_runs WHERE finished_ms IS NULL ORDER BY started_ms DESC LIMIT 1")
    fun getActiveRun(): Flow<ProgramRunEntity?>

    @Query("SELECT * FROM program_run_loads")
    fun getRunLoads(): Flow<List<ProgramRunLoadEntity>>

    @Insert
    suspend fun insert(program: ProgramEntity): Long

    @Insert
    suspend fun insertDay(day: ProgramDayEntity): Long

    @Insert
    suspend fun insertRun(run: ProgramRunEntity): Long

    @Query("UPDATE programs SET name = :name, weeks = :weeks, days_per_week = :daysPerWeek WHERE id = :programId")
    suspend fun update(programId: Long, name: String, weeks: Int, daysPerWeek: Int)

    @Query("UPDATE program_runs SET current_week = :week, current_day = :day WHERE id = :runId")
    suspend fun updatePosition(runId: Long, week: Int, day: Int)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun setRunLoad(load: ProgramRunLoadEntity)

    @Query("UPDATE program_runs SET finished_ms = :finishedMs WHERE id = :runId")
    suspend fun finishRun(runId: Long, finishedMs: Long)

    @Query("DELETE FROM program_runs WHERE finished_ms IS NULL")
    suspend fun deleteActiveRuns()

    @Query("DELETE FROM programs WHERE id = :programId")
    suspend fun deleteById(programId: Long)

    // Backup and restore. Days, runs and loads go with their program.
    @Query("DELETE FROM programs")
    suspend fun deleteAll()

    @Insert
    suspend fun insertAll(programs: List<ProgramEntity>)

    @Insert
    suspend fun insertDays(days: List<ProgramDayEntity>)

    @Insert
    suspend fun insertRuns(runs: List<ProgramRunEntity>)

    @Insert
    suspend fun insertRunLoads(loads: List<ProgramRunLoadEntity>)
}

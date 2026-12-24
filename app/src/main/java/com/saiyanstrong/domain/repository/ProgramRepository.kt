package com.saiyanstrong.domain.repository

import com.saiyanstrong.domain.model.ActiveProgram
import com.saiyanstrong.domain.model.BuiltInProgram
import com.saiyanstrong.domain.model.FinishedRun
import com.saiyanstrong.domain.model.PlannedDay
import com.saiyanstrong.domain.model.Program
import com.saiyanstrong.domain.model.ProgramPosition
import com.saiyanstrong.domain.model.WeekChange
import kotlinx.coroutines.flow.Flow

interface ProgramRepository {
    fun getPrograms(): Flow<List<Program>>
    /** null = no program is running. */
    fun getActiveProgram(): Flow<ActiveProgram?>
    /** The program finished last; null while one is running. */
    fun getLastFinishedRun(): Flow<FinishedRun?>
    /** Program day id → its place, for the label in History. */
    fun getDayPositions(): Flow<Map<Long, ProgramPosition>>
    /** Creates the program with empty days. */
    suspend fun createProgram(name: String, weeks: Int, daysPerWeek: Int): Long
    /** Saves [days] as the user's own copy of a library program. */
    suspend fun createFromBuiltIn(builtIn: BuiltInProgram, days: List<PlannedDay>): Long
    /** A shorter program loses the days that no longer fit; a running one stays inside it. */
    suspend fun updateProgram(programId: Long, name: String, weeks: Int, daysPerWeek: Int)
    /** Replaces the days of the week after [week]. */
    suspend fun copyToNextWeek(programId: Long, week: Int, change: WeekChange)
    /** Its days go too; logged workouts stay. */
    suspend fun deleteProgram(programId: Long)
    /** Starts at week 1, day 1; a program that was running is stopped. */
    suspend fun startProgram(programId: Long)
    suspend fun stopProgram()
    /** [position] null = the program is finished. */
    suspend fun moveRun(runId: Long, position: ProgramPosition?)
    /** [addedKg] = all the extra kg of this run for the exercise. */
    suspend fun setAddedKg(runId: Long, exerciseId: Int, addedKg: Double)
}

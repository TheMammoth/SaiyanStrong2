package com.zudon.app.domain.repository

import com.zudon.app.domain.model.LoggedSet
import com.zudon.app.domain.model.SetType
import com.zudon.app.domain.model.ExerciseSetHistory
import com.zudon.app.domain.model.PhoneContent
import com.zudon.app.domain.model.SetLog
import com.zudon.app.domain.model.WorkoutPower
import com.zudon.app.domain.model.WorkoutSession
import kotlinx.coroutines.flow.Flow

interface SessionRepository {
    fun getAllSessions(): Flow<List<WorkoutSession>>
    fun getSessionById(sessionId: Long): Flow<WorkoutSession?>
    /** The workout that started exactly at [dateMs], or null. */
    suspend fun getSessionIdByDate(dateMs: Long): Long?
    fun getTotalPowerEarned(): Flow<Int>
    /** Date and power of every workout, the oldest first. */
    fun getWorkoutPowers(): Flow<List<WorkoutPower>>
    fun getPhoneContent(): Flow<PhoneContent>
    suspend fun saveSession(session: WorkoutSession): Long
    suspend fun deleteSession(sessionId: Long)
    suspend fun updateTitle(sessionId: Long, title: String)
    suspend fun updateTimes(sessionId: Long, dateMs: Long, durationMs: Long)
    suspend fun updateNameAndNote(sessionId: Long, title: String, notes: String)
    suspend fun updateSet(sessionId: Long, setLogId: Long, weightKg: Double, reps: Int, isFailure: Boolean)
    suspend fun deleteSet(sessionId: Long, setLogId: Long)
    /** The RPE logged on [setLogId], or null when none was logged / the set doesn't exist. */
    suspend fun getSetRpe(setLogId: Long): Float?
    suspend fun getLastSetsForExercise(exerciseId: Int): List<SetLog>
    fun getExerciseHistory(exerciseId: Int): Flow<List<ExerciseSetHistory>>
    /** The set with its session and exercise, or null when it doesn't exist. */
    suspend fun getLoggedSet(setLogId: Long): LoggedSet?
    suspend fun updateSetType(setLogId: Long, setType: SetType)
    /** Tags a set with a lift style (null = none). */
    suspend fun updateSetStyle(sessionId: Long, setLogId: Long, styleId: Long?)
    /** Moves the sets (id → its new style), with their videos, to [exerciseId] in the same workout. */
    suspend fun moveSets(sessionId: Long, styleIds: Map<Long, Long?>, exerciseId: Int)
    /** Sets [setLogId]'s reps (volume and the session's totals follow). */
    suspend fun updateSetReps(setLogId: Long, reps: Int)
}

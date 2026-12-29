package com.zudon.app.data.repository

import com.zudon.app.data.local.dao.BarPathMetricsDao
import com.zudon.app.data.local.dao.VideoAnalysisDao
import com.zudon.app.domain.model.LoggedSet
import com.zudon.app.domain.model.SetType
import androidx.room.withTransaction
import com.zudon.app.data.local.AppDatabase
import com.zudon.app.data.local.dao.ExerciseDao
import com.zudon.app.data.local.dao.ExerciseLogDao
import com.zudon.app.data.local.dao.PendingClipDao
import com.zudon.app.data.local.dao.SessionDao
import com.zudon.app.data.local.dao.findSetsAgain
import com.zudon.app.data.local.dao.SetLogDao
import com.zudon.app.data.local.entity.ExerciseLogEntity
import com.zudon.app.data.local.entity.SessionEntity
import com.zudon.app.data.mapper.toDomain
import com.zudon.app.data.mapper.toEntity
import com.zudon.app.domain.model.ExerciseLog
import com.zudon.app.domain.model.ExerciseSetHistory
import com.zudon.app.domain.model.PhoneContent
import com.zudon.app.domain.model.SetLog
import com.zudon.app.domain.model.WorkoutPower
import com.zudon.app.domain.model.WorkoutSession
import com.zudon.app.domain.repository.SessionRepository
import com.zudon.app.domain.usecase.CalculatePowerLevelUseCase
import com.zudon.app.domain.util.ExerciseMove
import com.zudon.app.domain.util.LoggedExercise
import com.zudon.app.domain.util.SetPlace
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SessionRepositoryImpl @Inject constructor(
    private val appDatabase: AppDatabase,
    private val sessionDao: SessionDao,
    private val exerciseLogDao: ExerciseLogDao,
    private val setLogDao: SetLogDao,
    private val exerciseDao: ExerciseDao,
    private val videoAnalysisDao: VideoAnalysisDao,
    private val barPathMetricsDao: BarPathMetricsDao,
    private val pendingClipDao: PendingClipDao,
    private val calculatePowerLevelUseCase: CalculatePowerLevelUseCase
) : SessionRepository {

    override fun getAllSessions(): Flow<List<WorkoutSession>> =
        sessionDao.getAll().map { sessions -> sessions.map { it.toDomainWithDetails() } }

    override fun getSessionById(sessionId: Long): Flow<WorkoutSession?> =
        sessionDao.getById(sessionId).map { it?.toDomainWithDetails() }

    override suspend fun getSessionIdByDate(dateMs: Long): Long? = sessionDao.getIdByDate(dateMs)

    override fun getTotalPowerEarned(): Flow<Int> = sessionDao.getTotalPowerEarned()

    override fun getWorkoutPowers(): Flow<List<WorkoutPower>> = sessionDao.getWorkoutPowers()

    override fun getPhoneContent(): Flow<PhoneContent> = sessionDao.getPhoneContent()

    override suspend fun saveSession(session: WorkoutSession): Long =
        appDatabase.withTransaction {
            val sessionId = sessionDao.insert(session.toEntity())
            session.exerciseLogs.forEach { exerciseLog ->
                val exerciseLogId = exerciseLogDao.insert(exerciseLog.toEntity(sessionId))
                exerciseLog.sets.forEach { setLog ->
                    val setLogId = setLogDao.insert(setLog.toEntity(exerciseLogId))
                    // A video analysis recorded during the workout now gets its set.
                    setLog.analysisId?.let { analysisId ->
                        videoAnalysisDao.deleteForSetLog(setLogId)
                        videoAnalysisDao.linkToSet(analysisId, setLogId)
                        barPathMetricsDao.linkToSet(analysisId, setLogId)
                    }
                    // One that isn't analysed yet goes from the workout's file to the database, together with its set.
                    setLog.clip?.let { pendingClipDao.insert(it.toEntity(setLogId, exerciseLog.exercise.id, setLog.timestampMs)) }
                }
            }
            pendingClipDao.findSetsAgain()
            sessionId
        }

    override suspend fun deleteSession(sessionId: Long) =
        appDatabase.withTransaction {
            setLogDao.deleteForSession(sessionId)
            exerciseLogDao.deleteForSession(sessionId)
            sessionDao.deleteById(sessionId)
        }

    override suspend fun updateTitle(sessionId: Long, title: String) =
        sessionDao.updateTitle(sessionId, title)

    override suspend fun updateTimes(sessionId: Long, dateMs: Long, durationMs: Long) =
        sessionDao.updateTimes(sessionId, dateMs, durationMs)

    override suspend fun updateNameAndNote(sessionId: Long, title: String, notes: String) =
        sessionDao.updateNameAndNote(sessionId, title, notes)

    override suspend fun updateSet(sessionId: Long, setLogId: Long, weightKg: Double, reps: Int, isFailure: Boolean) =
        appDatabase.withTransaction {
            setLogDao.update(setLogId, weightKg, reps, isFailure, weightKg * reps)
            recomputeSessionTotals(sessionId)
        }

    override suspend fun deleteSet(sessionId: Long, setLogId: Long) =
        appDatabase.withTransaction {
            setLogDao.deleteById(setLogId)
            recomputeSessionTotals(sessionId)
        }

    private suspend fun recomputeSessionTotals(sessionId: Long) {
        val allSets = exerciseLogDao.getForSession(sessionId).first()
            .flatMap { setLogDao.getForExerciseLog(it.id).first() }
            .map { it.toDomain() }
        val totalVolumeKg = allSets.sumOf { it.volumeKg }
        val powerEarned = calculatePowerLevelUseCase.sessionPowerGained(allSets)
        sessionDao.updateTotals(sessionId, totalVolumeKg, powerEarned)
    }

    override suspend fun getSetRpe(setLogId: Long): Float? = setLogDao.getRpe(setLogId)

    override suspend fun getLoggedSet(setLogId: Long): LoggedSet? {
        val set = setLogDao.getById(setLogId) ?: return null
        val context = setLogDao.getSetContext(setLogId) ?: return null
        val siblings = setLogDao.getSiblings(setLogId).map { it.toDomain() }
        val index = siblings.indexOfFirst { it.id == setLogId }
        if (index < 0) return null // deleted just now
        return LoggedSet(context.sessionId, context.exerciseId, set.toDomain(), SetPlace(siblings.map { it.setType }, index))
    }

    override suspend fun updateSetType(setLogId: Long, setType: SetType) =
        setLogDao.updateSetType(setLogId, setType.name)

    override suspend fun updateSetStyle(sessionId: Long, setLogId: Long, styleId: Long?) =
        appDatabase.withTransaction {
            setLogDao.updateStyle(setLogId, styleId)
            refreshSessionFlows(sessionId)
        }

    /** Session flows only watch the sessions table: write the title back so the open screen refreshes. */
    private suspend fun refreshSessionFlows(sessionId: Long) {
        sessionDao.getById(sessionId).first()?.let { sessionDao.updateTitle(sessionId, it.title) }
    }

    override suspend fun moveSets(sessionId: Long, styleIds: Map<Long, Long?>, exerciseId: Int) = appDatabase.withTransaction {
        val before = exerciseLogDao.getForSession(sessionId).first().map { log ->
            LoggedExercise(log.id, log.exerciseId, log.supersetGroup, setLogDao.getForExerciseLog(log.id).first().map { it.id })
        }
        val after = ExerciseMove.move(before, styleIds.keys, exerciseId)
        after.forEachIndexed { index, exercise ->
            val entity = ExerciseLogEntity(exercise.id, sessionId, exercise.exerciseId, index, exercise.supersetGroup)
            val logId = if (exercise.id == 0L) exerciseLogDao.insert(entity) else exercise.id.also { exerciseLogDao.update(entity) }
            val hasNewSets = before.none { it.id == exercise.id && it.setIds == exercise.setIds }
            if (hasNewSets) exercise.setIds.forEachIndexed { place, setId -> setLogDao.place(setId, logId, place + 1) }
        }
        // Only now: deleting an exercise deletes the sets it still has.
        (before.map { it.id } - after.map { it.id }.toSet()).forEach { exerciseLogDao.deleteById(it) }
        styleIds.forEach { (setId, styleId) ->
            setLogDao.updateStyle(setId, styleId)
            videoAnalysisDao.changeExerciseOfSet(setId, exerciseId)
            barPathMetricsDao.changeExerciseOfSet(setId, exerciseId)
            pendingClipDao.changeExerciseOfSet(setId, exerciseId)
        }
        refreshSessionFlows(sessionId)
    }

    override suspend fun updateSetReps(setLogId: Long, reps: Int) {
        val logged = getLoggedSet(setLogId) ?: return
        updateSet(logged.sessionId, setLogId, logged.set.weightKg, reps, logged.set.isFailure)
    }

    override suspend fun getLastSetsForExercise(exerciseId: Int): List<SetLog> {
        val logId = exerciseLogDao.getMostRecentExerciseLogId(exerciseId) ?: return emptyList()
        return setLogDao.getForExerciseLog(logId).first().map { it.toDomain() }
    }

    override fun getExerciseHistory(exerciseId: Int): Flow<List<ExerciseSetHistory>> =
        setLogDao.getHistoryForExercise(exerciseId).map { sets ->
            sets.map {
                ExerciseSetHistory(
                    setLogId = it.id,
                    dateMs = it.dateMs,
                    sessionId = it.sessionId,
                    weightKg = it.weightKg,
                    reps = it.reps,
                    isFailure = it.isFailure,
                    styleId = it.styleId,
                    setType = SetType.fromName(it.setType)
                )
            }
        }

    private suspend fun SessionEntity.toDomainWithDetails(): WorkoutSession {
        val exerciseLogEntities = exerciseLogDao.getForSession(id).first()
        val exerciseLogs = exerciseLogEntities.map { logEntity ->
            val exercise = exerciseDao.getById(logEntity.exerciseId).first()
                ?: error("Exercise ${logEntity.exerciseId} not found for log ${logEntity.id}")
            val sets = setLogDao.getForExerciseLog(logEntity.id).first().map { it.toDomain() }
            ExerciseLog(
                id = logEntity.id,
                exercise = exercise.toDomain(),
                sets = sets,
                orderIndex = logEntity.orderIndex,
                supersetGroup = logEntity.supersetGroup
            )
        }
        return toDomain(exerciseLogs)
    }
}

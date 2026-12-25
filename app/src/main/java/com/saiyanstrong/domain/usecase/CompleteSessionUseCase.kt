package com.saiyanstrong.domain.usecase

import com.saiyanstrong.domain.model.ExerciseLog
import com.saiyanstrong.domain.model.WorkoutSession
import com.saiyanstrong.domain.repository.BackupRepository
import com.saiyanstrong.domain.repository.SessionRepository
import com.saiyanstrong.domain.repository.TransactionRunner
import com.saiyanstrong.domain.repository.UserRepository
import javax.inject.Inject

class CompleteSessionUseCase @Inject constructor(
    private val sessionRepository: SessionRepository,
    private val userRepository: UserRepository,
    private val calculatePowerLevelUseCase: CalculatePowerLevelUseCase,
    private val progressLoadsUseCase: ProgressLoadsUseCase,
    private val moveProgramUseCase: MoveProgramUseCase,
    private val backupRepository: BackupRepository,
    private val transactionRunner: TransactionRunner
) {
    suspend fun execute(
        dateMs: Long,
        durationMs: Long,
        exerciseLogs: List<ExerciseLog>,
        notes: String = "",
        title: String = "",
        /** The program day this workout was started from. */
        programDayId: Long? = null,
        /** The template it was started from, also for a program day. */
        templateId: Long? = null
    ): WorkoutSession {
        val totalVolumeKg = exerciseLogs.sumOf { log -> log.sets.sumOf { it.volumeKg } }
        val powerEarned = exerciseLogs.sumOf { log ->
            calculatePowerLevelUseCase.sessionPowerGained(log.sets)
        }
        val session = WorkoutSession(
            dateMs = dateMs,
            durationMs = durationMs,
            exerciseLogs = exerciseLogs,
            totalVolumeKg = totalVolumeKg,
            powerEarned = powerEarned,
            notes = notes,
            title = title,
            programDayId = programDayId
        )
        // All or nothing: a workout that is in the database has also moved its program on.
        val sessionId = transactionRunner.run {
            val id = sessionRepository.saveSession(session)
            if (templateId != null) progressLoadsUseCase.onWorkoutFinished(templateId, programDayId, exerciseLogs)
            if (programDayId != null) moveProgramUseCase.onDayFinished(programDayId)
            id
        }
        userRepository.addPowerEarned(powerEarned)
        backupRepository.scheduleAutoBackup()
        return session.copy(id = sessionId)
    }
}

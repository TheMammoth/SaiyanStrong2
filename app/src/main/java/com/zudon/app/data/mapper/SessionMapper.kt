package com.zudon.app.data.mapper

import com.zudon.app.data.local.entity.ExerciseLogEntity
import com.zudon.app.data.local.entity.SessionEntity
import com.zudon.app.domain.model.ExerciseLog
import com.zudon.app.domain.model.WorkoutSession

fun WorkoutSession.toEntity(): SessionEntity = SessionEntity(
    id = id,
    dateMs = dateMs,
    durationMs = durationMs,
    totalVolumeKg = totalVolumeKg,
    powerEarned = powerEarned,
    notes = notes,
    title = title,
    programDayId = programDayId
)

fun SessionEntity.toDomain(exerciseLogs: List<ExerciseLog>): WorkoutSession = WorkoutSession(
    id = id,
    dateMs = dateMs,
    durationMs = durationMs,
    exerciseLogs = exerciseLogs,
    totalVolumeKg = totalVolumeKg,
    powerEarned = powerEarned,
    notes = notes,
    title = title,
    programDayId = programDayId
)

fun ExerciseLog.toEntity(sessionId: Long): ExerciseLogEntity = ExerciseLogEntity(
    id = id,
    sessionId = sessionId,
    exerciseId = exercise.id,
    orderIndex = orderIndex,
    supersetGroup = supersetGroup
)

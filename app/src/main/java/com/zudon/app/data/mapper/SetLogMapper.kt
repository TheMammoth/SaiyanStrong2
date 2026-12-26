package com.zudon.app.data.mapper

import com.zudon.app.data.local.entity.SetLogEntity
import com.zudon.app.domain.model.SetLog
import com.zudon.app.domain.model.SetType

fun SetLogEntity.toDomain(): SetLog = SetLog(
    id = id,
    setNumber = setNumber,
    weightKg = weightKg,
    reps = reps,
    rpe = rpe,
    isFailure = isFailure,
    volumeKg = volumeKg,
    timestampMs = timestampMs,
    setType = SetType.fromName(setType),
    styleId = styleId
)

fun SetLog.toEntity(exerciseLogId: Long): SetLogEntity = SetLogEntity(
    id = id,
    exerciseLogId = exerciseLogId,
    setNumber = setNumber,
    weightKg = weightKg,
    reps = reps,
    rpe = rpe,
    isFailure = isFailure,
    volumeKg = volumeKg,
    timestampMs = timestampMs,
    setType = setType.name,
    styleId = styleId
)

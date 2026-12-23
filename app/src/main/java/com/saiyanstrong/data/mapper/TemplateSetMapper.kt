package com.saiyanstrong.data.mapper

import com.saiyanstrong.data.local.entity.TemplateSetEntity
import com.saiyanstrong.domain.model.TargetLoad
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.model.TemplateSet

fun TemplateSetEntity.toDomain(): TemplateSet = TemplateSet(
    setType = SetType.fromName(setType), repsMin = repsMin, repsMax = repsMax, isAmrap = isAmrap,
    loadMode = TargetLoad.entries.firstOrNull { it.name == loadMode } ?: TargetLoad.NONE, targetKg = targetKg, targetPercent = targetPercent,
    targetRpe = targetRpe, restSec = restSec
)

fun TemplateSet.toEntity(templateExerciseId: Long, setNumber: Int): TemplateSetEntity = TemplateSetEntity(
    templateExerciseId = templateExerciseId, setNumber = setNumber, setType = setType.name, repsMin = repsMin,
    repsMax = repsMax, isAmrap = isAmrap, loadMode = loadMode.name, targetKg = targetKg,
    targetPercent = targetPercent, targetRpe = targetRpe, restSec = restSec
)

package com.zudon.app.data.mapper

import com.zudon.app.data.local.entity.ExerciseEntity
import com.zudon.app.domain.model.Exercise
import com.zudon.app.domain.model.ExerciseCategory
import com.zudon.app.domain.model.MuscleGroup

fun ExerciseEntity.toDomain(): Exercise = Exercise(
    id = id,
    name = name,
    category = ExerciseCategory.valueOf(category),
    primaryMuscles = primaryMuscles.toMuscleGroupList(),
    secondaryMuscles = secondaryMuscles.toMuscleGroupList(),
    lottieAsset = lottieAsset,
    svgAssetName = svgAssetName,
    restTimerSec = restTimerSec,
    fixedMaxKg = fixedMaxKg
)

private fun String.toMuscleGroupList(): List<MuscleGroup> =
    if (isBlank()) emptyList() else split(",").map { MuscleGroup.valueOf(it.trim()) }

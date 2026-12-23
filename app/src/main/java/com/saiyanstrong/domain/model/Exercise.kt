package com.saiyanstrong.domain.model

enum class ExerciseCategory { SQUAT, HINGE, PUSH, PULL }

data class Exercise(
    val id: Int,
    val name: String,
    val category: ExerciseCategory,
    val primaryMuscles: List<MuscleGroup>,
    val secondaryMuscles: List<MuscleGroup>,
    val lottieAsset: String,
    val svgAssetName: String,
    val restTimerSec: Int? = null,
    /** The max that % targets use, typed by the user; null = automatic. */
    val fixedMaxKg: Double? = null
)

/** The smallest weight change that makes sense: 2 kg for dumbbells and kettlebells, else 2.5 kg. */
val Exercise.weightStepKg: Double
    get() = if (name.contains("Dumbbell", true) || name.contains("Kettlebell", true)) 2.0 else 2.5

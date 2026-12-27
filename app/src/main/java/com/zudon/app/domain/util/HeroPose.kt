package com.zudon.app.domain.util

import com.zudon.app.domain.model.Exercise
import com.zudon.app.domain.model.ExerciseCategory
import com.zudon.app.domain.model.MuscleGroup

/** The pictures without an exercise. [exerciseId] = whose drawing it takes; null = the plate. PRESS is for general use. */
enum class HeroPose(val exerciseId: Int?) { SQUAT(1), BENCH(3), DEADLIFT(2), OVERHEAD_PRESS(4), PRESS(4), PLATE(null) }

/** The picture of an exercise: its own drawing, or [pose] if it has none. [exerciseId] null = always the pose. */
data class LiftArt(val exerciseId: Int?, val pose: HeroPose)

fun artFor(exercise: Exercise) = LiftArt(exercise.id, poseFor(exercise))

/** The drawing for an exercise without its own. A new or own exercise always gets one: the plate if nothing fits. */
fun poseFor(exercise: Exercise): HeroPose = when (exercise.category) {
    ExerciseCategory.SQUAT -> HeroPose.SQUAT
    ExerciseCategory.HINGE -> HeroPose.DEADLIFT
    ExerciseCategory.PUSH -> when (exercise.primaryMuscles.firstOrNull()) {
        MuscleGroup.PECTORALIS_MAJOR -> HeroPose.BENCH
        MuscleGroup.DELTOIDS -> HeroPose.OVERHEAD_PRESS
        else -> HeroPose.PLATE
    }
    ExerciseCategory.PULL -> HeroPose.PLATE
}

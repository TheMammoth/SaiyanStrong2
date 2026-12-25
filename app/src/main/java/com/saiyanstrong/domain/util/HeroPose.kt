package com.saiyanstrong.domain.util

import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.ExerciseCategory
import com.saiyanstrong.domain.model.MuscleGroup

/** The drawings the app has. PRESS (bar locked out) is for Home and general use. */
enum class HeroPose { SQUAT, BENCH, DEADLIFT, OVERHEAD_PRESS, PRESS, PLATE }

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

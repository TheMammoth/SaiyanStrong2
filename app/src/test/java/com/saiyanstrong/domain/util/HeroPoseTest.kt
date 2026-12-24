package com.saiyanstrong.domain.util

import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.ExerciseCategory
import com.saiyanstrong.domain.model.MuscleGroup
import org.junit.Assert.assertEquals
import org.junit.Test

class HeroPoseTest {
    private fun pose(category: ExerciseCategory, vararg muscles: MuscleGroup) = poseFor(
        Exercise(
            id = 1, name = "Test", category = category, primaryMuscles = muscles.toList(),
            secondaryMuscles = emptyList(), lottieAsset = "", svgAssetName = ""
        )
    )

    @Test
    fun `squats and hinges have their own drawing`() {
        assertEquals(HeroPose.SQUAT, pose(ExerciseCategory.SQUAT, MuscleGroup.QUADRICEPS))
        assertEquals(HeroPose.DEADLIFT, pose(ExerciseCategory.HINGE, MuscleGroup.HAMSTRINGS))
    }

    @Test
    fun `the first muscle of a push decides`() {
        assertEquals(HeroPose.BENCH, pose(ExerciseCategory.PUSH, MuscleGroup.PECTORALIS_MAJOR, MuscleGroup.DELTOIDS))
        assertEquals(HeroPose.OVERHEAD_PRESS, pose(ExerciseCategory.PUSH, MuscleGroup.DELTOIDS, MuscleGroup.PECTORALIS_MAJOR))
        assertEquals(HeroPose.PLATE, pose(ExerciseCategory.PUSH, MuscleGroup.TRICEPS))
    }

    @Test
    fun `everything else gets the plate`() {
        assertEquals(HeroPose.PLATE, pose(ExerciseCategory.PULL, MuscleGroup.LATISSIMUS_DORSI))
        assertEquals(HeroPose.PLATE, pose(ExerciseCategory.PUSH))
    }
}

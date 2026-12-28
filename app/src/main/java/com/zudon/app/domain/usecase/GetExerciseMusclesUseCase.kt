package com.zudon.app.domain.usecase

import com.zudon.app.domain.model.Muscle
import com.zudon.app.domain.model.MuscleMap
import com.zudon.app.domain.repository.ExerciseDrawingRepository
import com.zudon.app.domain.repository.MechanicsRepository
import javax.inject.Inject

/** The muscles of an exercise in the order of the file; both lists are empty without mechanics. [map] null = it can't be read. */
data class UsedMuscles(val main: List<Muscle>, val helpers: List<Muscle>, val map: MuscleMap?)

class GetExerciseMusclesUseCase @Inject constructor(
    private val mechanicsRepository: MechanicsRepository, private val exerciseDrawingRepository: ExerciseDrawingRepository
) {
    suspend fun execute(exerciseId: Int): UsedMuscles {
        val muscles = mechanicsRepository.get(exerciseId)?.muscles.orEmpty()
        val (main, helpers) = muscles.keys.partition { muscles.getValue(it) >= 1.0 }
        return UsedMuscles(main, helpers, if (muscles.isEmpty()) null else exerciseDrawingRepository.getMuscleMap())
    }
}

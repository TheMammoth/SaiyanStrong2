package com.saiyanstrong.domain.usecase

import com.saiyanstrong.domain.model.ExerciseRom
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/** The range of motion used for an exercise (or one of its styles) right now. Null for holds and carries. */
class GetExerciseRomUseCase @Inject constructor(
    private val getRomBookUseCase: GetRomBookUseCase
) {
    fun execute(exerciseId: Int, styleId: Long? = null): Flow<ExerciseRom?> =
        getRomBookUseCase.execute().map { it.romFor(exerciseId, styleId) }
}

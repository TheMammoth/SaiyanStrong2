package com.saiyanstrong.domain.usecase

import com.saiyanstrong.domain.model.ExerciseRom
import com.saiyanstrong.domain.model.MechanicsType
import com.saiyanstrong.domain.repository.BodyProfileRepository
import com.saiyanstrong.domain.repository.ExerciseRomRepository
import com.saiyanstrong.domain.repository.MechanicsRepository
import com.saiyanstrong.domain.util.WorkCalculator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import javax.inject.Inject

/**
 * The range of motion used for an exercise right now (Video → Tape → Body → Default). Live, never
 * stored: a new measurement applies to the exercise's whole history. Null for holds and carries.
 */
class GetExerciseRomUseCase @Inject constructor(
    private val mechanicsRepository: MechanicsRepository,
    private val exerciseRomRepository: ExerciseRomRepository,
    private val bodyProfileRepository: BodyProfileRepository
) {
    fun execute(exerciseId: Int): Flow<ExerciseRom?> = flow {
        val mechanics = mechanicsRepository.get(exerciseId)
        if (mechanics == null || mechanics.type != MechanicsType.DYNAMIC) {
            emit(null)
            return@flow
        }
        emitAll(
            combine(
                exerciseRomRepository.getVideoRomsCm(exerciseId, WorkCalculator.VIDEO_ROM_SAMPLES),
                exerciseRomRepository.getTapeRom(exerciseId),
                bodyProfileRepository.getLatest()
            ) { videoRoms, tape, profile ->
                ExerciseRom(
                    mechanics = mechanics,
                    result = WorkCalculator.resolveRom(mechanics, profile, tape?.romCm, videoRoms),
                    tape = tape,
                    videoCount = videoRoms.size
                )
            }
        )
    }
}

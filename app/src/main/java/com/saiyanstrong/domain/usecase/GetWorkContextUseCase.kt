package com.saiyanstrong.domain.usecase

import com.saiyanstrong.domain.repository.BodyProfileRepository
import com.saiyanstrong.domain.repository.ExerciseRomRepository
import com.saiyanstrong.domain.repository.MechanicsRepository
import com.saiyanstrong.domain.repository.UserRepository
import com.saiyanstrong.domain.util.WorkCalculator
import com.saiyanstrong.domain.util.WorkContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import javax.inject.Inject

/** What every kJ number is calculated from, for all exercises at once. Live: a new ROM, body measurement
 * or bodyweight updates past sets too. */
class GetWorkContextUseCase @Inject constructor(
    private val mechanicsRepository: MechanicsRepository,
    private val exerciseRomRepository: ExerciseRomRepository,
    private val bodyProfileRepository: BodyProfileRepository,
    private val userRepository: UserRepository
) {
    fun execute(): Flow<WorkContext> = flow {
        val mechanics = mechanicsRepository.getAll()
        emitAll(
            combine(
                exerciseRomRepository.getAllVideoRomsCm(),
                exerciseRomRepository.getAllTapeRomsCm(),
                bodyProfileRepository.getLatest(),
                userRepository.getBodyWeightLogs()
            ) { video, tape, profile, bodyweights ->
                val roms = mechanics.values.mapNotNull { m ->
                    WorkCalculator.resolveRom(m, profile, tape[m.id], video[m.id].orEmpty())?.let { m.id to it }
                }.toMap()
                WorkContext(mechanics, roms, bodyweights)
            }
        )
    }
}

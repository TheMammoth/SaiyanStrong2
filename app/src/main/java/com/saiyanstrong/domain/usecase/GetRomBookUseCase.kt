package com.saiyanstrong.domain.usecase

import com.saiyanstrong.domain.repository.BodyProfileRepository
import com.saiyanstrong.domain.repository.ExerciseRomRepository
import com.saiyanstrong.domain.repository.LiftStyleRepository
import com.saiyanstrong.domain.repository.MechanicsRepository
import com.saiyanstrong.domain.util.RomBook
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import javax.inject.Inject

/** All ranges of motion. Live, never stored: a new measurement applies to past sets too. */
class GetRomBookUseCase @Inject constructor(
    private val mechanicsRepository: MechanicsRepository,
    private val exerciseRomRepository: ExerciseRomRepository,
    private val bodyProfileRepository: BodyProfileRepository,
    private val liftStyleRepository: LiftStyleRepository
) {
    fun execute(): Flow<RomBook> = flow {
        val mechanics = mechanicsRepository.getAll()
        emitAll(
            combine(
                exerciseRomRepository.getTapeRoms(),
                exerciseRomRepository.getVideoRoms(),
                bodyProfileRepository.getLatest(),
                liftStyleRepository.getAll()
            ) { tapes, videos, profile, styles -> RomBook(mechanics, profile, tapes, videos, styles) }
        )
    }
}

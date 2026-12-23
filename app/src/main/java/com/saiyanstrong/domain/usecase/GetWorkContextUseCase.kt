package com.saiyanstrong.domain.usecase

import com.saiyanstrong.domain.repository.UserRepository
import com.saiyanstrong.domain.util.WorkContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

/** What every kJ number is calculated from, for all exercises at once. Live: a new ROM, body measurement
 * or bodyweight updates past sets too. */
class GetWorkContextUseCase @Inject constructor(
    private val getRomBookUseCase: GetRomBookUseCase,
    private val userRepository: UserRepository
) {
    fun execute(): Flow<WorkContext> =
        combine(getRomBookUseCase.execute(), userRepository.getBodyWeightLogs()) { book, bodyweights ->
            WorkContext(
                mechanics = book.mechanics,
                roms = book.mechanics.keys.mapNotNull { id -> book.romFor(id)?.result?.let { id to it } }.toMap(),
                bodyweights = bodyweights,
                styleRoms = book.styles.values.flatten()
                    .mapNotNull { s -> book.romFor(s.exerciseId, s.id)?.result?.let { s.id to it } }.toMap()
            )
        }
}

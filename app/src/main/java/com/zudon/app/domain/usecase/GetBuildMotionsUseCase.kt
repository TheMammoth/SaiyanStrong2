package com.zudon.app.domain.usecase

import com.zudon.app.domain.model.Archetype
import com.zudon.app.domain.model.LiftType
import com.zudon.app.domain.repository.BodyProfileRepository
import com.zudon.app.domain.repository.UserRepository
import com.zudon.app.domain.util.BodyMotion
import com.zudon.app.domain.util.BuildLengths
import com.zudon.app.domain.util.buildMotion
import com.zudon.app.domain.util.isDrawnFromTheSide
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/**
 * The body types doing a squat or a deadlift, as tall as the user. Live: a new height or new own proportions change them.
 * "Me" isn't one of them: [GetMyStickmanUseCase].
 */
class GetBuildMotionsUseCase @Inject constructor(
    private val bodyProfileRepository: BodyProfileRepository,
    private val userRepository: UserRepository
) {
    fun execute(types: List<Archetype>, lift: LiftType): Flow<Map<Archetype, BodyMotion>> {
        require(lift.isDrawnFromTheSide) { "No man for $lift" }
        return combine(height(), userRepository.getCustomLimbRatios()) { heightCm, custom ->
            types.filter { it != Archetype.ME }.associateWith { buildMotion(BuildLengths.of(it, heightCm, custom), lift) }
        }
    }

    /** The user's, or an average one. */
    fun height(): Flow<Double> =
        bodyProfileRepository.getLatest().map { it?.heightCm ?: BuildLengths.DEFAULT_HEIGHT_CM }.distinctUntilChanged()
}

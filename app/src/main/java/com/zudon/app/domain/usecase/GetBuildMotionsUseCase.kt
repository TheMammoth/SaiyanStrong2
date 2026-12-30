package com.zudon.app.domain.usecase

import com.zudon.app.domain.model.Archetype
import com.zudon.app.domain.model.LiftType
import com.zudon.app.domain.model.LimbRatios
import com.zudon.app.domain.repository.BiomechanicsRepository
import com.zudon.app.domain.repository.BodyProfileRepository
import com.zudon.app.domain.repository.UserRepository
import com.zudon.app.domain.util.BodyMotion
import com.zudon.app.domain.util.BuildLengths
import com.zudon.app.domain.util.buildMotion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * The body types doing a lift, as tall as the user. Live: a new height or new own proportions change them.
 * "Me" isn't one of them: [GetMyStickmanUseCase].
 */
class GetBuildMotionsUseCase @Inject constructor(
    private val bodyProfileRepository: BodyProfileRepository,
    private val userRepository: UserRepository,
    private val biomechanicsRepository: BiomechanicsRepository
) {
    fun execute(types: List<Archetype>, lift: LiftType): Flow<Map<Archetype, BodyMotion>> {
        val figure = flow { emit(biomechanicsRepository.getPressFigure(lift)) }
        return combine(figure, height(), userRepository.getCustomLimbRatios()) { man, heightCm, custom ->
            types.filter { it != Archetype.ME }.associateWith { buildMotion(BuildLengths.of(it, heightCm, custom), lift, man) }
        }.flowOn(Dispatchers.Default)
    }

    /** A man with [ratios] that aren't saved, for the sliders. */
    suspend fun custom(ratios: LimbRatios, lift: LiftType, heightCm: Double): BodyMotion = withContext(Dispatchers.Default) {
        buildMotion(BuildLengths.custom(ratios, heightCm), lift, biomechanicsRepository.getPressFigure(lift))
    }

    /** The user's, or an average one. */
    fun height(): Flow<Double> =
        bodyProfileRepository.getLatest().map { it?.heightCm ?: BuildLengths.DEFAULT_HEIGHT_CM }.distinctUntilChanged()
}

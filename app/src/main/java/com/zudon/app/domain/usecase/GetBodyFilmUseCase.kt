package com.zudon.app.domain.usecase

import com.zudon.app.domain.model.FilmKind
import com.zudon.app.domain.model.LiftStyle
import com.zudon.app.domain.repository.BodyProfileRepository
import com.zudon.app.domain.repository.LiftStyleRepository
import com.zudon.app.domain.repository.MechanicsRepository
import com.zudon.app.domain.repository.UserRepository
import com.zudon.app.domain.util.KnownArm
import com.zudon.app.domain.util.WorkCalculator
import com.zudon.app.domain.util.closestTo
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** What a video of a pull-up, a chin-up or a dip needs to know about the exercise and his body. */
class GetBodyFilmUseCase @Inject constructor(
    private val mechanicsRepository: MechanicsRepository,
    private val bodyProfileRepository: BodyProfileRepository,
    private val liftStyleRepository: LiftStyleRepository,
    private val userRepository: UserRepository
) {
    /** An exercise that can't be filmed at all stays on the plate, as it was before there were body lifts. */
    suspend fun kindOf(exerciseId: Int): FilmKind = mechanicsRepository.get(exerciseId)?.filmedBy ?: FilmKind.PLATE

    /** Null without a height. */
    suspend fun arm(kind: FilmKind): KnownArm? = bodyProfileRepository.getLatest().first()?.let { KnownArm.of(it, kind) }

    suspend fun stylesOf(exerciseId: Int): List<LiftStyle> = liftStyleRepository.getAll().first()[exerciseId].orEmpty()

    suspend fun lastBodyweightKg(): Double? = userRepository.getBodyWeightLogs().first().maxByOrNull { it.dateMs }?.weightKg

    /** The weight that moves in a set logged with [loggedKg], the same as for its kJ; without a known bodyweight the logged weight. */
    suspend fun powerKg(exerciseId: Int, loggedKg: Double, filmedMs: Long): Double {
        val mechanics = mechanicsRepository.get(exerciseId) ?: return loggedKg
        val bodyweightKg = userRepository.getBodyWeightLogs().first().closestTo(filmedMs)?.weightKg?.takeIf { it > 0.0 } ?: return loggedKg
        return WorkCalculator.movingKg(loggedKg, mechanics, bodyweightKg)
    }
}

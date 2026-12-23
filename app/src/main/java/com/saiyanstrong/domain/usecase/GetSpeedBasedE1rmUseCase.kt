package com.saiyanstrong.domain.usecase

import com.saiyanstrong.domain.repository.BarPathRepository
import com.saiyanstrong.domain.repository.UserRepository
import com.saiyanstrong.domain.util.LoadVelocityPoint
import com.saiyanstrong.domain.util.LoadVelocityProfile
import com.saiyanstrong.domain.util.MvtLift
import com.saiyanstrong.domain.util.ProfileResult
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** Speed-based e1RM for one exercise: profile points, the fit/estimate and where the MVT came from. */
data class SpeedBasedE1rm(
    val lift: MvtLift,
    val points: List<LoadVelocityPoint>,
    val result: ProfileResult,
    val mvtMs: Double,
    /** Learned from this many RPE-10 singles; 0 = the (default or edited) setting. */
    val learnedFromSingles: Int,
    /** "Learn my MVT" is on but no RPE-10 single was analysed yet. */
    val learnWanted: Boolean,
)

/**
 * Load-velocity profile from the last 90 days of Measured/Estimated analyses; e1RM where the line
 * reaches the lift's MVT. A second opinion only — nothing is written anywhere.
 */
class GetSpeedBasedE1rmUseCase @Inject constructor(
    private val barPathRepository: BarPathRepository,
    private val userRepository: UserRepository,
) {
    /** [styleIds] = the styles whose sets count (sets done differently aren't comparable); null = all sets. */
    suspend fun execute(
        exerciseId: Int, exerciseName: String, styleIds: Set<Long?>?, nowMs: Long = System.currentTimeMillis()
    ): SpeedBasedE1rm? {
        val lift = MvtLift.of(exerciseName) ?: return null
        val setting = userRepository.getMvtSettings().first()[lift]
        val learned = if (setting?.learn == true) barPathRepository.getRpe10SingleVelocities(exerciseId, styleIds) else emptyList()
        val learnedMvt = LoadVelocityProfile.learnedMvt(learned)
        val mvt = learnedMvt ?: setting?.mvtMs ?: lift.defaultMvtMs
        val points = barPathRepository.getLoadVelocityPoints(exerciseId, nowMs - WINDOW_MS, styleIds)
        return SpeedBasedE1rm(
            lift = lift, points = points, result = LoadVelocityProfile.estimate(points, mvt), mvtMs = mvt,
            learnedFromSingles = if (learnedMvt != null) learned.size else 0,
            learnWanted = setting?.learn == true && learnedMvt == null
        )
    }

    private companion object {
        const val WINDOW_MS = 90L * 24 * 60 * 60 * 1000
    }
}

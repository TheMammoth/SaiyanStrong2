package com.zudon.app.domain.usecase

import com.zudon.app.domain.model.LevelProgress
import com.zudon.app.domain.repository.SessionRepository
import com.zudon.app.domain.util.LevelHistory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.ZoneId
import javax.inject.Inject

/** The user's level, the dates of the levels before it and the pace: always from the workouts there are now. */
class GetLevelProgressUseCase @Inject constructor(
    private val sessionRepository: SessionRepository,
    private val calculatePowerLevelUseCase: CalculatePowerLevelUseCase
) {
    fun execute(): Flow<LevelProgress> = sessionRepository.getWorkoutPowers().map { workouts ->
        LevelProgress(
            power = calculatePowerLevelUseCase.getPowerLevel(workouts.sumOf { it.power }),
            reachedMs = LevelHistory.reachedMs(workouts),
            powerPerWeek = LevelHistory.powerPerWeek(workouts, System.currentTimeMillis(), ZoneId.systemDefault())
        )
    }
}

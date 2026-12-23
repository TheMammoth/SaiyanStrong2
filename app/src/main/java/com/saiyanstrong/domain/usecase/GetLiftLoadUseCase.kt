package com.saiyanstrong.domain.usecase

import com.saiyanstrong.domain.model.LiftType
import com.saiyanstrong.domain.repository.SessionRepository
import com.saiyanstrong.domain.repository.UserRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

/** What joint demand is calculated with; null = nothing logged yet. */
data class LiftLoad(val lastSetKg: Double?, val bodyweightKg: Double?)

/** The last logged weight of a lift (of that style when there is one) and the latest bodyweight. */
class GetLiftLoadUseCase @Inject constructor(
    private val sessionRepository: SessionRepository,
    private val userRepository: UserRepository
) {
    fun execute(lift: LiftType, styleId: Long?): Flow<LiftLoad> = combine(
        sessionRepository.getExerciseHistory(lift.exerciseId), userRepository.getBodyWeightLogs()
    ) { history, bodyweights ->
        val sets = history.filter { it.weightKg > 0 }
        val last = (sets.filter { it.styleId == styleId }.ifEmpty { sets }).maxWithOrNull(compareBy({ it.dateMs }, { it.setLogId }))
        LiftLoad(last?.weightKg, bodyweights.maxByOrNull { it.dateMs }?.weightKg)
    }
}

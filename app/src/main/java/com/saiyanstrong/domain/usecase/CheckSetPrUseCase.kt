package com.saiyanstrong.domain.usecase

import com.saiyanstrong.domain.repository.SessionRepository
import com.saiyanstrong.domain.util.PersonalRecord
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** Is this set a PR against the user's other sets of the exercise ([PersonalRecord])? */
class CheckSetPrUseCase @Inject constructor(private val sessionRepository: SessionRepository) {
    suspend fun execute(exerciseId: Int, weightKg: Double, reps: Int, excludeSetLogId: Long? = null): Boolean {
        val previous = sessionRepository.getExerciseHistory(exerciseId).first()
            .filter { it.setLogId != excludeSetLogId }
            .map { it.weightKg to it.reps }
        return PersonalRecord.isPr(weightKg, reps, previous)
    }
}

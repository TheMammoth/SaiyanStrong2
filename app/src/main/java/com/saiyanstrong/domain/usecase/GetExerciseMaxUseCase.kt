package com.saiyanstrong.domain.usecase

import com.saiyanstrong.domain.repository.ExerciseRepository
import com.saiyanstrong.domain.repository.SessionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

/** The max that % and RPE targets use: [fixedKg] when the user typed one, else the best recent estimate. */
data class ExerciseMax(val autoKg: Double?, val fixedKg: Double?) {
    val kg: Double? get() = fixedKg ?: autoKg
}

class GetExerciseMaxUseCase @Inject constructor(
    private val exerciseRepository: ExerciseRepository,
    private val sessionRepository: SessionRepository,
    private val estimateOneRepMaxUseCase: EstimateOneRepMaxUseCase
) {
    fun execute(exerciseId: Int, nowMs: Long = System.currentTimeMillis()): Flow<ExerciseMax> = combine(
        exerciseRepository.getExerciseById(exerciseId),
        sessionRepository.getExerciseHistory(exerciseId)
    ) { exercise, history ->
        val autoKg = history
            .filter { it.dateMs >= nowMs - WINDOW_MS && it.weightKg > 0 && it.reps in 1..MAX_REPS }
            .maxOfOrNull { estimateOneRepMaxUseCase.execute(it.weightKg, it.reps) }
        ExerciseMax(autoKg, exercise?.fixedMaxKg)
    }

    private companion object {
        const val WINDOW_MS = 90L * 24 * 60 * 60 * 1000
        /** The formula says little about long sets. */
        const val MAX_REPS = 10
    }
}

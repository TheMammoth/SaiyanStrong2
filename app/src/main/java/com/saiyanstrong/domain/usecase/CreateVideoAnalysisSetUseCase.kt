package com.saiyanstrong.domain.usecase

import com.saiyanstrong.domain.model.ExerciseLog
import com.saiyanstrong.domain.model.SetLog
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.repository.ExerciseRepository
import com.saiyanstrong.domain.repository.SessionRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * A gallery video analysis gets its own logged set: a "Video analysis" session with one exercise and
 * one set (it shows in History and counts towards Power Level, like any finished workout).
 */
class CreateVideoAnalysisSetUseCase @Inject constructor(
    private val exerciseRepository: ExerciseRepository,
    private val sessionRepository: SessionRepository,
    private val completeSessionUseCase: CompleteSessionUseCase,
    private val liftStyleRepository: com.saiyanstrong.domain.repository.LiftStyleRepository,
) {
    /** Returns the new set's id, or null when the exercise doesn't exist. */
    suspend fun execute(exerciseId: Int, weightKg: Double, reps: Int, setType: SetType, dateMs: Long): Long? {
        val exercise = exerciseRepository.getExerciseById(exerciseId).first() ?: return null
        val styles = liftStyleRepository.getAll().first()[exerciseId].orEmpty()
        val set = SetLog(setNumber = 1, weightKg = weightKg, reps = reps.coerceAtLeast(1), timestampMs = dateMs, setType = setType,
            styleId = com.saiyanstrong.domain.model.LiftStyle.forReps(styles, reps.coerceAtLeast(1))?.id)
        val session = completeSessionUseCase.execute(
            dateMs = dateMs,
            durationMs = 0L,
            exerciseLogs = listOf(ExerciseLog(exercise = exercise, sets = listOf(set), orderIndex = 0))
        )
        sessionRepository.updateTitle(session.id, TITLE)
        return sessionRepository.getSessionById(session.id).first()
            ?.exerciseLogs?.firstOrNull()?.sets?.firstOrNull()?.id
    }

    private companion object {
        const val TITLE = "Video analysis"
    }
}

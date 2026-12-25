package com.saiyanstrong.domain.usecase

import com.saiyanstrong.domain.model.ExerciseLog
import com.saiyanstrong.domain.repository.SessionRepository
import com.saiyanstrong.domain.repository.WorkoutDraftRepository
import com.saiyanstrong.domain.util.finishOnce
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** Saves the finished workout and then deletes its file. Returns the session's id. */
@Singleton
class FinishWorkoutUseCase @Inject constructor(
    private val sessionRepository: SessionRepository,
    private val completeSessionUseCase: CompleteSessionUseCase,
    private val workoutDraftRepository: WorkoutDraftRepository
) {
    private val mutex = Mutex()

    /** Goes on to the end when the screen closes, and a second tap on Finish waits for the first. */
    suspend fun execute(
        startedMs: Long, durationMs: Long, exerciseLogs: List<ExerciseLog>, programDayId: Long?, templateId: Long?,
        title: String, notes: String
    ): Long = withContext(NonCancellable) {
        mutex.withLock {
            finishOnce(
                findSaved = { sessionRepository.getSessionIdByDate(startedMs) },
                save = {
                    completeSessionUseCase.execute(
                        dateMs = startedMs, durationMs = durationMs, exerciseLogs = exerciseLogs,
                        programDayId = programDayId, templateId = templateId,
                        title = title, notes = notes
                    ).id
                },
                deleteDraft = { workoutDraftRepository.delete(startedMs) }
            )
        }
    }
}

package com.saiyanstrong.domain.usecase

import com.saiyanstrong.domain.model.ExerciseLog
import com.saiyanstrong.domain.model.WorkoutDraft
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
    /** Finished since the app started: first start → the session's id. */
    private val finished = mutableMapOf<Long, Long>()

    /** Goes on to the end when the screen closes, and a second tap on Finish waits for the first. */
    suspend fun execute(draft: WorkoutDraft, durationMs: Long, exerciseLogs: List<ExerciseLog>): Long = withContext(NonCancellable) {
        mutex.withLock {
            finished[draft.startedMs] ?: finishOnce(
                draft, inFile = workoutDraftRepository.load(), findSaved = sessionRepository::getSessionIdByDate,
                mark = workoutDraftRepository::saveFinishing,
                save = { dateMs ->
                    completeSessionUseCase.execute(
                        dateMs = dateMs, durationMs = durationMs, exerciseLogs = exerciseLogs,
                        programDayId = draft.programDayId, templateId = draft.templateId, title = draft.name, notes = draft.note
                    ).id
                },
                deleteDraft = { workoutDraftRepository.delete(draft.startedMs) }
            ).also { finished[draft.startedMs] = it }
        }
    }
}

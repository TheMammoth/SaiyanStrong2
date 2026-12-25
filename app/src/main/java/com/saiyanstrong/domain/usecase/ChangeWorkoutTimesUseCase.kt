package com.saiyanstrong.domain.usecase

import com.saiyanstrong.domain.repository.SessionRepository
import com.saiyanstrong.domain.repository.WorkoutDraftRepository
import com.saiyanstrong.domain.util.freeTime
import javax.inject.Inject

/** Another start or end for a finished workout. No two workouts get the same start: that's how the app finds them. */
class ChangeWorkoutTimesUseCase @Inject constructor(
    private val sessionRepository: SessionRepository,
    private val workoutDraftRepository: WorkoutDraftRepository
) {
    suspend fun execute(sessionId: Long, startMs: Long, endMs: Long) {
        val runningStartedMs = workoutDraftRepository.load()?.startedMs
        val dateMs = freeTime(startMs) { ms ->
            val savedId = sessionRepository.getSessionIdByDate(ms)
            ms == runningStartedMs || (savedId != null && savedId != sessionId)
        }
        sessionRepository.updateTimes(sessionId, dateMs, durationMs = (endMs - dateMs).coerceAtLeast(0))
    }
}

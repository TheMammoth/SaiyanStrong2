package com.saiyanstrong.presentation.screens.workout

import com.saiyanstrong.util.RestTimerSoundPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The rest between two sets: it counts down in [uiState], with a sound at the end. */
internal class WorkoutRest(
    private val scope: CoroutineScope,
    private val uiState: MutableStateFlow<ActiveWorkoutUiState>,
    private val soundPlayer: RestTimerSoundPlayer,
    private val isSoundOn: () -> Boolean
) {
    private val restTimer = RestTimer(scope, onSecond = ::onRestSecond, onEnd = ::onRestEnd)
    private var restOverJob: Job? = null

    fun start(exerciseId: Int, endsMs: Long) {
        restOverJob?.cancel()
        uiState.update {
            it.copy(
                restTimerForExerciseId = exerciseId, restEndsMs = endsMs, isRestOver = false,
                restTimerSecondsRemaining = secondsLeft(endsMs, System.currentTimeMillis())
            )
        }
        restTimer.start(endsMs)
    }

    fun skip() {
        restTimer.stop()
        restOverJob?.cancel()
        clearRest(isRestOver = false)
    }

    fun adjust(deltaSec: Int) {
        val state = uiState.value
        val seconds = ((state.restTimerSecondsRemaining ?: return) + deltaSec).coerceIn(10, 600)
        start(state.restTimerForExerciseId ?: return, System.currentTimeMillis() + seconds * 1_000L)
    }

    private fun onRestSecond(secondsLeft: Int) {
        uiState.update { it.copy(restTimerSecondsRemaining = secondsLeft) }
        if (secondsLeft == 3) soundPlayer.playTick(isSoundOn())
    }

    private fun onRestEnd(isLate: Boolean) {
        clearRest(isRestOver = !isLate)
        if (isLate) return
        soundPlayer.playGong(isSoundOn())
        restOverJob = scope.launch {
            delay(REST_OVER_MS)
            uiState.update { it.copy(isRestOver = false) }
        }
    }

    private fun clearRest(isRestOver: Boolean) = uiState.update {
        it.copy(restTimerSecondsRemaining = null, restTimerForExerciseId = null, restEndsMs = null, isRestOver = isRestOver)
    }

    private companion object {
        const val REST_OVER_MS = 3_000L
    }
}

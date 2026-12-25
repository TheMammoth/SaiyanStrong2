package com.saiyanstrong.presentation.screens.workout

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The rest between two sets, with a sound at the end. A skipped one can come back for a few seconds. */
internal class WorkoutRest(
    private val scope: CoroutineScope,
    private val uiState: MutableStateFlow<ActiveWorkoutUiState>,
    /** Three seconds before the end, and at the end. */
    private val playTick: () -> Unit,
    private val playGong: () -> Unit,
    private val now: () -> Long = System::currentTimeMillis
) {
    private val restTimer = RestTimer(scope, onSecond = ::onRestSecond, onEnd = ::onRestEnd, now = now)
    /** Takes "GO!" or "Rest skipped" away again. */
    private var messageJob: Job? = null

    private val _seconds = MutableStateFlow<Int?>(null)
    /** Apart from [uiState], so a second redraws only the time. */
    val seconds: StateFlow<Int?> = _seconds.asStateFlow()

    fun start(rest: RunningRest) {
        _seconds.value = secondsLeft(rest.endsMs, now())
        show(rest)
        restTimer.start(rest.endsMs)
    }

    /** No rest now, and no Undo for it: the superset goes on, or the workout is over. */
    fun stop() {
        restTimer.stop()
        show(null)
    }

    /** The user doesn't want to wait. */
    fun skip() {
        val rest = uiState.value.rest ?: return
        stop()
        val leftMs = rest.endsMs - now()
        if (leftMs <= 0) return
        uiState.update { it.copy(skippedRest = SkippedRest(rest, canUndo = true)) }
        messageJob = scope.launch {
            delay(minOf(leftMs, SKIPPED_MS))
            if (leftMs < SKIPPED_MS) {
                uiState.update { it.copy(skippedRest = SkippedRest(rest, canUndo = false)) }
                delay(SKIPPED_MS - leftMs)
            }
            uiState.update { it.copy(skippedRest = null) }
        }
    }

    /** Goes on with the same end, so the seconds in between count. */
    fun undoSkip() {
        val rest = uiState.value.skippedRest?.rest ?: return
        if (rest.endsMs > now()) start(rest) else stop()
    }

    /** The set was unticked: its rest goes too, also a skipped one. */
    fun onUnticked(setMs: Long) {
        val rest = uiState.value.let { it.rest ?: it.skippedRest?.rest }
        if (rest?.setMs == setMs) stop()
    }

    fun onExerciseRemoved(exerciseId: Int) {
        val rest = uiState.value.let { it.rest ?: it.skippedRest?.rest }
        if (rest?.exerciseId == exerciseId) stop()
    }

    fun adjust(deltaSec: Int) {
        val rest = uiState.value.rest ?: return
        val nowMs = now()
        val seconds = (secondsLeft(rest.endsMs, nowMs) + deltaSec).coerceIn(10, 600)
        start(rest.copy(endsMs = nowMs + seconds * 1_000L))
    }

    private fun onRestSecond(secondsLeft: Int) {
        _seconds.value = secondsLeft
        if (secondsLeft == 3) playTick()
    }

    private fun onRestEnd(isLate: Boolean) {
        show(null, isRestOver = !isLate)
        if (isLate) return
        playGong()
        messageJob = scope.launch {
            delay(REST_OVER_MS)
            uiState.update { it.copy(isRestOver = false) }
        }
    }

    private fun show(rest: RunningRest?, isRestOver: Boolean = false) {
        messageJob?.cancel()
        uiState.update { it.copy(rest = rest, isRestOver = isRestOver, skippedRest = null) }
        if (rest == null) _seconds.value = null
    }

    private companion object {
        const val REST_OVER_MS = 3_000L
        const val SKIPPED_MS = 10_000L
    }
}

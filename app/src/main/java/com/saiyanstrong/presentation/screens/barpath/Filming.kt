package com.saiyanstrong.presentation.screens.barpath

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import com.saiyanstrong.presentation.components.ConfirmDialog

/** STOPPING = STOP was tapped, the phone is still writing the video. */
internal enum class FilmPhase { READY, RECORDING, STOPPING }

/** The recording that runs on the camera screen. */
@Stable
internal class FilmState {
    var phase by mutableStateOf(FilmPhase.READY)
    var startedMs = 0L
        private set
    /** When STOP was tapped; null = it wasn't. */
    var stoppedMs: Long? = null
        private set
    /** The user left while it was recording: the video that still comes is deleted. */
    var isThrownAway = false

    fun start(nowMs: Long) {
        startedMs = nowMs
        stoppedMs = null
        phase = FilmPhase.RECORDING
    }

    /** false = not now: the second tap of a double tap on RECORD must not log a set. */
    fun stop(nowMs: Long): Boolean {
        if (phase != FilmPhase.RECORDING || nowMs - startedMs in 0 until SHORTEST_MS) return false
        stoppedMs = nowMs
        phase = FilmPhase.STOPPING
        return true
    }

    private companion object {
        const val SHORTEST_MS = 1_000L
    }
}

/** The set of the running workout that is filmed. [isTicked] = it's logged; a row that isn't gets ticked by STOP. */
data class WorkoutSetUi(val setNumber: Int, val exerciseName: String?, val load: String, val isTicked: Boolean) {
    /** "Deadlift, set 3" */
    val title: String get() = exerciseName?.let { "$it, set $setNumber" } ?: "Set $setNumber"
}

@Composable
internal fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}

/** Turning the phone starts the screen again, and that would end the recording. */
@Composable
internal fun LockRotation(isLocked: Boolean) {
    val activity = LocalContext.current.findActivity() ?: return
    DisposableEffect(activity, isLocked) {
        if (isLocked) activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LOCKED
        onDispose { if (isLocked) activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** What Back does on the video screens of a set. */
internal enum class BackAnswer { LEAVE, WAIT, ASK_STOP, ASK_THROW_AWAY }

internal fun backAnswer(phase: FilmPhase, state: BarPathCaptureUiState): BackAnswer = when {
    phase == FilmPhase.RECORDING -> BackAnswer.ASK_STOP
    phase == FilmPhase.STOPPING -> BackAnswer.WAIT // a moment, then the video is there
    state.saveFinished -> BackAnswer.LEAVE
    state.isSaved -> BackAnswer.WAIT // leaving now would end the saving
    state.isPreparingVideo -> BackAnswer.ASK_THROW_AWAY
    state.step == CaptureStep.RECORDING || state.step == CaptureStep.ERROR -> BackAnswer.LEAVE
    else -> BackAnswer.ASK_THROW_AWAY
}

@Composable
internal fun BackQuestion(answer: BackAnswer, set: WorkoutSetUi, onStop: () -> Unit, onThrowAway: () -> Unit, onDismiss: () -> Unit) {
    val staysTicked = "Set ${set.setNumber} stays ticked."
    when (answer) {
        BackAnswer.ASK_STOP -> ConfirmDialog(
            title = "Stop filming?", message = "The video will be gone. " + if (set.isTicked) staysTicked else "The set isn't ticked.",
            confirmLabel = "Stop", dismissLabel = "Go on filming", onConfirm = onStop, onDismiss = onDismiss
        )
        BackAnswer.ASK_THROW_AWAY -> ConfirmDialog(
            title = "Throw this video away?", message = staysTicked,
            confirmLabel = "Throw away", dismissLabel = "Keep it", onConfirm = onThrowAway, onDismiss = onDismiss
        )
        BackAnswer.LEAVE, BackAnswer.WAIT -> Unit
    }
}

package com.zudon.app.presentation.screens.barpath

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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import com.zudon.app.domain.util.SetNumber
import com.zudon.app.presentation.components.ConfirmDialog
import com.zudon.app.presentation.components.SmallButton
import com.zudon.app.util.SizeFormatter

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
data class WorkoutSetUi(val number: SetNumber, val exerciseName: String?, val load: String, val isTicked: Boolean) {
    /** "Deadlift, set 3" */
    val title: String get() = exerciseName?.let { "$it, ${number.inText}" } ?: number.name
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

private const val LITTLE_SPACE_BYTES = 1_000_000_000L
/** A recording is about 2 MB per second. */
private const val BYTES_PER_MINUTE = 2_000_000L * 60

/** "Only 600 MB free, about 5 minutes of video"; null = there is enough. It never blocks the filming. */
internal fun littleSpaceText(freeBytes: Long): String? {
    if (freeBytes >= LITTLE_SPACE_BYTES) return null
    val minutes = freeBytes / BYTES_PER_MINUTE
    val video = if (minutes < 1) "less than a minute" else if (minutes == 1L) "about 1 minute" else "about $minutes minutes"
    return "Only ${SizeFormatter.format(freeBytes)} free, $video of video"
}

/** What Back does on the video screens. LATER and KEEP = the video stays with its set. STEP_BACK and ASK_NEW_VIDEO are only for a video without a set. */
internal enum class BackAnswer { LEAVE, WAIT, LATER, KEEP, ASK_STOP, ASK_THROW_AWAY, STEP_BACK, ASK_NEW_VIDEO }

/** A video that was kept for later: nothing to ask, because it stays. */
internal fun clipBackAnswer(state: BarPathCaptureUiState): BackAnswer = when {
    state.saveFinished || state.nextClip != null -> BackAnswer.LEAVE
    state.isSaved || state.isKeepingClip || state.isChangingLift -> BackAnswer.WAIT
    else -> BackAnswer.KEEP
}

/** A video without a set (from Home or an exercise page): one step back, and the first step asks before the video is dropped. */
internal fun standaloneBackAnswer(state: BarPathCaptureUiState): BackAnswer = when {
    state.saveFinished || state.step == CaptureStep.RECORDING || state.step == CaptureStep.ERROR -> BackAnswer.LEAVE
    state.isSaved || state.analysisPhase != null || state.isChangingLift -> BackAnswer.WAIT // a moment, then it's saved or the numbers are there
    state.step == CaptureStep.TRIM || state.step == CaptureStep.PLAYER && state.videoDurationMs <= 0 -> BackAnswer.ASK_NEW_VIDEO
    else -> BackAnswer.STEP_BACK
}

/** Drops the video of a [standaloneBackAnswer] and starts with another one. */
@Composable
internal fun NewVideoQuestion(onNewVideo: () -> Unit, onDismiss: () -> Unit) = ConfirmDialog(
    title = "Start with another video?", message = "This one isn't saved.",
    confirmLabel = "New video", dismissLabel = "Keep it", onConfirm = onNewVideo, onDismiss = onDismiss
)

@Composable
internal fun NewVideoButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) =
    SmallButton("New video", onClick, modifier, enabled = enabled)

internal fun backAnswer(phase: FilmPhase, state: BarPathCaptureUiState): BackAnswer = when {
    phase == FilmPhase.RECORDING -> BackAnswer.ASK_STOP
    phase == FilmPhase.STOPPING -> BackAnswer.WAIT // a moment, then the video is there
    state.saveFinished -> BackAnswer.LEAVE
    state.isKeepingClip -> BackAnswer.WAIT
    state.isSaved -> BackAnswer.WAIT // leaving now would end the saving
    state.isPreparingVideo -> BackAnswer.ASK_THROW_AWAY
    state.step == CaptureStep.FILMED -> BackAnswer.LATER
    state.step == CaptureStep.RECORDING || state.step == CaptureStep.ERROR -> BackAnswer.LEAVE
    else -> BackAnswer.ASK_THROW_AWAY
}

@Composable
internal fun BackQuestion(answer: BackAnswer, set: WorkoutSetUi, onStop: () -> Unit, onThrowAway: () -> Unit, onDismiss: () -> Unit) {
    val staysTicked = "${set.number.name} stays ticked."
    when (answer) {
        BackAnswer.ASK_STOP -> ConfirmDialog(
            title = "Stop filming?", message = "The video will be gone. " + if (set.isTicked) staysTicked else "The set isn't ticked.",
            confirmLabel = "Stop", dismissLabel = "Go on filming", onConfirm = onStop, onDismiss = onDismiss
        )
        BackAnswer.ASK_THROW_AWAY -> ConfirmDialog(
            title = "Throw this video away?", message = staysTicked,
            confirmLabel = "Throw away", dismissLabel = "Keep it", onConfirm = onThrowAway, onDismiss = onDismiss
        )
        else -> Unit
    }
}

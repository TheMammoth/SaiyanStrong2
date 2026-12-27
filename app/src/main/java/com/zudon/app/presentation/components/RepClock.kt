package com.zudon.app.presentation.components

import android.animation.ValueAnimator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.zudon.app.domain.util.RepTiming
import com.zudon.app.presentation.theme.LocalAppearance

/** Where in the rep the men on a page are. All of them read the same clock, so they move together. */
@Stable
class RepClock internal constructor(progress: MutableFloatState, isPlaying: MutableState<Boolean>) {
    /** 0..1, the place on the slider. Read it while drawing, so the page around isn't built again. */
    var progress by progress
        internal set
    var isPlaying by isPlaying
        private set

    /** The finger on the slider stops him. */
    fun slideTo(place: Float) {
        isPlaying = false
        progress = place
    }

    fun toggle() {
        isPlaying = !isPlaying
    }
}

/**
 * Plays by itself while the page is in front ([runs] = false: never). With "Moving panels" or the phone's animations off
 * it stands at [stillProgress] until somebody presses Play.
 */
@Composable
fun rememberRepClock(stillProgress: Float, runs: Boolean = true): RepClock {
    val isMoving = LocalAppearance.current.movingPanels && ValueAnimator.areAnimatorsEnabled()
    val progress = rememberSaveable(isMoving, stillProgress) { mutableFloatStateOf(startOf(isMoving, stillProgress)) }
    val isPlaying = rememberSaveable(isMoving) { mutableStateOf(isMoving) }
    val clock = remember(progress, isPlaying) { RepClock(progress, isPlaying) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    if (runs && clock.isPlaying) LaunchedEffect(clock, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val before = RepTiming.secondsAt(clock.progress)
            val startNanos = withFrameNanos { it }
            while (true) withFrameNanos { clock.progress = RepTiming.progressAt(before + (it - startNanos) / 1_000_000_000f) }
        }
    }
    return clock
}

/** The first picture: the start of the rep, or the still one when nothing may move. */
internal fun startOf(isMoving: Boolean, stillProgress: Float): Float = if (isMoving) 0f else stillProgress

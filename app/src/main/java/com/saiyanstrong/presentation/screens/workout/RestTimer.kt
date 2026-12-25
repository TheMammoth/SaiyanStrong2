package com.saiyanstrong.presentation.screens.workout

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Rounded up: a rest of 90 s shows 1:30 first, and 0:01 until it's over. */
internal fun secondsLeft(endsMs: Long, nowMs: Long): Int = ((endsMs - nowMs + 999) / 1_000).toInt().coerceAtLeast(0)

/** Counts the rest down by the clock, so it's right again after the phone let the app sleep. */
internal class RestTimer(
    private val scope: CoroutineScope,
    private val onSecond: (secondsLeft: Int) -> Unit,
    /** [isLate] = it ended long ago, while the app was asleep: too late for a sound. */
    private val onEnd: (isLate: Boolean) -> Unit,
    private val now: () -> Long = System::currentTimeMillis
) {
    private var job: Job? = null

    fun start(endsMs: Long) {
        job?.cancel()
        job = scope.launch {
            while (true) {
                val leftMs = endsMs - now()
                if (leftMs <= 0) break
                val seconds = secondsLeft(endsMs, endsMs - leftMs)
                onSecond(seconds)
                delay(leftMs - (seconds - 1) * 1_000L)
            }
            onEnd(now() - endsMs > LATE_MS)
        }
    }

    fun stop() {
        job?.cancel()
    }

    private companion object {
        const val LATE_MS = 60_000L
    }
}

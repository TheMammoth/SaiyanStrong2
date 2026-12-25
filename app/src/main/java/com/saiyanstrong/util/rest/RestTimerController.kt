package com.saiyanstrong.util.rest

import android.content.Context
import android.content.Intent
import com.saiyanstrong.domain.model.DraftRest
import com.saiyanstrong.domain.model.RunningRest
import com.saiyanstrong.domain.model.SkippedRest
import com.saiyanstrong.domain.repository.WorkoutDraftRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RestState(
    /** Null = no rest is running. */
    val rest: RunningRest? = null,
    /** The rest just ended; true for a few seconds. */
    val isOver: Boolean = false,
    /** The rest that just ended, for as long as the notification says "GO!" and offers more time. */
    val ended: RunningRest? = null,
    /** The rest the user just skipped, for a few seconds. */
    val skipped: SkippedRest? = null
)

/**
 * The one rest timer of the app. It doesn't belong to a screen, so it goes on without the workout screen, and with the phone locked
 * ([RestService]). A skipped rest can come back for a few seconds. Call it on the main thread.
 */
@Singleton
class RestTimerController internal constructor(
    private val scope: CoroutineScope,
    /** Three seconds before the end, and at the end. */
    private val playTick: suspend () -> Unit,
    private val sayGo: suspend () -> Unit,
    /** Keeps the phone awake while there is a rest. */
    private val keepRunning: () -> Unit,
    /** Into the file of the running workout. */
    save: suspend (DraftRest?) -> Unit,
    private val now: () -> Long
) {
    @Inject constructor(@ApplicationContext context: Context, alert: RestAlert, workoutDraftRepository: WorkoutDraftRepository) : this(
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate), playTick = alert::tick, sayGo = alert::go,
        keepRunning = { startRestService(context) },
        save = workoutDraftRepository::saveRest, now = System::currentTimeMillis
    )

    private val restTimer = RestTimer(scope, onSecond = ::onSecond, onEnd = ::onEnd, now = now)
    /** Takes "GO!" or "Rest skipped" away again. */
    private var messageJob: Job? = null

    private val _state = MutableStateFlow(RestState())
    val state: StateFlow<RestState> = _state.asStateFlow()

    private val _seconds = MutableStateFlow<Int?>(null)
    /** Apart from [state], so a second redraws only the time. */
    val seconds: StateFlow<Int?> = _seconds.asStateFlow()

    private val _next = MutableStateFlow<String?>(null)
    /** What comes after the rest, for the notification. */
    val next: StateFlow<String?> = _next.asStateFlow()

    init {
        // The first value is only that nothing runs yet; the file may know better.
        scope.launch { combine(_state, _next) { state, next -> state.rest?.toDraft(next) }.distinctUntilChanged().drop(1).collect(save) }
    }

    fun showNext(text: String?) {
        _next.value = text
    }

    fun start(rest: RunningRest) {
        _seconds.value = secondsLeft(rest.endsMs, now())
        show(RestState(rest))
        restTimer.start(rest.endsMs)
        if (_state.value.rest != null) keepRunning()
    }

    /** The app was closed during the rest: it goes on if its end is still ahead. Does nothing while the timer is in use. */
    fun resume(saved: DraftRest?) {
        val nowMs = now()
        if (saved == null || saved.endsMs <= nowMs || _state.value != RestState()) return
        if (_next.value == null) _next.value = saved.next
        start(RunningRest(saved.exerciseId, saved.endsMs, saved.setMs, saved.totalSec ?: secondsLeft(saved.endsMs, nowMs)))
    }

    /** No rest now, and no Undo for it: the superset goes on, or the workout is over. */
    fun stop() {
        restTimer.stop()
        show(RestState())
    }

    /** The user doesn't want to wait. */
    fun skip() {
        val rest = _state.value.rest ?: return
        stop()
        val leftMs = rest.endsMs - now()
        if (leftMs <= 0) return
        _state.value = RestState(skipped = SkippedRest(rest, canUndo = true))
        messageJob = scope.launch {
            delay(minOf(leftMs, SKIPPED_MS))
            if (leftMs < SKIPPED_MS) {
                _state.value = RestState(skipped = SkippedRest(rest, canUndo = false))
                delay(SKIPPED_MS - leftMs)
            }
            _state.value = RestState()
        }
    }

    /** Goes on with the same end, so the seconds in between count. */
    fun undoSkip() {
        val rest = _state.value.skipped?.rest ?: return
        if (rest.endsMs > now()) start(rest) else stop()
    }

    /** The set was unticked: its rest goes too, also a skipped one or one that just ended. */
    fun onUnticked(setMs: Long) {
        if (current?.setMs == setMs) stop()
    }

    fun onExerciseRemoved(exerciseId: Int) {
        if (current?.exerciseId == exerciseId) stop()
    }

    /** More or less time. Just after the end more time starts a new rest. */
    fun adjust(deltaSec: Int) {
        val nowMs = now()
        val (rest, ended) = _state.value.let { it.rest to it.ended }
        if (rest != null) {
            val seconds = (secondsLeft(rest.endsMs, nowMs) + deltaSec).coerceIn(MIN_SEC, MAX_SEC)
            start(rest.copy(endsMs = nowMs + seconds * 1_000L))
        } else if (ended != null && deltaSec > 0) {
            start(ended.copy(endsMs = nowMs + deltaSec * 1_000L, totalSec = deltaSec))
        }
    }

    /** The notification may be shown from now on. */
    fun onNotificationsAllowed() {
        if (_state.value.rest != null) keepRunning()
    }

    private val current: RunningRest? get() = _state.value.let { it.rest ?: it.skipped?.rest ?: it.ended }

    private fun onSecond(secondsLeft: Int) {
        _seconds.value = secondsLeft
        if (secondsLeft == 3) scope.launch { playTick() }
    }

    private fun onEnd(isLate: Boolean) {
        val ended = _state.value.rest
        if (isLate) return show(RestState())
        show(RestState(isOver = true, ended = ended))
        scope.launch { sayGo() }
        messageJob = scope.launch {
            delay(OVER_MS)
            _state.update { it.copy(isOver = false) }
            delay(GO_MS - OVER_MS)
            _state.value = RestState()
        }
    }

    private fun show(state: RestState) {
        messageJob?.cancel()
        _state.value = state
        if (state.rest == null) _seconds.value = null
    }

    private fun RunningRest.toDraft(next: String?) = DraftRest(exerciseId, endsMs, setMs, totalSec, next)

    companion object {
        /** How long the notification says "GO!". */
        const val GO_MS = 30_000L
        private const val OVER_MS = 3_000L
        private const val SKIPPED_MS = 10_000L
        private const val MIN_SEC = 10
        private const val MAX_SEC = 600
    }
}

/** A plain start from the open app. If Android refuses it, the timer runs in the app only. */
private fun startRestService(context: Context) {
    runCatching { context.startService(Intent(context, RestService::class.java)) }
}

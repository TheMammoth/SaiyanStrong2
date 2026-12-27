package com.zudon.app.presentation.screens.recaps.opening

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zudon.app.domain.model.OpeningPlan
import com.zudon.app.domain.model.RecapKind
import com.zudon.app.domain.repository.UserRepository
import com.zudon.app.domain.usecase.GetOpeningUseCase
import com.zudon.app.util.OpeningSound
import com.zudon.app.util.WavSound
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface OpeningUiState {
    /** Not known yet if there's an opening: the page isn't shown for a moment and then taken away again. */
    data object Waiting : OpeningUiState
    data class Playing(val plan: OpeningPlan) : OpeningUiState
    /** Over, skipped, seen before, or there is none. */
    data object Over : OpeningUiState
}

/** Plays the opening the first time a recap is opened. Without "startMs" it's the example from Settings, which counts for nothing. */
@HiltViewModel
class OpeningViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val getOpeningUseCase: GetOpeningUseCase,
    private val userRepository: UserRepository,
    private val openingSound: OpeningSound,
) : ViewModel() {
    private val kind = RecapKind.entries.firstOrNull { it.name == savedStateHandle.get<String>("kind") } ?: RecapKind.WEEK
    private val startMs: Long? = savedStateHandle["startMs"]

    private val _uiState = MutableStateFlow<OpeningUiState>(OpeningUiState.Waiting)
    val uiState: StateFlow<OpeningUiState> = _uiState.asStateFlow()

    private var sound: Deferred<WavSound?>? = null
    private var playing: Job? = null

    init {
        viewModelScope.launch { if (startMs == null || startMs > lastSeenMs()) load() else _uiState.value = OpeningUiState.Over }
    }

    /** "Play the opening" on the page of the recap. */
    fun onPlayAgain() {
        viewModelScope.launch { load() }
    }

    private suspend fun lastSeenMs(): Long = userRepository.getOpeningSeen().let { (week, month) ->
        when (kind) {
            RecapKind.WEEK -> week
            RecapKind.MONTH -> month
        }
    }

    private suspend fun load() {
        val plan = runCatching { if (startMs == null) getOpeningUseCase.example(kind) else getOpeningUseCase.execute(kind, startMs) }.getOrNull()
        if (plan != null) sound = viewModelScope.async { openingSound.prepare(plan) }
        _uiState.value = plan?.let(OpeningUiState::Playing) ?: OpeningUiState.Over
    }

    suspend fun awaitSound() {
        sound?.await()
    }

    /** The first picture is on the screen, so it counts as seen. [onHeard]: this second of the sound comes out of the speaker now. */
    fun onStarted(isMoving: Boolean, onHeard: (Float) -> Unit) {
        val plan = (_uiState.value as? OpeningUiState.Playing)?.plan ?: return
        if (startMs != null) viewModelScope.launch {
            withContext(NonCancellable) {
                userRepository.setOpeningSeen(weekStart = startMs.takeIf { kind == RecapKind.WEEK }, monthStart = startMs.takeIf { kind == RecapKind.MONTH })
            }
        }
        // Not the main thread: it's busy with the pictures.
        playing = viewModelScope.launch(Dispatchers.Default) {
            launch {
                openingSound.awaitCall()
                onOver()
            }
            if (isMoving) sound?.await()?.let { openingSound.play(it, plan.times.hit, onHeard) }
        }
    }

    /** At the end, skipped, or the app was left: the sound fades out, and it doesn't start again by itself. */
    fun onOver() {
        if (_uiState.value is OpeningUiState.Playing) _uiState.value = OpeningUiState.Over
        playing?.cancel()
    }
}

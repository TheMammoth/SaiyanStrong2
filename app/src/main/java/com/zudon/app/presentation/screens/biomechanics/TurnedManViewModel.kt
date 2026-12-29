package com.zudon.app.presentation.screens.biomechanics

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zudon.app.domain.model.LiftType
import com.zudon.app.domain.repository.BiomechanicsRepository
import com.zudon.app.presentation.components.TurnedScene
import com.zudon.app.presentation.components.readFrameSheet
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** The picture of the open press. */
@HiltViewModel
class TurnedManViewModel @Inject constructor(savedStateHandle: SavedStateHandle, private val repository: BiomechanicsRepository) : ViewModel() {
    private val lift = LiftType.valueOf(checkNotNull(savedStateHandle.get<String>("lift")))

    /** Null = still loading, or something is missing or broken. About 20 MB, so it's let go soon after the page closes. */
    val scene: StateFlow<TurnedScene?> = flow { emit(load()) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000, replayExpirationMillis = 0), null)

    private suspend fun load(): TurnedScene? {
        val men = repository.getTurnedMen()?.takeIf { it.isWhole(lift) } ?: return null
        val turned = men.lifts.getValue(lift)
        val file = repository.getTurnedPicture(turned.file) ?: return null
        return readFrameSheet(file, men.columns, men.size, men.frames)?.let { TurnedScene(turned, it) }
    }
}

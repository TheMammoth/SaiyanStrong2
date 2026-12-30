package com.zudon.app.presentation.screens.biomechanics

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zudon.app.domain.model.Archetype
import com.zudon.app.domain.model.LiftType
import com.zudon.app.domain.usecase.GetBuildMotionsUseCase
import com.zudon.app.domain.usecase.GetMyStickmanUseCase
import com.zudon.app.domain.util.BodyMotion
import com.zudon.app.domain.util.RepTiming
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Backs both compare entry points (spec Screen 4) with one screen/ViewModel — a 2-up compare
 * from the visualizer, or the 4-up "Compare all four" from archetype selection — differing
 * only in how many archetypes the nav route passes in. */
@HiltViewModel
class BiomechanicsCompareViewModel @Inject constructor(
    private val getBuildMotionsUseCase: GetBuildMotionsUseCase,
    private val getMyStickmanUseCase: GetMyStickmanUseCase,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    data class CompareEntry(
        val archetype: Archetype,
        val motion: BodyMotion
    )

    data class UiState(
        val entries: List<CompareEntry> = emptyList(),
        val isLoading: Boolean = true,
        /** Where they stand when nothing may move. */
        val stillProgress: Float = 0f,
        /** "Me" is compared with one build at a time: the ones to choose from (empty otherwise). */
        val choices: List<Archetype> = emptyList(),
        val choice: Archetype? = null
    )

    private var archetypes = checkNotNull(savedStateHandle.get<String>("archetypes"))
        .split(",").map { Archetype.valueOf(it) }
    private val lift = LiftType.valueOf(checkNotNull(savedStateHandle.get<String>("lift")))

    private val _uiState = MutableStateFlow(UiState(stillProgress = RepTiming.stillProgress(lift)))
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private var myMotion: BodyMotion? = null

    init {
        viewModelScope.launch {
            if (Archetype.ME in archetypes) {
                myMotion = getMyStickmanUseCase.execute(lift).flowOn(Dispatchers.Default).first()?.motion
                _uiState.update { it.copy(choices = Archetype.FIXED, choice = archetypes.firstOrNull { a -> a != Archetype.ME }) }
            }
            load()
        }
    }

    fun onChoice(archetype: Archetype) {
        archetypes = listOf(Archetype.ME, archetype)
        _uiState.update { it.copy(choice = archetype) }
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        val builds = getBuildMotionsUseCase.execute(archetypes, lift).first()
        val men = listOfNotNull(myMotion?.let { CompareEntry(Archetype.ME, it) }) +
            archetypes.mapNotNull { archetype -> builds[archetype]?.let { CompareEntry(archetype, it) } }
        _uiState.update { it.copy(entries = men, isLoading = false) }
    }
}

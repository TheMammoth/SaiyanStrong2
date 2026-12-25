package com.saiyanstrong.presentation.screens.program

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.saiyanstrong.domain.model.BuiltInProgram
import com.saiyanstrong.domain.model.PlannedDay
import com.saiyanstrong.domain.repository.BuiltInProgramRepository
import com.saiyanstrong.domain.repository.ExerciseRepository
import com.saiyanstrong.domain.repository.ProgramRepository
import com.saiyanstrong.domain.usecase.ExerciseMax
import com.saiyanstrong.domain.usecase.GetExerciseMaxUseCase
import com.saiyanstrong.domain.util.BuiltInProgramPlanner
import com.saiyanstrong.presentation.components.toNumberOrNull
import com.saiyanstrong.presentation.screens.template.typed
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BuiltInProgramUiState(
    /** null while loading. */
    val program: BuiltInProgram? = null,
    /** Exercise id → name. */
    val names: Map<Int, String> = emptyMap(),
    /** Exercise id → the start kg as typed. */
    val startKgInputs: Map<Int, String> = emptyMap(),
    /** Exercise id → its max, for the lifts the program works out kg from. */
    val maxes: Map<Int, ExerciseMax> = emptyMap(),
    val isSaving: Boolean = false,
    /** The user's copy, to open. */
    val createdProgramId: Long? = null
) {
    val startKg: Map<Int, Double> = startKgInputs.mapNotNull { (id, input) ->
        input.toNumberOrNull()?.takeIf { it > 0 && it <= MAX_START_KG }?.let { id to it }
    }.toMap()

    val days: List<PlannedDay> = program?.let { BuiltInProgramPlanner.days(it, startKg, names) }.orEmpty()

    val canUse: Boolean get() = program != null && !isSaving && program.startKg.all { it.id in startKg }

    companion object {
        const val MAX_START_KG = 500.0
    }
}

@HiltViewModel
class BuiltInProgramViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    builtInProgramRepository: BuiltInProgramRepository,
    exerciseRepository: ExerciseRepository,
    getExerciseMaxUseCase: GetExerciseMaxUseCase,
    private val programRepository: ProgramRepository
) : ViewModel() {

    private val key: String = savedStateHandle["key"] ?: ""

    private val _uiState = MutableStateFlow(BuiltInProgramUiState())
    val uiState: StateFlow<BuiltInProgramUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val program = builtInProgramRepository.getPrograms().firstOrNull { it.key == key } ?: return@launch
            val names = exerciseRepository.getAllExercises().first().associate { it.id to it.name }
            val typed: Map<Int, String> = savedStateHandle.get<HashMap<Int, String>>(TYPED_KG).orEmpty()
            _uiState.update { state ->
                state.copy(program = program, names = names, startKgInputs = program.startKg.associate { it.id to it.kg.typed() } + typed)
            }
            if (program.maxExerciseIds.isNotEmpty()) {
                combine(program.maxExerciseIds.map { getExerciseMaxUseCase.execute(it) }) { program.maxExerciseIds.zip(it).toMap() }
                    .onEach { maxes -> _uiState.update { it.copy(maxes = maxes) } }
                    .launchIn(viewModelScope)
            }
        }
    }

    fun onStartKgChange(exerciseId: Int, input: String) {
        _uiState.update { it.copy(startKgInputs = it.startKgInputs + (exerciseId to input)) }
        savedStateHandle[TYPED_KG] = HashMap(_uiState.value.startKgInputs)
    }

    fun onUse() {
        val state = _uiState.value
        val program = state.program ?: return
        if (!state.canUse) return
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val programId = programRepository.createFromBuiltIn(program, state.days)
            _uiState.update { it.copy(createdProgramId = programId) }
        }
    }

    private companion object {
        /** What the user typed, for when Android closes the app in the background. */
        const val TYPED_KG = "typedKg"
    }
}

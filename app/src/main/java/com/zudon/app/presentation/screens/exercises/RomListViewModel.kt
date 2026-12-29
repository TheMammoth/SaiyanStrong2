package com.zudon.app.presentation.screens.exercises

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zudon.app.domain.model.Exercise
import com.zudon.app.domain.model.ExerciseRom
import com.zudon.app.domain.model.ExerciseUsage
import com.zudon.app.domain.repository.ExerciseRepository
import com.zudon.app.domain.model.LiftStyle
import com.zudon.app.domain.usecase.GetRomBookUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** One exercise in the list with its normal ROM and the ROM of each of its styles. */
data class RomListRow(val exercise: Exercise, val rom: ExerciseRom, val styles: List<StyleRomRow>)
data class StyleRomRow(val id: Long, val name: String, val rom: ExerciseRom)

data class RomListUiState(
    val isLoading: Boolean = true,
    /** Exercise id → row; holds and carries left out. */
    val rows: Map<Int, RomListRow> = emptyMap(),
    val usage: Map<Int, ExerciseUsage> = emptyMap()
)

@HiltViewModel
class RomListViewModel @Inject constructor(
    exerciseRepository: ExerciseRepository,
    getRomBookUseCase: GetRomBookUseCase
) : ViewModel() {

    val uiState: StateFlow<RomListUiState> = combine(
        exerciseRepository.getAllExercises(), getRomBookUseCase.execute(), exerciseRepository.getExerciseUsage()
    ) { exercises, book, usage ->
        val rows = exercises.mapNotNull { exercise ->
            val rom = book.romFor(exercise.id) ?: return@mapNotNull null
            val all = book.styles[exercise.id].orEmpty()
            // A Normal that is the lift itself would be the same line twice.
            val styles = all.filter { !it.archived && it.id != LiftStyle.withoutStyle(all)?.id }
                .mapNotNull { style -> book.romFor(exercise.id, style.id)?.let { StyleRomRow(style.id, style.name, it) } }
            RomListRow(exercise, rom, styles)
        }
        RomListUiState(isLoading = false, rows = rows.associateBy { it.exercise.id }, usage = usage)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RomListUiState())
}

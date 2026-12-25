package com.saiyanstrong.presentation.screens.template

import android.os.Bundle
import androidx.core.os.bundleOf
import com.saiyanstrong.presentation.components.toNumberOrNull
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.ExerciseUsage
import com.saiyanstrong.domain.model.TemplateExercise
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.model.TargetLoad
import com.saiyanstrong.domain.model.TemplateSet
import com.saiyanstrong.domain.repository.ExerciseRepository
import com.saiyanstrong.domain.repository.TemplateRepository
import com.saiyanstrong.domain.usecase.GetExerciseMaxUseCase
import com.saiyanstrong.domain.util.Supersets
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** [key] is stable while other sets are added or deleted. */
data class EditorSet(val key: Int, val target: TemplateSet)

data class EditorExercise(
    val exercise: Exercise,
    val note: String = "",
    val sets: List<EditorSet> = emptyList(),
    /** For the kg next to % and RPE targets; null = no max yet. */
    val maxKg: Double? = null,
    val supersetGroup: Int? = null,
    /** The kg to add after a workout with all reps done, as typed. */
    val progressionText: String = ""
) {
    /** null = off, or not a kg that can be used. */
    val progressionKg: Double? get() = progressionText.toNumberOrNull()?.takeIf { it > 0 && it <= MAX_PROGRESSION_KG }

    /** Only a fixed kg can go up; warm-ups stay. */
    val canProgress: Boolean get() = sets.any { it.target.loadMode == TargetLoad.KG && it.target.setType != SetType.WARMUP }

    companion object {
        const val MAX_PROGRESSION_KG = 50.0
    }
}

internal val editorSupersets = Supersets<EditorExercise>({ it.supersetGroup }, { row, group -> row.copy(supersetGroup = group) })

data class TemplateEditorUiState(
    val isNew: Boolean = true,
    /** A day of a program: it may be left empty. */
    val isProgramDay: Boolean = false,
    val isLoading: Boolean = true,
    val name: String = "",
    val exercises: List<EditorExercise> = emptyList(),
    /** The exercises shown with their sets; the others are one line. */
    val openIds: Set<Int> = emptySet(),
    val availableExercises: List<Exercise> = emptyList(),
    val exerciseUsage: Map<Int, ExerciseUsage> = emptyMap(),
    val isPickerVisible: Boolean = false,
    val hasChanges: Boolean = false,
    val isSaving: Boolean = false,
    val isDone: Boolean = false
) {
    val canSave: Boolean get() = !isLoading && !isSaving && name.isNotBlank() && (exercises.isNotEmpty() || isProgramDay)
}

@HiltViewModel
class TemplateEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val templateRepository: TemplateRepository,
    exerciseRepository: ExerciseRepository,
    private val getExerciseMaxUseCase: GetExerciseMaxUseCase
) : ViewModel() {

    /** -1 = a new template. */
    private val templateId: Long = savedStateHandle["templateId"] ?: -1L
    private var nextKey = 0

    private val _uiState = MutableStateFlow(TemplateEditorUiState(isNew = templateId <= 0, isProgramDay = savedStateHandle["programDay"] ?: false))
    val uiState: StateFlow<TemplateEditorUiState> = _uiState.asStateFlow()

    init {
        combine(exerciseRepository.getAllExercises(), exerciseRepository.getExerciseUsage()) { exercises, usage ->
            _uiState.update { it.copy(availableExercises = exercises, exerciseUsage = usage) }
        }.launchIn(viewModelScope)

        viewModelScope.launch {
            val kept = EditorDraft.fromJson(savedStateHandle.get<Bundle>(DRAFT)?.getString(DRAFT))
            savedStateHandle.setSavedStateProvider(DRAFT) {
                val state = _uiState.value
                bundleOf(DRAFT to (if (state.isLoading) kept else EditorDraft.of(state))?.toJson())
            }
            val template = if (templateId > 0) templateRepository.getTemplate(templateId).first() else null
            val exercisesById = exerciseRepository.getAllExercises().first().associateBy { it.id }
            if (kept?.hasChanges == true) {
                val rows = kept.exercises(exercisesById).map { it.copy(maxKg = maxOf(it.exercise.id)) }
                nextKey = (rows.flatMap { it.sets }.maxOfOrNull { it.key } ?: -1) + 1
                _uiState.update { it.copy(isLoading = false, name = kept.name, exercises = rows, openIds = kept.openIds, hasChanges = true) }
                return@launch
            }
            val rows = template?.exercises.orEmpty().mapNotNull { item ->
                val exercise = exercisesById[item.exerciseId] ?: return@mapNotNull null
                EditorExercise(
                    exercise, item.note.orEmpty(), item.sets.map { EditorSet(nextKey++, it) }, maxOf(exercise.id), item.supersetGroup,
                    item.progressionKg?.typed().orEmpty()
                )
            }.let(editorSupersets::clean)
            val openAtStart = (if (rows.size <= ALL_OPEN_UP_TO) rows else rows.take(1)).map { it.exercise.id }.toSet()
            _uiState.update {
                it.copy(isLoading = false, name = template?.name.orEmpty(), exercises = rows, openIds = kept?.openIds ?: openAtStart)
            }
        }
    }

    private suspend fun maxOf(exerciseId: Int): Double? = getExerciseMaxUseCase.execute(exerciseId).first().kg

    fun onNameChange(name: String) = change { it.copy(name = name) }

    fun onPickerVisible(visible: Boolean) = _uiState.update { it.copy(isPickerVisible = visible) }

    /** An exercise can be in a template once: a workout has one card per exercise. */
    fun onAddExercise(exercise: Exercise) {
        onPickerVisible(false)
        if (_uiState.value.exercises.any { it.exercise.id == exercise.id }) return
        val firstSet = EditorSet(nextKey++, TemplateSet(repsMin = DEFAULT_REPS))
        change { it.copy(exercises = it.exercises + EditorExercise(exercise, sets = listOf(firstSet)), openIds = it.openIds + exercise.id) }
        viewModelScope.launch {
            val maxKg = maxOf(exercise.id)
            _uiState.update { it.copy(exercises = it.exercises.map { row -> if (row.exercise.id == exercise.id) row.copy(maxKg = maxKg) else row }) }
        }
    }

    fun onRemoveExercise(exerciseId: Int) = change { it.copy(exercises = editorSupersets.clean(it.exercises.filterNot { row -> row.exercise.id == exerciseId })) }

    /** [by] = -1 up, 1 down; a superset moves as one. */
    fun onMoveExercise(exerciseId: Int, by: Int) = changeOrder(exerciseId) { rows, index -> editorSupersets.move(rows, index, by) }

    fun onLinkWithNext(exerciseId: Int) = changeOrder(exerciseId, editorSupersets::linkWithNext)

    fun onUnlink(exerciseId: Int) = changeOrder(exerciseId, editorSupersets::unlink)

    private fun changeOrder(exerciseId: Int, edit: (List<EditorExercise>, Int) -> List<EditorExercise>) = change { state ->
        val index = state.exercises.indexOfFirst { it.exercise.id == exerciseId }
        if (index < 0) state else state.copy(exercises = edit(state.exercises, index))
    }

    fun onNoteChange(exerciseId: Int, note: String) = changeExercise(exerciseId) { it.copy(note = note) }

    fun onProgressionChange(exerciseId: Int, text: String) = changeExercise(exerciseId) { it.copy(progressionText = text) }

    fun onToggleOpen(exerciseId: Int) =
        _uiState.update { it.copy(openIds = if (exerciseId in it.openIds) it.openIds - exerciseId else it.openIds + exerciseId) }

    /** The new set is a copy of the last one. */
    fun onAddSet(exerciseId: Int) = changeExercise(exerciseId) { row ->
        row.copy(sets = row.sets + EditorSet(nextKey++, row.sets.lastOrNull()?.target ?: TemplateSet(repsMin = DEFAULT_REPS)))
    }

    fun onChangeSet(exerciseId: Int, key: Int, target: TemplateSet) = changeExercise(exerciseId) { row ->
        row.copy(sets = row.sets.map { if (it.key == key) it.copy(target = target) else it })
    }

    fun onDeleteSet(exerciseId: Int, key: Int) = changeExercise(exerciseId) { row -> row.copy(sets = row.sets.filterNot { it.key == key }) }

    fun onSave() {
        val state = _uiState.value
        if (!state.canSave) return
        _uiState.update { it.copy(isSaving = true) }
        val exercises = state.exercises.map { row ->
            TemplateExercise(row.exercise.id, row.exercise.name, row.note.trim().ifBlank { null }, row.sets.map { it.target }, row.supersetGroup, row.progressionKg)
        }
        viewModelScope.launch {
            if (state.isNew) templateRepository.saveTemplate(state.name.trim(), exercises)
            else templateRepository.updateTemplate(templateId, state.name.trim(), exercises)
            _uiState.update { it.copy(isDone = true) }
        }
    }

    private fun change(edit: (TemplateEditorUiState) -> TemplateEditorUiState) = _uiState.update { edit(it).copy(hasChanges = true) }

    private fun changeExercise(exerciseId: Int, edit: (EditorExercise) -> EditorExercise) = change { state ->
        state.copy(exercises = state.exercises.map { if (it.exercise.id == exerciseId) edit(it) else it })
    }

    private companion object {
        const val DEFAULT_REPS = 5
        /** With more exercises only the first is open at the start. */
        const val ALL_OPEN_UP_TO = 3
        const val DRAFT = "draft"
    }
}

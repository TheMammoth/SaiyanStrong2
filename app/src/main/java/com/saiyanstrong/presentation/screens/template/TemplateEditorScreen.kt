package com.saiyanstrong.presentation.screens.template

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.ExerciseCategory
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.model.TargetLoad
import com.saiyanstrong.domain.model.TemplateSet
import com.saiyanstrong.domain.model.weightStepKg
import com.saiyanstrong.domain.util.TargetWeightCalculator
import com.saiyanstrong.presentation.components.AddButton
import com.saiyanstrong.presentation.components.ArmorTextField
import com.saiyanstrong.presentation.components.ConfirmDialog
import com.saiyanstrong.presentation.components.MangaButton
import com.saiyanstrong.presentation.components.SaiyanSpacing
import com.saiyanstrong.presentation.components.ScreenHeader
import com.saiyanstrong.presentation.components.SecondaryButton
import com.saiyanstrong.presentation.components.isBigText
import com.saiyanstrong.presentation.screens.workout.ExercisePickerSheet
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.util.WeightFormatter

@Composable
fun TemplateEditorScreen(onClose: () -> Unit, viewModel: TemplateEditorViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    val onBack = { if (uiState.hasChanges) confirmDiscard = true else onClose() }

    LaunchedEffect(uiState.isDone) { if (uiState.isDone) onClose() }
    BackHandler(onBack = onBack)

    TemplateEditorContent(
        uiState = uiState, onBack = onBack, onNameChange = viewModel::onNameChange, onAddExercise = { viewModel.onPickerVisible(true) },
        onChangeSet = viewModel::onChangeSet, onDeleteSet = viewModel::onDeleteSet, onSave = viewModel::onSave,
        actionsOf = { id, onOpenSet ->
            EditorExerciseActions(
                onToggleOpen = { viewModel.onToggleOpen(id) }, onLinkWithNext = { viewModel.onLinkWithNext(id) }, onUnlink = { viewModel.onUnlink(id) },
                onMove = { viewModel.onMoveExercise(id, it) }, onRemove = { viewModel.onRemoveExercise(id) },
                onNoteChange = { viewModel.onNoteChange(id, it) }, onProgressionChange = { viewModel.onProgressionChange(id, it) },
                onAddSet = { viewModel.onAddSet(id) }, onOpenSet = onOpenSet, onDeleteSet = { viewModel.onDeleteSet(id, it) }
            )
        }
    )
    if (confirmDiscard) {
        ConfirmDialog(
            title = "Discard changes?", message = "The changes to this ${if (uiState.isProgramDay) "day" else "template"} will be lost.", confirmLabel = "Discard",
            onConfirm = onClose, onDismiss = { confirmDiscard = false }
        )
    }
    if (uiState.isPickerVisible) {
        val added = uiState.exercises.map { it.exercise.id }.toSet()
        ExercisePickerSheet(
            exercises = uiState.availableExercises.filterNot { it.id in added }, usage = uiState.exerciseUsage,
            onExerciseSelected = viewModel::onAddExercise, onDismiss = { viewModel.onPickerVisible(false) }
        )
    }
}

@Composable
private fun TemplateEditorContent(
    uiState: TemplateEditorUiState,
    onBack: () -> Unit = {},
    onNameChange: (String) -> Unit = {},
    onAddExercise: () -> Unit = {},
    onChangeSet: (Int, Int, TemplateSet) -> Unit = { _, _, _ -> },
    onDeleteSet: (Int, Int) -> Unit = { _, _ -> },
    onSave: () -> Unit = {},
    actionsOf: (exerciseId: Int, onOpenSet: (key: Int) -> Unit) -> EditorExerciseActions = { _, _ -> EditorExerciseActions() }
) {
    // The set whose sheet is open: exercise id and set key.
    var openSet by rememberSaveable { mutableStateOf<Pair<Int, Int>?>(null) }
    val listState = rememberLazyListState()
    val isBig = isBigText()

    Scaffold(
        containerColor = LocalManga.current.paper,
        bottomBar = {
            Row(
                Modifier.fillMaxWidth().padding(SaiyanSpacing.Screen).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // With big text it stands at the end of the list.
                if (!isBig) SecondaryButton("+ Exercise", onAddExercise, Modifier.weight(1f).fillMaxHeight(), enabled = !uiState.isLoading)
                MangaButton("Save", onSave, Modifier.weight(1.2f).fillMaxHeight(), enabled = uiState.canSave)
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding()) {
            ScreenHeader(title = if (uiState.isProgramDay) "Edit day" else if (uiState.isNew) "New template" else "Edit template", onBack = onBack)
            if (uiState.isLoading) return@Column
            // A new exercise is the last one: show it.
            var shownCount by rememberSaveable { mutableIntStateOf(uiState.exercises.size) }
            LaunchedEffect(uiState.exercises.size) {
                val isAdded = uiState.exercises.size > shownCount
                shownCount = uiState.exercises.size
                // The name is the first item.
                if (isAdded) listState.animateScrollToItem(uiState.exercises.size)
            }
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(horizontal = SaiyanSpacing.Screen, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item { ArmorTextField(uiState.name, onNameChange, if (uiState.isProgramDay) "Day name" else "Template name", Modifier.fillMaxWidth()) }
                itemsIndexed(uiState.exercises, key = { _, row -> row.exercise.id }) { index, row ->
                    val id = row.exercise.id
                    val options = editorSupersets.optionsAt(uiState.exercises, index)
                    val actions = actionsOf(id) { openSet = id to it }
                    if (id in uiState.openIds) EditorExercisePanel(
                        index + 1, row, uiState.isProgramDay, options, editedKey = openSet?.takeIf { it.first == id }?.second, actions
                    ) else ClosedEditorExercise(index + 1, row, options.isLinked, onOpen = actions.onToggleOpen)
                }
                if (isBig) item { AddButton("Exercise", onAddExercise, Modifier.fillMaxWidth()) }
            }
        }
    }

    openSet?.let { (exerciseId, key) ->
        val row = uiState.exercises.firstOrNull { it.exercise.id == exerciseId }
        val set = row?.sets?.firstOrNull { it.key == key }
        if (row != null && set != null) {
            SetTargetSheet(
                initial = set.target, exerciseName = row.exercise.name,
                hasOtherTopSet = row.sets.any { it.key != key && it.target.setType == SetType.TOP_SET },
                meaningOf = { row.meaningOf(key, it) },
                onSave = { onChangeSet(exerciseId, key, it); openSet = null },
                onDelete = { onDeleteSet(exerciseId, key); openSet = null },
                onDismiss = { openSet = null }
            )
        }
    }
}

/** The kg that the set [key] would get with [target], in words; null = nothing to explain. */
private fun EditorExercise.meaningOf(key: Int, target: TemplateSet): String? {
    val targets = sets.map { if (it.key == key) target else it.target }
    val kg = TargetWeightCalculator.weightsKg(targets, maxKg, exercise.weightStepKg)[sets.indexOfFirst { it.key == key }]
    return when (target.loadMode) {
        TargetLoad.NONE, TargetLoad.KG -> null
        TargetLoad.PERCENT, TargetLoad.RPE ->
            if (kg == null || maxKg == null) "No max yet, so the kg starts empty."
            else "About ${WeightFormatter.format(kg)} from your max of ${WeightFormatter.formatOneRm(maxKg)}"
        TargetLoad.TOP_SET_PERCENT -> kg?.let { "About ${WeightFormatter.format(it)} from the top set" }
    }
}

@PreviewLightDark
@Preview(name = "Big text", fontScale = 1.5f)
@Composable
private fun TemplateEditorPreview() {
    val squat = Exercise(1, "Squat (Barbell)", ExerciseCategory.SQUAT, emptyList(), emptyList(), "", "")
    SaiyanTheme {
        TemplateEditorContent(
            TemplateEditorUiState(
                isLoading = false, name = "Heavy squat", openIds = setOf(1),
                exercises = listOf(
                    EditorExercise(
                        squat, "Belt on the 3rd hole", maxKg = 200.0,
                        sets = listOf(
                            EditorSet(0, TemplateSet(SetType.TOP_SET, 3, loadMode = TargetLoad.RPE, targetRpe = 8f)),
                            EditorSet(1, TemplateSet(repsMin = 5, loadMode = TargetLoad.PERCENT, targetPercent = 80.0, restSec = 180))
                        )
                    ),
                    EditorExercise(
                        Exercise(2, "Deadlift (Barbell)", ExerciseCategory.HINGE, emptyList(), emptyList(), "", ""),
                        sets = List(3) { EditorSet(it + 2, TemplateSet(repsMin = 5)) }
                    )
                )
            )
        )
    }
}

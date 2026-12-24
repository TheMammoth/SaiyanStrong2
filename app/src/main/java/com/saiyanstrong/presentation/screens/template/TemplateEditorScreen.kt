package com.saiyanstrong.presentation.screens.template

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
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
import com.saiyanstrong.domain.util.Supersets
import com.saiyanstrong.domain.util.TargetWeightCalculator
import com.saiyanstrong.presentation.components.ArmorCard
import com.saiyanstrong.presentation.components.ArmorTextField
import com.saiyanstrong.presentation.components.toNumberOrNull
import com.saiyanstrong.presentation.components.ConfirmDialog
import com.saiyanstrong.presentation.components.SaiyanButton
import com.saiyanstrong.presentation.components.SaiyanSpacing
import com.saiyanstrong.presentation.components.ScreenHeader
import com.saiyanstrong.presentation.components.SecondaryButton
import com.saiyanstrong.presentation.components.SupersetLabel
import com.saiyanstrong.presentation.components.supersetBar
import com.saiyanstrong.presentation.screens.workout.ExercisePickerSheet
import com.saiyanstrong.presentation.screens.workout.SwipeToDeleteRow
import com.saiyanstrong.presentation.screens.workout.formatRestLabel
import com.saiyanstrong.presentation.screens.workout.summary
import com.saiyanstrong.presentation.theme.ArmorRaised
import com.saiyanstrong.presentation.theme.ChipShape
import com.saiyanstrong.presentation.theme.Danger
import com.saiyanstrong.presentation.theme.LocalSaiyanAccent
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.TextHigh
import com.saiyanstrong.presentation.theme.TextMuted
import com.saiyanstrong.presentation.theme.Void
import com.saiyanstrong.util.WeightFormatter

@Composable
fun TemplateEditorScreen(onClose: () -> Unit, viewModel: TemplateEditorViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var confirmDiscard by remember { mutableStateOf(false) }
    val onBack = { if (uiState.hasChanges) confirmDiscard = true else onClose() }

    LaunchedEffect(uiState.isDone) { if (uiState.isDone) onClose() }
    BackHandler(onBack = onBack)

    TemplateEditorContent(
        uiState = uiState, onBack = onBack, onNameChange = viewModel::onNameChange, onAddExercise = { viewModel.onPickerVisible(true) },
        onRemoveExercise = viewModel::onRemoveExercise, onMoveExercise = viewModel::onMoveExercise,
        onLinkWithNext = viewModel::onLinkWithNext, onUnlink = viewModel::onUnlink, onNoteChange = viewModel::onNoteChange,
        onProgressionChange = viewModel::onProgressionChange,
        onAddSet = viewModel::onAddSet, onChangeSet = viewModel::onChangeSet, onDeleteSet = viewModel::onDeleteSet, onSave = viewModel::onSave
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
    onRemoveExercise: (Int) -> Unit = {},
    onMoveExercise: (Int, Int) -> Unit = { _, _ -> },
    onLinkWithNext: (Int) -> Unit = {},
    onUnlink: (Int) -> Unit = {},
    onNoteChange: (Int, String) -> Unit = { _, _ -> },
    onProgressionChange: (Int, Double?) -> Unit = { _, _ -> },
    onAddSet: (Int) -> Unit = {},
    onChangeSet: (Int, Int, TemplateSet) -> Unit = { _, _, _ -> },
    onDeleteSet: (Int, Int) -> Unit = { _, _ -> },
    onSave: () -> Unit = {}
) {
    // The set whose sheet is open: exercise id and set key.
    var openSet by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    Scaffold(
        containerColor = Void,
        bottomBar = {
            SaiyanButton(onClick = onSave, enabled = uiState.canSave, modifier = Modifier.fillMaxWidth().padding(SaiyanSpacing.Screen)) {
                Text(if (uiState.isProgramDay) "Save day" else "Save template", style = SaiyanType.Heading)
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding()) {
            ScreenHeader(title = if (uiState.isProgramDay) "Edit day" else if (uiState.isNew) "New template" else "Edit template", onBack = onBack)
            LazyColumn(
                contentPadding = PaddingValues(horizontal = SaiyanSpacing.Screen, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item { ArmorTextField(uiState.name, onNameChange, if (uiState.isProgramDay) "Day name" else "Template name", Modifier.fillMaxWidth()) }
                itemsIndexed(uiState.exercises, key = { _, row -> row.exercise.id }) { index, row ->
                    val id = row.exercise.id
                    ExerciseCard(
                        row = row, isProgramDay = uiState.isProgramDay, options = editorSupersets.optionsAt(uiState.exercises, index),
                        onLinkWithNext = { onLinkWithNext(id) }, onUnlink = { onUnlink(id) },
                        onMove = { onMoveExercise(id, it) }, onRemove = { onRemoveExercise(id) }, onNoteChange = { onNoteChange(id, it) },
                        onProgressionChange = { onProgressionChange(id, it) },
                        onAddSet = { onAddSet(id) }, onOpenSet = { openSet = id to it }, onDeleteSet = { onDeleteSet(id, it) }
                    )
                }
                item { SecondaryButton("Add exercise", onClick = onAddExercise, modifier = Modifier.fillMaxWidth()) }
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
                onSave = { onChangeSet(exerciseId, key, it); openSet = null },
                onDelete = { onDeleteSet(exerciseId, key); openSet = null },
                onDismiss = { openSet = null }
            )
        }
    }
}

@Composable
private fun ExerciseCard(
    row: EditorExercise,
    isProgramDay: Boolean,
    options: Supersets.Options,
    onLinkWithNext: () -> Unit,
    onUnlink: () -> Unit,
    onMove: (Int) -> Unit,
    onRemove: () -> Unit,
    onNoteChange: (String) -> Unit,
    onProgressionChange: (Double?) -> Unit,
    onAddSet: () -> Unit,
    onOpenSet: (Int) -> Unit,
    onDeleteSet: (Int) -> Unit
) {
    val weights = TargetWeightCalculator.weightsKg(row.sets.map { it.target }, row.maxKg, row.exercise.weightStepKg)
    ArmorCard(Modifier.supersetBar(options.isLinked)) {
        if (options.isLinked) SupersetLabel()
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(row.exercise.name, style = SaiyanType.Heading, color = TextHigh, modifier = Modifier.weight(1f))
            IconButton(onClick = { onMove(-1) }, enabled = options.canMoveUp) {
                Icon(Icons.Default.KeyboardArrowUp, "Move up", tint = if (options.canMoveUp) TextHigh else TextMuted.copy(alpha = 0.3f))
            }
            IconButton(onClick = { onMove(1) }, enabled = options.canMoveDown) {
                Icon(Icons.Default.KeyboardArrowDown, "Move down", tint = if (options.canMoveDown) TextHigh else TextMuted.copy(alpha = 0.3f))
            }
            IconButton(onClick = onRemove) { Icon(Icons.Default.Delete, "Remove exercise", tint = Danger) }
        }
        if (row.sets.isEmpty()) {
            Text("No planned sets: it starts with one empty row.", style = SaiyanType.Small, color = TextMuted)
        }
        row.sets.forEachIndexed { index, set ->
            key(set.key) {
                SwipeToDeleteRow(onDelete = { onDeleteSet(set.key) }, modifier = Modifier.padding(vertical = 2.dp)) {
                    SetRow(index + 1, set.target, weights[index], onClick = { onOpenSet(set.key) })
                }
            }
        }
        TextButton(onClick = onAddSet, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text("+ Add set", style = SaiyanType.Body, color = LocalSaiyanAccent.current)
        }
        if (row.canProgress) ProgressionField(row.progressionKg, isProgramDay, onProgressionChange)
        ArmorTextField(row.note, onNoteChange, "Note", Modifier.fillMaxWidth(), singleLine = false)
        Row {
            if (options.canLinkNext) {
                TextButton(onClick = onLinkWithNext) { Text("Superset with next", style = SaiyanType.Small, color = LocalSaiyanAccent.current) }
            }
            if (options.isLinked) {
                TextButton(onClick = onUnlink) { Text("Remove from superset", style = SaiyanType.Small, color = TextMuted) }
            }
        }
    }
}

@Composable
private fun ProgressionField(progressionKg: Double?, isProgramDay: Boolean, onChange: (Double?) -> Unit) {
    var input by rememberSaveable { mutableStateOf(progressionKg?.typed().orEmpty()) }
    ArmorTextField(
        input, { input = it; onChange(it.toNumberOrNull()?.takeIf { kg -> kg > 0 && kg <= MAX_PROGRESSION_KG }) },
        "Add kg when all reps are done", Modifier.fillMaxWidth(), keyboardType = KeyboardType.Decimal
    )
    val hint = when {
        progressionKg == null && input.isNotBlank() -> "Type a number from 0 to ${WeightFormatter.format(MAX_PROGRESSION_KG)}. Now it's off."
        progressionKg == null -> "Empty = off."
        isProgramDay -> "Added while the program runs, on every day with this exercise and this setting. The plan here stays the same. " +
            "Kg you add with \"Copy week\" comes on top."
        else -> "The kg here goes up after a workout with all reps done at the planned kg. For a range, reach the top number."
    }
    Text(hint, style = SaiyanType.Small, color = TextMuted, modifier = Modifier.padding(top = 2.dp, bottom = 8.dp))
}

private const val MAX_PROGRESSION_KG = 50.0

@Composable
private fun SetRow(number: Int, target: TemplateSet, weightKg: Double?, onClick: () -> Unit) {
    // A kg target already shows its weight.
    val kg = when (target.loadMode) {
        TargetLoad.NONE, TargetLoad.KG -> null
        TargetLoad.PERCENT, TargetLoad.RPE -> weightKg?.let { "≈ ${WeightFormatter.format(it)}" } ?: "no max yet"
        TargetLoad.TOP_SET_PERCENT -> weightKg?.let { "≈ ${WeightFormatter.format(it)}" } ?: "from the top set"
    }
    val details = listOfNotNull(target.setType.label, kg, target.restSec?.let { "rest ${formatRestLabel(it)}" })
    Row(
        Modifier.fillMaxWidth().clip(ChipShape).background(ArmorRaised).clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("$number", style = SaiyanType.Body, color = TextMuted, modifier = Modifier.width(28.dp))
        Column(Modifier.weight(1f)) {
            Text(target.summary(), style = SaiyanType.Body, color = TextHigh)
            Text(details.joinToString(" · "), style = SaiyanType.Small, color = TextMuted)
        }
        Text("Edit", style = SaiyanType.Small, color = LocalSaiyanAccent.current)
    }
}

@PreviewLightDark
@Composable
private fun TemplateEditorPreview() {
    val squat = Exercise(1, "Squat (Barbell)", ExerciseCategory.SQUAT, emptyList(), emptyList(), "", "")
    SaiyanTheme {
        TemplateEditorContent(
            TemplateEditorUiState(
                isLoading = false, name = "Heavy squat",
                exercises = listOf(
                    EditorExercise(
                        squat, "Belt on the 3rd hole", maxKg = 200.0,
                        sets = listOf(
                            EditorSet(0, TemplateSet(SetType.TOP_SET, 3, loadMode = TargetLoad.RPE, targetRpe = 8f)),
                            EditorSet(1, TemplateSet(repsMin = 5, loadMode = TargetLoad.PERCENT, targetPercent = 80.0, restSec = 180))
                        )
                    )
                )
            )
        )
    }
}

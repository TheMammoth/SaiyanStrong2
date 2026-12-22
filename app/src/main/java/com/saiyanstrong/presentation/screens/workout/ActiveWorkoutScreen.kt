package com.saiyanstrong.presentation.screens.workout

import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.model.VideoAnalysisSummary
import com.saiyanstrong.presentation.components.AnalysisThumbnail
import com.saiyanstrong.presentation.components.SetTypeChip
import com.saiyanstrong.presentation.components.SetTypeSheet
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.ExerciseCategory
import com.saiyanstrong.domain.model.ExerciseLog
import com.saiyanstrong.domain.model.LoadSuggestion
import com.saiyanstrong.domain.model.MuscleGroup
import com.saiyanstrong.domain.model.SetLog
import com.saiyanstrong.domain.usecase.SuggestNextLoadUseCase
import com.saiyanstrong.presentation.components.ConfirmDialog
import com.saiyanstrong.presentation.components.RpeBottomSheet
import com.saiyanstrong.presentation.components.SetCell
import com.saiyanstrong.presentation.components.StepperRow
import com.saiyanstrong.presentation.components.SaiyanSpacing
import com.saiyanstrong.presentation.components.SecondaryButton
import com.saiyanstrong.presentation.theme.Armor
import com.saiyanstrong.presentation.theme.ArmorRaised
import com.saiyanstrong.presentation.theme.ArmorShape
import com.saiyanstrong.presentation.theme.ButtonShape
import com.saiyanstrong.presentation.theme.ChipShape
import com.saiyanstrong.presentation.theme.Danger
import com.saiyanstrong.presentation.theme.GiOrange
import com.saiyanstrong.presentation.theme.Hairline
import com.saiyanstrong.presentation.theme.LocalSaiyanAccent
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.TextHigh
import com.saiyanstrong.presentation.theme.TextMuted
import com.saiyanstrong.presentation.theme.Void
import com.saiyanstrong.util.WeightFormatter


private fun Double.fmtKg(): String = WeightFormatter.format(this).replace(" kg", "")

private fun LoadSuggestion.label(): String = when (this) {
    is LoadSuggestion.MoreWeight -> "Try ${targetWeightKg.fmtKg()} kg"
    is LoadSuggestion.MoreReps -> "Try $targetReps reps"
    LoadSuggestion.Hold -> "Hold this weight"
    LoadSuggestion.EaseOff -> "Ease off"
}

// ── Entry point ───────────────────────────────────────────────────────────────

@Composable
fun ActiveWorkoutScreen(
    onWorkoutFinished: (Long) -> Unit,
    onViewHistory: () -> Unit,
    onRecordBarPath: (exerciseId: Int, setIndex: Int, set: SetLog) -> Unit = { _, _, _ -> },
    onOpenAnalysis: (analysisId: Long) -> Unit = {},
    /** Results from the bar-path screen (see NavGraph), consumed once applied. */
    barPathLink: String? = null,
    barPathReps: String? = null,
    onBarPathLinkConsumed: () -> Unit = {},
    onBarPathRepsConsumed: () -> Unit = {},
    workoutViewModel: ActiveWorkoutViewModel = hiltViewModel()
) {
    LaunchedEffect(barPathLink) { barPathLink?.let { workoutViewModel.onBarPathLinked(it); onBarPathLinkConsumed() } }
    LaunchedEffect(barPathReps) { barPathReps?.let { workoutViewModel.onBarPathRepsUpdate(it); onBarPathRepsConsumed() } }
    val analysisSummaries by workoutViewModel.analysisSummaries.collectAsStateWithLifecycle()
    val uiState by workoutViewModel.uiState.collectAsStateWithLifecycle()
    val elapsedSeconds by workoutViewModel.elapsedSeconds.collectAsStateWithLifecycle()
    val defaultRestSeconds by workoutViewModel.defaultRestSeconds.collectAsStateWithLifecycle()
    LaunchedEffect(uiState.completedSessionId) { uiState.completedSessionId?.let(onWorkoutFinished) }
    ActiveWorkoutContent(
        uiState = uiState, elapsedSeconds = elapsedSeconds,
        restDurationSeconds = defaultRestSeconds,
        onViewHistory = onViewHistory,
        onAddExerciseClicked = workoutViewModel::onAddExerciseClicked,
        onExerciseSelected = workoutViewModel::onExerciseSelected,
        onExercisePickerDismissed = workoutViewModel::onExercisePickerDismissed,
        onAddSetClicked = workoutViewModel::onAddSetClicked,
        onLogSet = workoutViewModel::onLogSet,
        onEditSet = workoutViewModel::onEditSet,
        onDeleteSet = workoutViewModel::onDeleteSet,
        onSkipRest = workoutViewModel::onSkipRest,
        onAdjustRest = workoutViewModel::onAdjustRestTimer,
        onFinishWorkout = workoutViewModel::onFinishWorkout,
        onRemoveExercise = workoutViewModel::onRemoveExercise,
        onSetExerciseRestTimer = workoutViewModel::onSetExerciseRestTimer,
        onRecordBarPath = onRecordBarPath,
        analysisSummaries = analysisSummaries,
        onOpenAnalysis = onOpenAnalysis,
        onSetType = workoutViewModel::onSetType
    )
}

// ── Content (stateless) ───────────────────────────────────────────────────────

@Composable
internal fun ActiveWorkoutContent(
    uiState: ActiveWorkoutUiState,
    elapsedSeconds: Int = 0,
    restDurationSeconds: Int = 90,
    onViewHistory: () -> Unit,
    onAddExerciseClicked: () -> Unit,
    onExerciseSelected: (Exercise) -> Unit,
    onExercisePickerDismissed: () -> Unit,
    onAddSetClicked: (Int) -> Unit,
    onLogSet: (Int, Double, Int, Float?, Boolean) -> Unit,
    onEditSet: (Int, Int, Double, Int, Float?, Boolean) -> Unit = { _, _, _, _, _, _ -> },
    onDeleteSet: (Int, Int) -> Unit,
    onSkipRest: () -> Unit,
    onAdjustRest: (Int) -> Unit,
    onFinishWorkout: () -> Unit,
    onRemoveExercise: (Int) -> Unit = {},
    onSetExerciseRestTimer: (Int, Int?) -> Unit = { _, _ -> },
    onRecordBarPath: (exerciseId: Int, setIndex: Int, set: SetLog) -> Unit = { _, _, _ -> },
    analysisSummaries: Map<Long, VideoAnalysisSummary> = emptyMap(),
    onOpenAnalysis: (Long) -> Unit = {},
    onSetType: (Int, Int, SetType) -> Unit = { _, _, _ -> }
) {
    val totalSets = uiState.exerciseLogs.sumOf { it.sets.size }
    val totalVolumeKg = uiState.exerciseLogs.sumOf { log -> log.sets.sumOf { it.volumeKg } }
    val elapsed   = formatElapsed(elapsedSeconds)

    Scaffold(containerColor = Void) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {

            // ── Top bar: collapse · timer · finish ──────────────
            Row(
                Modifier.fillMaxWidth().background(Armor).padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onViewHistory) {
                    Icon(Icons.Default.ExpandMore, contentDescription = "Minimise", tint = TextHigh, modifier = Modifier.size(26.dp))
                }
                Spacer(Modifier.weight(1f))
                Text(elapsed, style = SaiyanType.Number, color = TextHigh)
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = onFinishWorkout,
                    shape = ButtonShape,
                    colors = ButtonDefaults.buttonColors(containerColor = GiOrange, contentColor = Void),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    modifier = Modifier.padding(end = 8.dp).height(40.dp)
                ) { Text("Finish", style = SaiyanType.Body.copy(fontWeight = FontWeight.Bold)) }
            }

            // ── Workout header ───────────────────────────────────
            val workoutTitle = remember { timeOfDayWorkoutTitle() }
            Column(Modifier.fillMaxWidth().background(Armor).padding(horizontal = 16.dp).padding(bottom = 12.dp)) {
                Text(workoutTitle.uppercase(), style = SaiyanType.Title, color = TextHigh)
                Text(
                    if (totalSets == 0) "Add an exercise to begin"
                    else "${if (totalSets == 1) "1 set" else "$totalSets sets"}, ${WeightFormatter.formatVolume(totalVolumeKg)} lifted",
                    style = SaiyanType.Small, color = TextMuted
                )
            }

            // ── Exercise list ────────────────────────────────────
            LazyColumn(
                Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(SaiyanSpacing.Gap),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(uiState.exerciseLogs, key = { it.exercise.id }) { log ->
                    ExerciseLogCard(
                        exerciseLog = log,
                        previousSets = uiState.previousPerformance[log.exercise.id] ?: emptyList(),
                        pendingCount = uiState.pendingSetCounts[log.exercise.id] ?: 0,
                        restTimerSecondsRemaining = if (log.exercise.id == uiState.restTimerForExerciseId)
                            uiState.restTimerSecondsRemaining else null,
                        restTimerTotalSeconds = uiState.restTimerTotalSeconds,
                        restLabel = formatRestLabel(log.exercise.restTimerSec ?: restDurationSeconds),
                        defaultRestSeconds = restDurationSeconds,
                        onAddSetClicked = { onAddSetClicked(log.exercise.id) },
                        onLogSet = { kg, reps, rpe, fail -> onLogSet(log.exercise.id, kg, reps, rpe, fail) },
                        onEditSet = { idx, kg, reps, rpe, fail -> onEditSet(log.exercise.id, idx, kg, reps, rpe, fail) },
                        onDeleteSet = { idx -> onDeleteSet(log.exercise.id, idx) },
                        onSkipRest = onSkipRest,
                        onAdjustRest = onAdjustRest,
                        onRemoveExercise = { onRemoveExercise(log.exercise.id) },
                        onSetRestTimer = { seconds -> onSetExerciseRestTimer(log.exercise.id, seconds) },
                        onRecordBarPath = {
                            log.sets.lastOrNull()?.let { onRecordBarPath(log.exercise.id, log.sets.lastIndex, it) }
                        },
                        analysisSummaries = analysisSummaries,
                        onOpenAnalysis = onOpenAnalysis,
                        onSetType = { idx, type -> onSetType(log.exercise.id, idx, type) }
                    )
                }
                item {
                    SecondaryButton("Add exercise", onClick = onAddExerciseClicked, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
                }
            }
        }
    }

    if (uiState.isExercisePickerVisible) {
        ExercisePickerSheet(
            exercises = uiState.availableExercises,
            usageCounts = uiState.exerciseUsageCounts,
            onExerciseSelected = onExerciseSelected,
            onDismiss = onExercisePickerDismissed
        )
    }
}

// ── Exercise log card ─────────────────────────────────────────────────────────

@Composable
internal fun ExerciseLogCard(
    exerciseLog: ExerciseLog,
    previousSets: List<SetLog> = emptyList(),
    pendingCount: Int = 0,
    restTimerSecondsRemaining: Int? = null,
    restTimerTotalSeconds: Int = 90,
    restLabel: String = "1:30",
    defaultRestSeconds: Int = 90,
    onAddSetClicked: () -> Unit = {},
    onLogSet: (Double, Int, Float?, Boolean) -> Unit = { _, _, _, _ -> },
    onEditSet: (Int, Double, Int, Float?, Boolean) -> Unit = { _, _, _, _, _ -> },
    onDeleteSet: (Int) -> Unit = {},
    onSkipRest: () -> Unit = {},
    onAdjustRest: (Int) -> Unit = {},
    onRemoveExercise: () -> Unit = {},
    onSetRestTimer: (Int?) -> Unit = {},
    onRecordBarPath: () -> Unit = {},
    analysisSummaries: Map<Long, VideoAnalysisSummary> = emptyMap(),
    onOpenAnalysis: (Long) -> Unit = {},
    onSetType: (Int, SetType) -> Unit = { _, _ -> }
) {
    val lastWeight = exerciseLog.sets.lastOrNull()?.weightKg ?: 60.0
    val lastReps   = exerciseLog.sets.lastOrNull()?.reps ?: 5
    val stepKg = if (exerciseLog.exercise.name.contains("Dumbbell", true) ||
        exerciseLog.exercise.name.contains("Kettlebell", true)) 2.0 else 2.5

    var showMenu by remember { mutableStateOf(false) }
    var showRemoveConfirm by remember { mutableStateOf(false) }
    var showRestDialog by remember { mutableStateOf(false) }

    val accent = LocalSaiyanAccent.current
    Column(
        Modifier.fillMaxWidth()
            .clip(ArmorShape)
            .background(Armor)
            .border(1.dp, if (pendingCount > 0) accent.copy(alpha = 0.55f) else Hairline, ArmorShape)
    ) {
        // Exercise header
        Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text(exerciseLog.exercise.name, style = SaiyanType.Heading, color = TextHigh, modifier = Modifier.weight(1f))
            Box {
                IconButton(onClick = { showMenu = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Exercise options", tint = TextMuted)
                }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }, containerColor = ArmorRaised) {
                    DropdownMenuItem(
                        text = { Text("Rest timer ($restLabel)", style = SaiyanType.Body) },
                        leadingIcon = { Icon(Icons.Default.Timer, null, tint = GiOrange, modifier = Modifier.size(20.dp)) },
                        onClick = { showMenu = false; showRestDialog = true }
                    )
                    if (exerciseLog.sets.isNotEmpty()) {
                        DropdownMenuItem(
                            text = { Text("Record bar speed (set ${exerciseLog.sets.size})", style = SaiyanType.Body) },
                            leadingIcon = { Icon(Icons.Default.Videocam, null, tint = accent, modifier = Modifier.size(20.dp)) },
                            onClick = { showMenu = false; onRecordBarPath() }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Remove exercise", style = SaiyanType.Body, color = Danger) },
                        leadingIcon = { Icon(Icons.Default.Delete, null, tint = Danger, modifier = Modifier.size(20.dp)) },
                        onClick = { showMenu = false; showRemoveConfirm = true }
                    )
                }
            }
        }

        if (showRemoveConfirm) {
            ConfirmDialog(
                title = "Remove exercise?",
                message = "${exerciseLog.exercise.name} and its ${exerciseLog.sets.size} logged set${if (exerciseLog.sets.size != 1) "s" else ""} will be removed from this workout.",
                confirmLabel = "Remove",
                onConfirm = onRemoveExercise,
                onDismiss = { showRemoveConfirm = false }
            )
        }

        if (showRestDialog) {
            RestTimerDialog(
                exerciseName = exerciseLog.exercise.name,
                currentSeconds = exerciseLog.exercise.restTimerSec,
                defaultSeconds = defaultRestSeconds,
                onSave = { seconds -> onSetRestTimer(seconds) },
                onDismiss = { showRestDialog = false }
            )
        }

        // Column headers
        if (exerciseLog.sets.isNotEmpty() || pendingCount > 0) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 4.dp)) {
                Text("Set",      style = SaiyanType.Small, color = TextMuted, modifier = Modifier.width(32.dp))
                Text("Previous", style = SaiyanType.Small, color = TextMuted, modifier = Modifier.weight(1.2f))
                Text("kg",       style = SaiyanType.Small, color = TextMuted, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                Text("Reps",     style = SaiyanType.Small, color = TextMuted, modifier = Modifier.weight(0.8f), textAlign = TextAlign.Center)
                Spacer(Modifier.width(44.dp))
            }
        }

        // Completed sets
        exerciseLog.sets.forEachIndexed { idx, set ->
            CompletedSetRow(
                set = set, setIndex = idx,
                previousSet = previousSets.getOrNull(idx),
                stepKg = stepKg,
                onEdit = { kg, reps, rpe, fail -> onEditSet(idx, kg, reps, rpe, fail) },
                onDelete = { onDeleteSet(idx) },
                analysis = set.analysisId?.let { analysisSummaries[it] },
                onOpenAnalysis = onOpenAnalysis,
                onSetType = { type -> onSetType(idx, type) },
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 1.dp)
            )
            when {
                idx < exerciseLog.sets.size - 1 -> RestLabel(restLabel)
                restTimerSecondsRemaining != null ->
                    RestTimerBar(restTimerSecondsRemaining, restTimerTotalSeconds,
                        onSkipRest = onSkipRest, onAdjust = onAdjustRest,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                pendingCount > 0 -> RestLabel(restLabel)
            }
        }

        // Pending sets
        repeat(pendingCount) { pendingIdx ->
            if (pendingIdx > 0) RestLabel(restLabel)
            PendingSetRow(
                setNumber = exerciseLog.sets.size + pendingIdx + 1,
                previousSet = previousSets.getOrNull(exerciseLog.sets.size + pendingIdx),
                initialWeightKg = lastWeight,
                initialReps = lastReps,
                stepKg = stepKg,
                onLogSet = onLogSet,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 1.dp)
            )
        }

        // ADD SET
        Column(Modifier.fillMaxWidth().padding(bottom = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            TextButton(onClick = onAddSetClicked) {
                Text("+ Add set", style = SaiyanType.Body.copy(fontWeight = FontWeight.SemiBold), color = accent)
            }
        }
    }
}

// ── Completed set row ─────────────────────────────────────────────────────────

@Composable
private fun CompletedSetRow(
    set: SetLog,
    setIndex: Int,
    previousSet: SetLog?,
    stepKg: Double = 2.5,
    onEdit: (Double, Int, Float?, Boolean) -> Unit,
    onDelete: () -> Unit,
    analysis: VideoAnalysisSummary? = null,
    onOpenAnalysis: (Long) -> Unit = {},
    onSetType: (SetType) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showSetTypeSheet by remember { mutableStateOf(false) }
    if (showSetTypeSheet) {
        SetTypeSheet(
            current = set.setType,
            onSelect = { onSetType(it); showSetTypeSheet = false },
            onDismiss = { showSetTypeSheet = false }
        )
    }
    var kgTfv    by remember(set.id, setIndex) { mutableStateOf(TextFieldValue(set.weightKg.fmtKg())) }
    var repsTfv  by remember(set.id, setIndex) { mutableStateOf(TextFieldValue("${set.reps}")) }
    var editFail by remember(set.id, setIndex) { mutableStateOf(set.isFailure) }
    var editRpe  by remember(set.id, setIndex) { mutableStateOf(set.rpe) }
    var focusedCell by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showRpeSheet by remember { mutableStateOf(false) }
    val kgFocus   = remember { FocusRequester() }
    val repsFocus = remember { FocusRequester() }
    val focusMgr  = LocalFocusManager.current

    val prevText = previousSet?.let {
        "${it.weightKg.fmtKg()} × ${it.reps}${if (it.isFailure) " [F]" else ""}"
    } ?: "—"
    val suggestion = remember(previousSet, stepKg) {
        previousSet?.let { SuggestNextLoadUseCase().execute(it, stepKg) }
    }

    fun confirm() {
        val kg = kgTfv.text.toDoubleOrNull() ?: set.weightKg
        val r  = repsTfv.text.toIntOrNull()  ?: set.reps
        onEdit(kg, r, editRpe, editFail)
        focusMgr.clearFocus()
    }

    if (showDeleteConfirm) {
        ConfirmDialog(
            title = "Delete set ${set.setNumber}?",
            message = "${set.weightKg.fmtKg()} kg × ${set.reps} will be removed.",
            onConfirm = onDelete,
            onDismiss = { showDeleteConfirm = false }
        )
    }

    if (showRpeSheet) {
        RpeBottomSheet(
            currentRpe = editRpe,
            onSelect = { value ->
                editRpe = value
                onEdit(kgTfv.text.toDoubleOrNull() ?: set.weightKg, repsTfv.text.toIntOrNull() ?: set.reps, value, editFail)
                showRpeSheet = false
            },
            onDismiss = { showRpeSheet = false }
        )
    }

    val accent = LocalSaiyanAccent.current
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth()
                .clip(ChipShape)
                .background(accent.copy(alpha = 0.10f))
                .pointerInput(Unit) { detectTapGestures(onLongPress = { showDeleteConfirm = true }) }
                .padding(vertical = 6.dp, horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // SET — tap to toggle failure
            Text(
                if (editFail) "F" else "${set.setNumber}",
                style = SaiyanType.Body.copy(fontWeight = FontWeight.Bold),
                color = if (editFail) Danger else TextHigh,
                modifier = Modifier.width(32.dp).clickable {
                    val f = !editFail; editFail = f
                    onEdit(kgTfv.text.toDoubleOrNull() ?: set.weightKg, repsTfv.text.toIntOrNull() ?: set.reps, editRpe, f)
                }
            )
            Column(Modifier.weight(1.2f)) {
                Text(prevText, style = SaiyanType.Small, color = TextMuted)
                suggestion?.let { Text(it.label(), style = SaiyanType.Small, color = accent) }
            }
            SetCell(
                value = kgTfv, onValueChange = { kgTfv = it },
                keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next,
                onImeAction = { repsFocus.requestFocus() },
                focusRequester = kgFocus,
                onFocusChanged = { if (it) focusedCell = "kg" else if (focusedCell == "kg") focusedCell = null },
                modifier = Modifier.weight(1f)
            )
            SetCell(
                value = repsTfv, onValueChange = { repsTfv = it },
                keyboardType = KeyboardType.Number, imeAction = ImeAction.Done,
                onImeAction = { confirm() },
                focusRequester = repsFocus,
                onFocusChanged = { if (it) focusedCell = "reps" else if (focusedCell == "reps") focusedCell = null },
                modifier = Modifier.weight(0.8f)
            )
            // ✓ visual only
            Box(
                Modifier.width(44.dp).height(36.dp).clip(ChipShape).background(accent),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Default.Check, contentDescription = "Logged", tint = Void, modifier = Modifier.size(20.dp)) }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            RpeChip(rpe = editRpe, onClick = { showRpeSheet = true })
            SetTypeChip(set.setType, onClick = { showSetTypeSheet = true }, modifier = Modifier.padding(start = 8.dp, top = 2.dp))
            Spacer(Modifier.weight(1f))
            analysis?.let {
                AnalysisThumbnail(it.thumbnailPath, it.isPr, onClick = { onOpenAnalysis(it.id) }, modifier = Modifier.padding(top = 3.dp, end = 4.dp))
            }
        }

        when (focusedCell) {
            "kg" -> StepperRow(stepLabel = stepKg.fmtKg(), onStep = { direction ->
                val kg = ((kgTfv.text.toDoubleOrNull() ?: set.weightKg) + direction * stepKg).coerceAtLeast(0.0)
                kgTfv = TextFieldValue(kg.fmtKg())
                onEdit(kg, repsTfv.text.toIntOrNull() ?: set.reps, editRpe, editFail)
            })
            "reps" -> StepperRow(stepLabel = "1", onStep = { direction ->
                val reps = ((repsTfv.text.toIntOrNull() ?: set.reps) + direction).coerceAtLeast(1)
                repsTfv = TextFieldValue("$reps")
                onEdit(kgTfv.text.toDoubleOrNull() ?: set.weightKg, reps, editRpe, editFail)
            })
        }
    }
}

// ── Pending set row ───────────────────────────────────────────────────────────

@Composable
private fun PendingSetRow(
    setNumber: Int,
    previousSet: SetLog?,
    initialWeightKg: Double,
    initialReps: Int,
    stepKg: Double = 2.5,
    onLogSet: (Double, Int, Float?, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var kgTfv     by remember { mutableStateOf(TextFieldValue(initialWeightKg.fmtKg())) }
    var repsTfv   by remember { mutableStateOf(TextFieldValue("$initialReps")) }
    var isFailure by remember { mutableStateOf(false) }
    var rpe       by remember { mutableStateOf<Float?>(null) }
    var focusedCell by remember { mutableStateOf<String?>(null) }
    var showRpeSheet by remember { mutableStateOf(false) }
    val kgFocus   = remember { FocusRequester() }
    val repsFocus = remember { FocusRequester() }
    val focusMgr  = LocalFocusManager.current

    val prevText = previousSet?.let { "${it.weightKg.fmtKg()} × ${it.reps}" } ?: "—"
    val suggestion = remember(previousSet, stepKg) {
        previousSet?.let { SuggestNextLoadUseCase().execute(it, stepKg) }
    }

    fun logSet() {
        val kg = (kgTfv.text.toDoubleOrNull() ?: initialWeightKg).coerceAtLeast(0.0)
        val r  = (repsTfv.text.toIntOrNull()  ?: initialReps).coerceAtLeast(1)
        onLogSet(kg, r, rpe, isFailure)
        focusMgr.clearFocus()
    }

    if (showRpeSheet) {
        RpeBottomSheet(
            currentRpe = rpe,
            onSelect = { value -> rpe = value; showRpeSheet = false },
            onDismiss = { showRpeSheet = false }
        )
    }

    val accent = LocalSaiyanAccent.current
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth()
                .clip(ChipShape)
                .background(ArmorRaised)
                .border(1.dp, Hairline, ChipShape)
                .padding(vertical = 6.dp, horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // SET — tap to toggle failure
            Text(
                if (isFailure) "F" else "$setNumber",
                style = SaiyanType.Body.copy(fontWeight = FontWeight.Bold),
                color = if (isFailure) Danger else TextMuted,
                modifier = Modifier.width(32.dp).clickable { isFailure = !isFailure }
            )
            Column(Modifier.weight(1.2f)) {
                Text(prevText, style = SaiyanType.Small, color = TextMuted)
                suggestion?.let { Text(it.label(), style = SaiyanType.Small, color = accent) }
            }
            SetCell(
                value = kgTfv, onValueChange = { kgTfv = it },
                keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next,
                onImeAction = { repsFocus.requestFocus() },
                focusRequester = kgFocus,
                onFocusChanged = { if (it) focusedCell = "kg" else if (focusedCell == "kg") focusedCell = null },
                modifier = Modifier.weight(1f)
            )
            SetCell(
                value = repsTfv, onValueChange = { repsTfv = it },
                keyboardType = KeyboardType.Number, imeAction = ImeAction.Done,
                onImeAction = { logSet() },
                focusRequester = repsFocus,
                onFocusChanged = { if (it) focusedCell = "reps" else if (focusedCell == "reps") focusedCell = null },
                modifier = Modifier.weight(0.8f)
            )
            // ✓ — logs the set
            Box(
                Modifier.width(44.dp).height(36.dp)
                    .clip(ChipShape)
                    .border(1.5.dp, accent, ChipShape)
                    .clickable { logSet() },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Default.Check, contentDescription = "Log set", tint = accent, modifier = Modifier.size(20.dp)) }
        }

        RpeChip(rpe = rpe, onClick = { showRpeSheet = true })

        when (focusedCell) {
            "kg" -> StepperRow(stepLabel = stepKg.fmtKg(), onStep = { direction ->
                val kg = ((kgTfv.text.toDoubleOrNull() ?: initialWeightKg) + direction * stepKg).coerceAtLeast(0.0)
                kgTfv = TextFieldValue(kg.fmtKg())
            })
            "reps" -> StepperRow(stepLabel = "1", onStep = { direction ->
                val reps = ((repsTfv.text.toIntOrNull() ?: initialReps) + direction).coerceAtLeast(1)
                repsTfv = TextFieldValue("$reps")
            })
        }
    }
}

// ── RPE chip (tap to open RpeBottomSheet) ────────────────────────────────────

@Composable
private fun RpeChip(rpe: Float?, onClick: () -> Unit) {
    val label = rpe?.let { if (it == it.toInt().toFloat()) "RPE ${it.toInt()}" else "RPE $it" } ?: "+ RPE"
    Text(
        label,
        style = SaiyanType.Small,
        color = if (rpe != null) LocalSaiyanAccent.current else TextMuted,
        modifier = Modifier.padding(start = 32.dp).clip(ChipShape).clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = 4.dp)
    )
}

// ── Rest timer bar ────────────────────────────────────────────────────────────

@Composable
private fun RestTimerBar(
    secondsRemaining: Int,
    totalSeconds: Int,
    onSkipRest: () -> Unit,
    onAdjust: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val fraction = secondsRemaining.toFloat() / totalSeconds.coerceAtLeast(1)
    Column(modifier.fillMaxWidth()) {
        // Slim draining bar with the countdown centered on top (Strong-style)
        Box(
            Modifier.fillMaxWidth().height(40.dp)
                .clip(ButtonShape)
                .background(ArmorRaised)
                .border(1.dp, GiOrange.copy(alpha = 0.6f), ButtonShape)
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fraction.coerceIn(0f, 1f))
                    .background(GiOrange)
            )
            Text(
                "Rest ${formatElapsed(secondsRemaining)}",
                style = SaiyanType.Body.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                color = if (fraction > 0.45f) Void else GiOrange,
                modifier = Modifier.align(Alignment.Center)
            )
        }
        Row(Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { onAdjust(-30) }) { Text("−30 s", style = SaiyanType.Body, color = GiOrange) }
            TextButton(onClick = { onAdjust(30) })  { Text("+30 s", style = SaiyanType.Body, color = GiOrange) }
            TextButton(onClick = onSkipRest)        { Text("Skip", style = SaiyanType.Body.copy(fontWeight = FontWeight.Bold), color = GiOrange) }
        }
    }
}

// ── Per-exercise rest timer dialog ───────────────────────────────────────────

@Composable
private fun RestTimerDialog(
    exerciseName: String,
    currentSeconds: Int?,
    defaultSeconds: Int,
    onSave: (Int?) -> Unit,
    onDismiss: () -> Unit
) {
    var seconds by remember { mutableStateOf(currentSeconds ?: defaultSeconds) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Armor,
        titleContentColor = TextHigh,
        title = { Text("REST TIMER", style = SaiyanType.Title) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text(exerciseName, style = SaiyanType.Heading, color = TextHigh)
                Row(
                    Modifier.padding(top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    TextButton(onClick = { seconds = (seconds - 15).coerceAtLeast(10) }) {
                        Text("−15 s", style = SaiyanType.Body, color = GiOrange)
                    }
                    Text(
                        formatRestLabel(seconds),
                        style = SaiyanType.Number.copy(fontSize = 30.sp), color = TextHigh,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    TextButton(onClick = { seconds = (seconds + 15).coerceAtMost(600) }) {
                        Text("+15 s", style = SaiyanType.Body, color = GiOrange)
                    }
                }
                Text(
                    "Default ${formatRestLabel(defaultSeconds)}, set in Settings",
                    style = SaiyanType.Small, color = TextMuted,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(seconds); onDismiss() }) {
                Text("Save", style = SaiyanType.Body.copy(fontWeight = FontWeight.Bold), color = GiOrange)
            }
        },
        dismissButton = {
            TextButton(onClick = { onSave(null); onDismiss() }) {
                Text("Use default", style = SaiyanType.Body, color = TextMuted)
            }
        }
    )
}

// ── Helpers ───────────────────────────────────────────────────────────────────

@Composable
private fun RestLabel(label: String) =
    Text("Rest $label", style = SaiyanType.Small, color = TextMuted,
        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp))

private fun formatElapsed(totalSeconds: Int): String {
    val h = totalSeconds / 3600; val m = (totalSeconds % 3600) / 60; val s = totalSeconds % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

private fun formatRestLabel(seconds: Int): String {
    val m = seconds / 60; val s = seconds % 60
    return if (s == 0) "$m:00" else "%d:%02d".format(m, s)
}

private fun timeOfDayWorkoutTitle(): String {
    val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
    return when {
        hour < 5   -> "Night workout"
        hour < 12  -> "Morning workout"
        hour < 17  -> "Afternoon workout"
        else       -> "Evening workout"
    }
}

// ── Previews ─────────────────────────────────────────────────────────────────

@Preview(showBackground = true, backgroundColor = 0xFF14080B)
@Composable
internal fun ActiveWorkoutEmptyPreview() {
    SaiyanTheme {
        ActiveWorkoutContent(
            uiState = ActiveWorkoutUiState(), elapsedSeconds = 42,
            onViewHistory = {}, onAddExerciseClicked = {}, onExerciseSelected = {},
            onExercisePickerDismissed = {}, onAddSetClicked = {},
            onLogSet = { _, _, _, _, _ -> }, onDeleteSet = { _, _ -> },
            onSkipRest = {}, onAdjustRest = {}, onFinishWorkout = {}
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF14080B)
@Composable
internal fun ActiveWorkoutWithSetsPreview() {
    val ex = Exercise(1, "Deadlift (Barbell)", ExerciseCategory.HINGE, listOf(MuscleGroup.ERECTOR_SPINAE), emptyList(), "", "")
    val log = ExerciseLog(1, ex, listOf(SetLog(1, 1, 150.0, 2), SetLog(2, 2, 160.0, 3)), 0)
    SaiyanTheme {
        ActiveWorkoutContent(
            uiState = ActiveWorkoutUiState(
                exerciseLogs = listOf(log),
                previousPerformance = mapOf(1 to listOf(SetLog(0, 1, 140.0, 3), SetLog(0, 2, 150.0, 3))),
                restTimerForExerciseId = 1, restTimerSecondsRemaining = 238,
                pendingSetCounts = mapOf(1 to 1)
            ),
            elapsedSeconds = 610,
            onViewHistory = {}, onAddExerciseClicked = {}, onExerciseSelected = {},
            onExercisePickerDismissed = {}, onAddSetClicked = {},
            onLogSet = { _, _, _, _, _ -> }, onDeleteSet = { _, _ -> },
            onSkipRest = {}, onAdjustRest = {}, onFinishWorkout = {}
        )
    }
}

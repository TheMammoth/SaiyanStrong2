package com.saiyanstrong.presentation.screens.workout

import androidx.compose.foundation.BorderStroke
import com.saiyanstrong.presentation.theme.LocalManga
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.ExerciseCategory
import com.saiyanstrong.domain.model.ExerciseLog
import com.saiyanstrong.domain.model.LiftStyle
import com.saiyanstrong.domain.model.LoadSuggestion
import com.saiyanstrong.domain.model.MuscleGroup
import com.saiyanstrong.domain.model.SetLog
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.model.VideoAnalysisSummary
import com.saiyanstrong.domain.util.WorkContext
import com.saiyanstrong.domain.util.WorkSummary
import com.saiyanstrong.presentation.components.SaiyanSpacing
import com.saiyanstrong.presentation.components.SecondaryButton
import com.saiyanstrong.presentation.components.missingSetsNote
import com.saiyanstrong.presentation.theme.Armor
import com.saiyanstrong.presentation.theme.ButtonShape
import com.saiyanstrong.presentation.theme.GiOrange
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.TextHigh
import com.saiyanstrong.presentation.theme.TextMuted
import com.saiyanstrong.presentation.theme.Void
import com.saiyanstrong.util.WeightFormatter
import com.saiyanstrong.util.WorkFormatter

internal fun Double.fmtKg(): String = WeightFormatter.format(this).replace(" kg", "")

internal fun LoadSuggestion.label(): String = when (this) {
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
    val liftStyles by workoutViewModel.liftStyles.collectAsStateWithLifecycle()
    val workContext by workoutViewModel.workContext.collectAsStateWithLifecycle()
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
        onUndoDelete = workoutViewModel::onUndoDelete,
        onDeleteCommitted = workoutViewModel::onDeleteCommitted,
        onRemovePendingSet = workoutViewModel::onRemovePendingSet,
        onSkipRest = workoutViewModel::onSkipRest,
        onAdjustRest = workoutViewModel::onAdjustRestTimer,
        onFinishWorkout = workoutViewModel::onFinishWorkout,
        onRemoveExercise = workoutViewModel::onRemoveExercise,
        onSetExerciseRestTimer = workoutViewModel::onSetExerciseRestTimer,
        onRecordBarPath = onRecordBarPath,
        analysisSummaries = analysisSummaries,
        onOpenAnalysis = onOpenAnalysis,
        onSetType = workoutViewModel::onSetType,
        workContext = workContext,
        liftStyles = liftStyles,
        onSetStyle = workoutViewModel::onSetStyle,
        onMoveExercise = workoutViewModel::onMoveExercise,
        onReplaceExercise = workoutViewModel::onReplaceExercise,
        onLinkWithNext = workoutViewModel::onLinkWithNext,
        onUnlink = workoutViewModel::onUnlink,
        onSaveNote = workoutViewModel::onSaveNote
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
    onLogSet: (Int, Double, Int, Float?, Boolean, SetType, Int?) -> Unit,
    onEditSet: (Int, Int, Double, Int, Float?, Boolean) -> Unit = { _, _, _, _, _, _ -> },
    onDeleteSet: (Int, Int) -> Unit,
    onUndoDelete: () -> Unit = {},
    onDeleteCommitted: () -> Unit = {},
    onRemovePendingSet: (Int, Int?) -> Unit = { _, _ -> },
    onSkipRest: () -> Unit,
    onAdjustRest: (Int) -> Unit,
    onFinishWorkout: () -> Unit,
    onRemoveExercise: (Int) -> Unit = {},
    onSetExerciseRestTimer: (Int, Int?) -> Unit = { _, _ -> },
    onRecordBarPath: (exerciseId: Int, setIndex: Int, set: SetLog) -> Unit = { _, _, _ -> },
    analysisSummaries: Map<Long, VideoAnalysisSummary> = emptyMap(),
    onOpenAnalysis: (Long) -> Unit = {},
    onSetType: (Int, Int, SetType) -> Unit = { _, _, _ -> },
    workContext: WorkContext? = null,
    liftStyles: Map<Int, List<LiftStyle>> = emptyMap(),
    onSetStyle: (Int, Int, Long?) -> Unit = { _, _, _ -> },
    onMoveExercise: (Int, Int) -> Unit = { _, _ -> },
    onReplaceExercise: (Int) -> Unit = {},
    onLinkWithNext: (Int) -> Unit = {},
    onUnlink: (Int) -> Unit = {},
    onSaveNote: (Int, String) -> Unit = { _, _ -> }
) {
    val totalSets = uiState.exerciseLogs.sumOf { it.sets.size }
    val totalVolumeKg = uiState.exerciseLogs.sumOf { log -> log.sets.sumOf { it.volumeKg } }
    val work = remember(uiState.exerciseLogs, workContext) { workContext?.let { WorkSummary.of(uiState.exerciseLogs, it) } }
    val elapsed   = formatElapsed(elapsedSeconds)

    // Swipe-deleted set → "Set 3 deleted · Undo". No Undo before the bar goes → delete is final.
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(uiState.deletedSet) {
        val deleted = uiState.deletedSet ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = "Set ${deleted.index + 1} deleted", actionLabel = "Undo", duration = SnackbarDuration.Short
        )
        if (result == SnackbarResult.ActionPerformed) onUndoDelete() else onDeleteCommitted()
    }

    Scaffold(
        containerColor = Void,
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
                Snackbar(snackbarData = data, containerColor = LocalManga.current.ink, contentColor = LocalManga.current.onInk, actionColor = LocalManga.current.onInk)
            }
        }
    ) { padding ->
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
                Text(elapsed, style = SaiyanType.MovingNumber, color = TextHigh)
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = onFinishWorkout,
                    shape = ButtonShape,
                    colors = ButtonDefaults.buttonColors(containerColor = GiOrange, contentColor = LocalManga.current.onRed),
                    border = BorderStroke(3.dp, TextHigh),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    modifier = Modifier.padding(end = 8.dp).height(48.dp)
                ) { Text("Finish", style = SaiyanType.Body.copy(fontWeight = FontWeight.Bold)) }
            }

            // ── Workout header ───────────────────────────────────
            val workoutTitle = remember { timeOfDayWorkoutTitle() }
            Column(Modifier.fillMaxWidth().background(Armor).padding(horizontal = 16.dp).padding(bottom = 12.dp)) {
                Text(workoutTitle.uppercase(), style = SaiyanType.Title, color = TextHigh)
                Text(
                    if (totalSets == 0) "Add an exercise to begin"
                    else (if (totalSets == 1) "1 set" else "$totalSets sets") +
                        (work?.kilojoules?.let { ", ${WorkFormatter.format(it, work.estimated)}" } ?: ""),
                    style = SaiyanType.Body, color = if (totalSets == 0) TextMuted else TextHigh
                )
                if (totalSets > 0) {
                    Text(
                        listOfNotNull(work?.kilojoules?.let { WorkFormatter.formatKwh(it, work.estimated) }, "${WeightFormatter.formatVolume(totalVolumeKg)} tonnage", work?.let { missingSetsNote(it.missingSets) })
                            .joinToString(" · "),
                        style = SaiyanType.Small, color = TextMuted
                    )
                }
            }

            // ── Exercise list ────────────────────────────────────
            LazyColumn(
                Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(SaiyanSpacing.Gap),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(uiState.exerciseLogs, key = { _, log -> log.exercise.id }) { index, log ->
                    val id = log.exercise.id
                    val options = workoutSupersets.optionsAt(uiState.exerciseLogs, index)
                    ExerciseLogCard(
                        exerciseLog = log,
                        previousSets = uiState.previousPerformance[log.exercise.id] ?: emptyList(),
                        pendingCount = uiState.pendingSetCounts[log.exercise.id] ?: 0,
                        plannedSets = uiState.plannedSets[log.exercise.id].orEmpty(),
                        templateNote = uiState.templateNotes[log.exercise.id],
                        note = uiState.exerciseNotes[id],
                        isInSuperset = options.isLinked,
                        onMoveUp = { onMoveExercise(id, -1) }.takeIf { options.canMoveUp },
                        onMoveDown = { onMoveExercise(id, 1) }.takeIf { options.canMoveDown },
                        onReplace = { onReplaceExercise(id) }.takeIf { log.sets.isEmpty() },
                        onLinkWithNext = { onLinkWithNext(id) }.takeIf { options.canLinkNext },
                        onUnlink = { onUnlink(id) }.takeIf { options.isLinked },
                        onSaveNote = { onSaveNote(id, it) },
                        restTimerSecondsRemaining = if (log.exercise.id == uiState.restTimerForExerciseId)
                            uiState.restTimerSecondsRemaining else null,
                        restTimerTotalSeconds = uiState.restTimerTotalSeconds,
                        restLabel = formatRestLabel(log.exercise.restTimerSec ?: restDurationSeconds),
                        defaultRestSeconds = restDurationSeconds,
                        onAddSetClicked = { onAddSetClicked(log.exercise.id) },
                        onLogSet = { kg, reps, rpe, fail, type, plannedKey -> onLogSet(log.exercise.id, kg, reps, rpe, fail, type, plannedKey) },
                        onRemovePendingSet = { plannedKey -> onRemovePendingSet(log.exercise.id, plannedKey) },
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
                        onSetType = { idx, type -> onSetType(log.exercise.id, idx, type) },
                        workFor = { set -> workContext?.workFor(log.exercise.id, set) },
                        styles = liftStyles[log.exercise.id].orEmpty(),
                        onSetStyle = { idx, styleId -> onSetStyle(log.exercise.id, idx, styleId) }
                    )
                }
                item {
                    SecondaryButton("Add exercise", onClick = onAddExerciseClicked, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
                }
            }
        }
    }

    if (uiState.isExercisePickerVisible) {
        val inWorkout = uiState.exerciseLogs.map { it.exercise.id }.toSet()
        ExercisePickerSheet(
            exercises = if (uiState.replacingExerciseId == null) uiState.availableExercises
            else uiState.availableExercises.filterNot { it.id in inWorkout },
            usage = uiState.exerciseUsage,
            onExerciseSelected = onExerciseSelected,
            onDismiss = onExercisePickerDismissed
        )
    }
}

// ── Helpers ───────────────────────────────────────────────────────────────────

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

@Preview(showBackground = true, backgroundColor = 0xFF0B0A09)
@Composable
internal fun ActiveWorkoutEmptyPreview() {
    SaiyanTheme {
        ActiveWorkoutContent(
            uiState = ActiveWorkoutUiState(), elapsedSeconds = 42,
            onViewHistory = {}, onAddExerciseClicked = {}, onExerciseSelected = {},
            onExercisePickerDismissed = {}, onAddSetClicked = {},
            onLogSet = { _, _, _, _, _, _, _ -> }, onDeleteSet = { _, _ -> },
            onSkipRest = {}, onAdjustRest = {}, onFinishWorkout = {}
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0B0A09)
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
            onLogSet = { _, _, _, _, _, _, _ -> }, onDeleteSet = { _, _ -> },
            onSkipRest = {}, onAdjustRest = {}, onFinishWorkout = {}
        )
    }
}

package com.saiyanstrong.presentation.screens.workout

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.saiyanstrong.domain.model.ExerciseLog
import com.saiyanstrong.domain.model.LiftStyle
import com.saiyanstrong.domain.model.SetLog
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.model.VideoAnalysisSummary
import com.saiyanstrong.domain.model.weightStepKg
import com.saiyanstrong.domain.util.Supersets
import com.saiyanstrong.domain.util.WorkContext
import com.saiyanstrong.domain.util.poseFor
import com.saiyanstrong.presentation.components.AddButton
import com.saiyanstrong.presentation.components.ConfirmDialog
import com.saiyanstrong.presentation.components.DarkDrawing
import com.saiyanstrong.presentation.components.FitText
import com.saiyanstrong.presentation.components.LiftPicture
import com.saiyanstrong.presentation.components.LiftRow
import com.saiyanstrong.presentation.components.MangaIconButton
import com.saiyanstrong.presentation.components.MangaMenu
import com.saiyanstrong.presentation.components.MenuEntry
import com.saiyanstrong.presentation.components.SoundWordFlash
import com.saiyanstrong.presentation.components.cutBox
import com.saiyanstrong.presentation.components.isBigText
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanType

/** One exercise of the running workout, as the screen shows it. Equal = nothing to redraw. */
@Immutable
internal data class ExerciseView(
    val log: ExerciseLog,
    val options: Supersets.Options,
    val previousSets: List<SetLog> = emptyList(),
    /** Rows not ticked yet; the first ones are [planned]. */
    val openRows: Int = 0,
    val planned: List<PlannedSet> = emptyList(),
    /** "3 × 5 at RPE 8" */
    val target: String? = null,
    val templateNote: String? = null,
    /** The user's own note. */
    val note: String? = null,
    val styles: List<LiftStyle> = emptyList(),
    val restSeconds: Int = REST_DURATION_SECONDS
) {
    val id: Int get() = log.exercise.id
}

internal fun ActiveWorkoutUiState.viewOf(log: ExerciseLog, styles: List<LiftStyle>, defaultRestSeconds: Int): ExerciseView {
    val id = log.exercise.id
    return ExerciseView(
        log = log, options = workoutSupersets.optionsAt(exerciseLogs, exerciseLogs.indexOf(log)),
        previousSets = previousPerformance[id].orEmpty(), openRows = pendingSetCounts[id] ?: 0, planned = plannedSets[id].orEmpty(),
        target = targets[id]?.targetLine(), templateNote = templateNotes[id], note = exerciseNotes[id], styles = styles,
        restSeconds = log.exercise.restTimerSec ?: defaultRestSeconds
    )
}

/** An exercise that isn't being done now, in a workout with four or more of them. */
@Composable
internal fun ClosedExercise(exercise: ExerciseView, onOpen: () -> Unit, modifier: Modifier = Modifier) = LiftRow(
    seed = "exercise ${exercise.id}", title = exercise.log.exercise.name,
    detail = closedLine(exercise.log.sets.size, exercise.openRows, exercise.target, lastTimeLine(exercise.previousSets)),
    onClick = onOpen, modifier = modifier, arrow = Icons.Default.KeyboardArrowDown, onClickLabel = "Open"
) { DarkDrawing(poseFor(exercise.log.exercise), it) }

/** The open exercise: its drawing with name, target and last time, its notes, its sets. */
@Composable
internal fun ExercisePanel(
    exercise: ExerciseView,
    inputs: RowInputs,
    actions: WorkoutActions,
    modifier: Modifier = Modifier,
    defaultRestSeconds: Int = REST_DURATION_SECONDS,
    workContext: WorkContext? = null,
    analysisSummaries: Map<Long, VideoAnalysisSummary> = emptyMap(),
    onRecordBarPath: (exerciseId: Int, setIndex: Int, set: SetLog) -> Unit = { _, _, _ -> },
    onOpenAnalysis: (Long) -> Unit = {}
) {
    val colors = LocalManga.current
    val lift = exercise.log.exercise
    var showNoteDialog by remember { mutableStateOf(false) }
    if (showNoteDialog) {
        ExerciseNoteDialog(lift.name, exercise.note.orEmpty(), onSave = { actions.onSaveNote(exercise.id, it) }, onDismiss = { showNoteDialog = false })
    }
    Column(modifier.fillMaxWidth().cutBox("exercise ${exercise.id}", colors.panel, colors.ink, clip = true)) {
        LiftPicture(
            poseFor(lift), "exercise ${exercise.id} name",
            corner = { ExerciseMenu(exercise, actions, defaultRestSeconds, onNote = { showNoteDialog = true }, onRecordBarPath) }
        ) {
            FitText(lift.name, SaiyanType.Title, colors.ink, maxLines = 4)
            exercise.target?.let { Text("Target $it", style = SaiyanType.Small, color = colors.ink) }
            lastTimeLine(exercise.previousSets)?.let {
                Text(it, style = SaiyanType.Small, color = colors.ink, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        }
        Box(Modifier.fillMaxWidth().height(3.dp).background(colors.ink))
        Column(Modifier.padding(horizontal = 9.dp).padding(top = 8.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            NotesAndRest(exercise, onEdit = { showNoteDialog = true })
            if (exercise.log.sets.isNotEmpty() || exercise.openRows > 0) ColumnTitles()
            Sets(exercise, inputs, actions, workContext, analysisSummaries, onOpenAnalysis)
            AddButton("Add set", { actions.onAddSetClicked(exercise.id) }, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun NotesAndRest(exercise: ExerciseView, onEdit: () -> Unit) {
    val colors = LocalManga.current
    Row(Modifier.padding(horizontal = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val notes = listOfNotNull(exercise.templateNote, exercise.note)
        if (notes.isEmpty()) Spacer(Modifier.weight(1f))
        else Row(Modifier.weight(1f).clickable(onClickLabel = "Edit note", onClick = onEdit), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Default.Edit, contentDescription = "Note", tint = colors.ink, modifier = Modifier.size(18.dp))
            Column { notes.forEach { Text(it, style = SaiyanType.Small, color = colors.ink) } }
        }
        Text("Rest ${formatRestLabel(exercise.restSeconds)}", style = SaiyanType.Small, color = colors.muted)
    }
}

/** One small line above the sets, with the same widths as the rows. */
@Composable
private fun ColumnTitles() = Row(Modifier.padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    val muted = LocalManga.current.muted
    FitText("Set", SaiyanType.Small, muted, Modifier.width(SetNumberWidth), centered = true)
    if (!isBigText()) FitText("Previous", SaiyanType.Small, muted, Modifier.weight(PREVIOUS_WEIGHT))
    Text("kg", style = SaiyanType.Small, color = muted, textAlign = TextAlign.Center, modifier = Modifier.weight(KG_WEIGHT))
    Text("Reps", style = SaiyanType.Small, color = muted, textAlign = TextAlign.Center, maxLines = 1, modifier = Modifier.weight(REPS_WEIGHT))
    Spacer(Modifier.width(TickWidth))
}

@Composable
private fun Sets(
    exercise: ExerciseView, inputs: RowInputs, actions: WorkoutActions, workContext: WorkContext?,
    analysisSummaries: Map<Long, VideoAnalysisSummary>, onOpenAnalysis: (Long) -> Unit
) {
    val id = exercise.id
    val sets = exercise.log.sets
    val stepKg = exercise.log.exercise.weightStepKg
    // The set just logged here (its place in the list), for the sound word over its row.
    var justLoggedIndex by remember { mutableStateOf<Int?>(null) }

    sets.forEachIndexed { index, set ->
        key(set.timestampMs) {
            Box {
                CompletedSetRow(
                    seed = "exercise $id set ${index + 1}", set = set, setIndex = index,
                    previousSet = exercise.previousSets.getOrNull(index), stepKg = stepKg,
                    onEdit = { kg, reps, rpe, isFailure -> actions.onEditSet(id, index, kg, reps, rpe, isFailure) },
                    onDelete = { actions.onDeleteSet(id, index) }, onTyping = { actions.onTyping(id) },
                    analysis = set.analysisId?.let { analysisSummaries[it] }, onOpenAnalysis = onOpenAnalysis,
                    onSetType = { actions.onSetType(id, index, it) }, work = workContext?.workFor(id, set),
                    styles = exercise.styles, onSetStyle = { actions.onSetStyle(id, index, it) }
                )
                SoundWordFlash(
                    "ドン", show = justLoggedIndex == index,
                    big = exercise.previousSets.getOrNull(index)?.let { set.weightKg > it.weightKg } == true,
                    onDone = { justLoggedIndex = null }, modifier = Modifier.matchParentSize()
                )
            }
        }
    }
    repeat(exercise.openRows) { row ->
        val planned = exercise.planned.getOrNull(row)
        val place = sets.size + row
        val previous = exercise.previousSets.getOrNull(place)
        // A planned row keeps its own numbers when the rows above it are logged.
        val rowKey = rowKey(planned?.key, row - exercise.planned.size)
        key(rowKey) {
            PendingSetRow(
                seed = "exercise $id set ${place + 1}", id = RowId(id, rowKey), inputs = inputs, setNumber = place + 1,
                previousSet = previous,
                // Start from the plan, else last time's numbers for this set, else the set above.
                initialWeightKg = if (planned?.isWeightMissing == true) null
                else planned?.weightKg ?: previous?.weightKg ?: sets.lastOrNull()?.weightKg ?: 60.0,
                plannedWeightKg = planned?.weightKg,
                initialReps = planned?.target?.repsMin ?: previous?.reps ?: sets.lastOrNull()?.reps ?: 5,
                stepKg = stepKg,
                onLogSet = { kg, reps, rpe, isFailure, type ->
                    justLoggedIndex = sets.size
                    actions.onLogSet(id, rowKey, planned?.key, kg, reps, rpe, isFailure, type)
                },
                onRemove = { actions.onRemovePendingSet(id, rowKey, planned?.key) },
                initialSetType = planned?.target?.setType ?: SetType.WORK,
                targetLabel = planned?.rowLine(exercise.restSeconds), onTyping = { actions.onTyping(id) }
            )
        }
    }
}

@Composable
private fun ExerciseMenu(
    exercise: ExerciseView, actions: WorkoutActions, defaultRestSeconds: Int, onNote: () -> Unit,
    onRecordBarPath: (exerciseId: Int, setIndex: Int, set: SetLog) -> Unit
) {
    val id = exercise.id
    val lift = exercise.log.exercise
    val sets = exercise.log.sets
    var isOpen by remember { mutableStateOf(false) }
    var showRemoveConfirm by remember { mutableStateOf(false) }
    var showRestDialog by remember { mutableStateOf(false) }

    MangaIconButton(Icons.Default.MoreVert, "Exercise options", { isOpen = true })
    MangaMenu("exercise menu", isOpen, onDismiss = { isOpen = false }) {
        buildList {
            add(MenuEntry("Rest: ${formatRestLabel(exercise.restSeconds)}") { showRestDialog = true })
            sets.lastOrNull()?.let { set ->
                add(MenuEntry("Film the bar (set ${sets.size})") { onRecordBarPath(id, sets.lastIndex, set) })
            }
            add(MenuEntry(if (exercise.note == null) "Add note" else "Edit note", onClick = onNote))
            if (exercise.options.canMoveUp) add(MenuEntry("Move up") { actions.onMoveExercise(id, -1) })
            if (exercise.options.canMoveDown) add(MenuEntry("Move down") { actions.onMoveExercise(id, 1) })
            if (sets.isEmpty()) add(MenuEntry("Replace") { actions.onReplaceExercise(id) })
            if (exercise.options.canLinkNext) add(MenuEntry("Superset with next") { actions.onLinkWithNext(id) })
            if (exercise.options.isLinked) add(MenuEntry("Remove from superset") { actions.onUnlink(id) })
            add(MenuEntry("Remove exercise", isDelete = true) { showRemoveConfirm = true })
        }
    }
    if (showRemoveConfirm) {
        ConfirmDialog(
            title = "Remove exercise?",
            message = "${lift.name} and its ${sets.size} logged set${if (sets.size != 1) "s" else ""} will be removed from this workout.",
            confirmLabel = "Remove",
            onConfirm = { actions.onRemoveExercise(id) },
            onDismiss = { showRemoveConfirm = false }
        )
    }
    if (showRestDialog) {
        RestTimerDialog(
            exerciseName = lift.name, currentSeconds = lift.restTimerSec, defaultSeconds = defaultRestSeconds,
            onSave = { actions.onSetExerciseRestTimer(id, it) }, onDismiss = { showRestDialog = false }
        )
    }
}

/** The target of a row, and its rest when the plan gives another one than the rest of the exercise. */
internal fun PlannedSet.rowLine(exerciseRestSeconds: Int): String =
    targetLabel() + target.restSec?.takeIf { it != exerciseRestSeconds }?.let { " · rest ${formatRestLabel(it)}" }.orEmpty()

/** The line of a closed exercise: how far it is, else the plan, else last time. */
internal fun closedLine(setsDone: Int, openRows: Int, target: String?, lastTime: String?): String? = when {
    setsDone > 0 && openRows > 0 -> "$setsDone of ${setsDone + openRows} sets done"
    setsDone > 0 -> if (setsDone == 1) "1 set done" else "$setsDone sets done"
    else -> target ?: lastTime
}

/** "Last time, 12 Dec: 100 × 5, 100 × 5, 105 × 3" from the previous session's sets, or null. */
internal fun lastTimeLine(previousSets: List<SetLog>): String? {
    if (previousSets.isEmpty()) return null
    val date = java.text.SimpleDateFormat("d MMM", java.util.Locale.getDefault()).format(java.util.Date(previousSets.first().timestampMs))
    return "Last time, $date: " + previousSets.joinToString(", ") { "${it.weightKg.fmtKg()} × ${it.reps}" }
}

package com.zudon.app.presentation.screens.workout

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zudon.app.domain.model.ExerciseLog
import com.zudon.app.domain.model.LiftStyle
import com.zudon.app.domain.model.OpenRow
import com.zudon.app.domain.model.PickedStyle
import com.zudon.app.domain.model.RepeatOf
import com.zudon.app.domain.model.SetLog
import com.zudon.app.domain.model.StyledLift
import com.zudon.app.domain.model.VideoAnalysisSummary
import com.zudon.app.domain.model.WarmupSettings
import com.zudon.app.domain.model.WarmupStart
import com.zudon.app.domain.model.weightStepKg
import com.zudon.app.domain.usecase.LiftMax
import com.zudon.app.domain.util.Supersets
import com.zudon.app.domain.util.WorkContext
import com.zudon.app.domain.util.artFor
import com.zudon.app.domain.util.setNumbers
import com.zudon.app.presentation.components.AddButton
import com.zudon.app.presentation.components.CleanBoxes
import com.zudon.app.presentation.components.ConfirmDialog
import com.zudon.app.presentation.components.ExercisePicture
import com.zudon.app.presentation.components.FitText
import com.zudon.app.presentation.components.LiftPicture
import com.zudon.app.presentation.components.LiftRow
import com.zudon.app.presentation.components.MangaIconButton
import com.zudon.app.presentation.components.MangaMenu
import com.zudon.app.presentation.components.MenuEntry
import com.zudon.app.presentation.components.SmallButton
import com.zudon.app.presentation.components.SoundWordFlash
import com.zudon.app.presentation.components.cutBox
import com.zudon.app.presentation.components.isBigText
import com.zudon.app.domain.util.videosText
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonType

/** One exercise of the running workout, as the screen shows it. Equal = nothing to redraw. */
@Immutable
internal data class ExerciseView(
    val log: ExerciseLog,
    val options: Supersets.Options,
    val previousSets: List<SetLog> = emptyList(),
    val oneRm: OneRmLine? = null,
    /** Not ticked yet. */
    val rows: List<OpenRow> = emptyList(),
    /** "3 × 5 at RPE 8" */
    val target: String? = null,
    val templateNote: String? = null,
    /** The user's own note. */
    val note: String? = null,
    val styles: List<LiftStyle> = emptyList(),
    /** Picked by hand for the exercise in this workout. */
    val pickedStyle: PickedStyle? = null,
    /** Its rows are the sets of an earlier workout. */
    val repeatOf: RepeatOf? = null,
    /** null = no warm-up sets for this exercise. */
    val warmupStart: WarmupStart? = null,
    val warmupSettings: WarmupSettings = WarmupSettings(),
    val restSeconds: Int = REST_DURATION_SECONDS,
    /** False in a superset for all but its last exercise: the rest comes after the round. */
    val hasRestLines: Boolean = true,
    /** The rest after its last ticked set is running; in a superset the rest after the round. */
    val isResting: Boolean = false,
    /** The set that was just ticked in the bar at the bottom ([SetLog.timestampMs]). */
    val barTickedMs: Long? = null
) {
    val id: Int get() = log.exercise.id

    /** "Same as 18 Dec, 8 sets", else last time's sets. */
    val lastLine: String? get() = repeatOf?.let(::repeatLine) ?: lastTimeLine(previousSets)

    /** The sets of last time that "Same as last time" brings: after warm-ups were added only the work sets. */
    val fillCount: Int get() = if (rows.any { it.isAddedWarmup }) previousSets.count { !it.isWarmup } else previousSets.size

    /** An exercise without a plan can start with all sets of last time. */
    val canFill: Boolean get() = log.sets.isEmpty() && target == null && repeatOf == null && fillCount > 1

    /** There is a work set to warm up for. */
    val canWarmUp: Boolean get() = warmupStart != null && rows.workRow() != null
}

internal fun ActiveWorkoutUiState.viewOf(log: ExerciseLog, styles: List<LiftStyle>, defaultRestSeconds: Int, max: LiftMax?): ExerciseView {
    val id = log.exercise.id
    val round = workoutSupersets.membersOf(exerciseLogs, exerciseLogs.indexOf(log)).map { it.exercise.id }
    return ExerciseView(
        log = log, options = workoutSupersets.optionsAt(exerciseLogs, exerciseLogs.indexOf(log)),
        previousSets = previousPerformance[id].orEmpty(), oneRm = oneRmLine(max, log.sets), rows = rowsOf(id),
        target = targets[id]?.targetLine(), templateNote = templateNotes[id], note = exerciseNotes[id], styles = styles,
        pickedStyle = if (id in pickedStyles) PickedStyle(pickedStyles[id]) else null, repeatOf = repeats[id],
        warmupStart = warmupStarts[id], warmupSettings = warmupSettings[id] ?: WarmupSettings(),
        restSeconds = log.exercise.restTimerSec ?: defaultRestSeconds,
        hasRestLines = id == round.last(), isResting = rest != null && rest.exerciseId in round,
        barTickedMs = (undo as? TickedSet)?.takeIf { it.exerciseId == id }?.setMs
    )
}

/** An exercise that isn't being done now, in a workout with four or more of them. */
@Composable
internal fun ClosedExercise(exercise: ExerciseView, onOpen: () -> Unit, modifier: Modifier = Modifier) = LiftRow(
    seed = "exercise ${exercise.id}", title = exercise.log.exercise.name,
    detail = closedLine(exercise.log.sets.size, exercise.rows.size, exercise.target, exercise.lastLine),
    onClick = onOpen, modifier = modifier, arrow = Icons.Default.KeyboardArrowDown, onClickLabel = "Open",
    under = exercise.oneRm?.let { line -> { OneRmText(line) } }
) { ExercisePicture(artFor(exercise.log.exercise), it, dark = true) }

/** The open exercise: its drawing with name, target and last time, its notes, its sets. */
@Composable
internal fun ExercisePanel(
    exercise: ExerciseView,
    inputs: RowInputs,
    actions: WorkoutActions,
    modifier: Modifier = Modifier,
    /** The seconds left of the rest, read only by its line. */
    restSeconds: () -> Int? = { null },
    defaultRestSeconds: Int = REST_DURATION_SECONDS,
    workContext: WorkContext? = null,
    analysisSummaries: Map<Long, VideoAnalysisSummary> = emptyMap(),
    onRecordBarPath: (exerciseId: Int, setIndex: Int, set: SetLog) -> Unit = { _, _, _ -> },
    onOpenAnalysis: (Long) -> Unit = {},
    onOpenClip: (exerciseId: Int, setIndex: Int, set: SetLog) -> Unit = { _, _, _ -> },
    /** The row whose kg cell gets the cursor. */
    askKgIn: String? = null,
    onAskedForKg: () -> Unit = {},
    onShowChart: () -> Unit = {}
) {
    val colors = LocalManga.current
    val lift = exercise.log.exercise
    var showNoteDialog by remember { mutableStateOf(false) }
    if (showNoteDialog) {
        ExerciseNoteDialog(lift.name, exercise.note.orEmpty(), onSave = { actions.onSaveNote(exercise.id, it) }, onDismiss = { showNoteDialog = false })
    }
    var showWarmup by remember { mutableStateOf(false) }
    if (showWarmup && exercise.warmupStart != null) WarmupSheet(
        lift.name,
        // As it is when the sheet opens.
        goal = remember {
            warmupGoal(
                exercise.warmupStart, exercise.log.sets, exercise.rows, exercise.previousSets, typed = { inputs[RowId(exercise.id, it)] },
                stepKg = lift.weightStepKg
            )
        },
        saved = exercise.warmupSettings, openCount = exercise.rows.count { it.isReplaceableWarmup },
        onAdd = { sets, restSec, settings -> actions.onAddWarmups(exercise.id, sets, restSec, settings) }, onDismiss = { showWarmup = false }
    )
    Column(modifier.fillMaxWidth().cutBox("exercise ${exercise.id}", colors.panel, colors.ink, clip = true)) {
        LiftPicture(
            artFor(lift), "exercise ${exercise.id} name",
            corner = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MangaIconButton(Icons.AutoMirrored.Filled.ShowChart, "Your progress", onShowChart)
                    // In a box, so the menu opens at its button.
                    Box {
                        ExerciseMenu(
                            exercise, actions, defaultRestSeconds, onNote = { showNoteDialog = true }, onWarmup = { showWarmup = true }, onRecordBarPath
                        )
                    }
                }
            }
        ) {
            FitText(lift.name, ZudonType.Title, colors.ink, maxLines = 4)
            exercise.target?.let { Text("Target $it", style = ZudonType.Small, color = colors.ink) }
            exercise.oneRm?.let { OneRmText(it, Modifier.clickable(onClickLabel = "Your progress", onClick = onShowChart)) }
            exercise.lastLine?.let {
                Text(it, style = ZudonType.Small, color = colors.ink, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        }
        Box(Modifier.fillMaxWidth().height(3.dp).background(colors.ink))
        Column(Modifier.padding(horizontal = 10.dp).padding(top = 8.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Notes(exercise, onEdit = { showNoteDialog = true })
            Sets(exercise, inputs, actions, restSeconds, workContext, analysisSummaries, onOpenAnalysis, onOpenClip, askKgIn, onAskedForKg)
            AddSets(exercise, actions, onWarmup = { showWarmup = true })
        }
    }
}

@Composable
private fun AddSets(exercise: ExerciseView, actions: WorkoutActions, onWarmup: () -> Unit) {
    val add = @Composable { modifier: Modifier -> AddButton("Add set", { actions.onAddSetClicked(exercise.id) }, modifier) }
    val same = @Composable { modifier: Modifier ->
        CleanBoxes {
            SmallButton("Same as last time (${exercise.fillCount} sets)", { actions.onSameAsLastTime(exercise.id) }, modifier, seed = "same as last time")
        }
    }
    val warmup = @Composable { modifier: Modifier -> AddButton("Warm-up", onWarmup, modifier) }
    // After the first work set it's only in the menu.
    val hasWarmup = exercise.canWarmUp && exercise.log.sets.all { it.isWarmup }
    if (isBigText() || (!hasWarmup && !exercise.canFill)) {
        add(Modifier.fillMaxWidth())
        if (hasWarmup) warmup(Modifier.fillMaxWidth())
        if (exercise.canFill) same(Modifier.fillMaxWidth())
        return
    }
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        add(Modifier.weight(1f).fillMaxHeight())
        if (hasWarmup) warmup(Modifier.weight(1f).fillMaxHeight()) else same(Modifier.weight(1.3f).fillMaxHeight())
    }
    if (hasWarmup && exercise.canFill) same(Modifier.fillMaxWidth())
}

@Composable
private fun Notes(exercise: ExerciseView, onEdit: () -> Unit) {
    val colors = LocalManga.current
    val notes = listOfNotNull(exercise.templateNote, exercise.note)
    if (notes.isNotEmpty()) Row(
        Modifier.fillMaxWidth().clickable(onClickLabel = "Edit note", onClick = onEdit).padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(Icons.Default.Edit, contentDescription = "Note", tint = colors.ink, modifier = Modifier.size(18.dp))
        Column { notes.forEach { Text(it, style = ZudonType.Small, color = colors.ink) } }
    }
}

/** All rows, with the rest between those that aren't ticked. */
@Composable
private fun Sets(
    exercise: ExerciseView, inputs: RowInputs, actions: WorkoutActions, restSeconds: () -> Int?, workContext: WorkContext?,
    analysisSummaries: Map<Long, VideoAnalysisSummary>, onOpenAnalysis: (Long) -> Unit,
    onOpenClip: (exerciseId: Int, setIndex: Int, set: SetLog) -> Unit, askKgIn: String?, onAskedForKg: () -> Unit
) = Column {
    val id = exercise.id
    val sets = exercise.log.sets
    val stepKg = exercise.log.exercise.weightStepKg
    // The set just logged here (its place in the list), for the sound word over its row.
    var justLoggedIndex by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(exercise.barTickedMs) {
        exercise.barTickedMs?.let { ms -> justLoggedIndex = sets.indexOfFirst { it.timestampMs == ms }.takeIf { it >= 0 } }
    }
    /** The set whose rest is being changed: its place in the list. */
    var restOfPlace by remember { mutableStateOf<Int?>(null) }
    val types = sets.map { it.setType } + exercise.rows.map { it.setType }
    val numbers = remember(types) { setNumbers(types) }
    val previousSets = remember(types, exercise.previousSets) { matchPrevious(types, exercise.previousSets) }
    /** The row the user tapped to see its chips; the last ticked set and the next one always show them. */
    var tappedRow by remember { mutableStateOf<Any?>(null) }
    fun chipsOf(row: Any, always: Boolean) =
        if (always) RowChips(isOpen = true, onTap = null) else RowChips(tappedRow == row) { tappedRow = if (tappedRow == row) null else row }

    sets.forEachIndexed { index, set ->
        key(set.timestampMs) {
            Box {
                CompletedSetRow(
                    seed = "exercise $id set ${index + 1}", set = set, setIndex = index, number = numbers[index],
                    previousSet = previousSets[index], stepKg = stepKg, rowChips = chipsOf(set.timestampMs, always = index == sets.lastIndex),
                    onEdit = { kg, reps, rpe, isFailure -> actions.onEditSet(id, index, kg, reps, rpe, isFailure) },
                    onUntick = { kg, reps -> actions.onUntickSet(id, set.timestampMs, kg, reps) },
                    onDelete = { actions.onDeleteSet(id, index) }, onTyping = { actions.onTyping(id) },
                    onType = { actions.onTypeSet(id, set.timestampMs, it) }, onStopTyping = actions::onStopTyping,
                    analysis = set.analysisId?.let { analysisSummaries[it] }, onOpenAnalysis = onOpenAnalysis,
                    onOpenClip = { onOpenClip(id, index, set) },
                    onSetType = { actions.onSetType(id, index, it) }, work = workContext?.workFor(id, set),
                    styles = exercise.styles, onSetStyle = { actions.onSetStyle(id, index, it) }
                )
                SoundWordFlash(
                    "ドン", show = justLoggedIndex == index,
                    big = previousSets[index]?.let { set.weightKg > it.weightKg } == true,
                    onDone = { justLoggedIndex = null }, modifier = Modifier.matchParentSize()
                )
            }
        }
        if (index == sets.lastIndex && exercise.hasRestLines) RestLine(
            set.row?.restSec ?: exercise.restSeconds, isOwn = exercise.isOwnRest(set.row), onClick = { restOfPlace = index },
            running = restSeconds.takeIf { exercise.isResting }
        ) else if (index < sets.lastIndex || exercise.rows.isNotEmpty()) Spacer(Modifier.height(6.dp))
    }
    exercise.rows.forEachIndexed { index, row ->
        val place = sets.size + index
        val previous = previousSets[place]
        val start = row.startFrom(previous, sets.lastOrNull())
        key(row.key) {
            PendingSetRow(
                seed = "exercise $id set ${place + 1}", id = RowId(id, row.key), inputs = inputs, number = numbers[place], row = row,
                previousSet = previous, startKg = start.kg, startReps = start.reps, stepKg = stepKg, rowChips = chipsOf(row.key, always = index == 0),
                onLogSet = { kg, reps, rpe, isFailure ->
                    justLoggedIndex = sets.size
                    actions.onLogSet(id, row.key, kg, reps, rpe, isFailure)
                },
                onSetType = { actions.onRowType(id, row.key, it) }, onRemove = { actions.onRemoveRow(id, row.key) },
                onTyping = { actions.onTyping(id) }, onStopTyping = actions::onStopTyping, targetLabel = if (exercise.repeatOf == null) row.targetLabel() else null,
                styles = exercise.styles, pickedStyle = row.style ?: exercise.pickedStyle, onSetStyle = { actions.onRowStyle(id, row.key, it) },
                analysis = row.analysisId?.let { analysisSummaries[it] }, onOpenAnalysis = onOpenAnalysis,
                asksForKg = row.key == askKgIn, onAskedForKg = onAskedForKg
            )
            if (index < exercise.rows.lastIndex) {
                if (exercise.hasRestLines) {
                    RestLine(row.restSec ?: exercise.restSeconds, isOwn = exercise.isOwnRest(row), onClick = { restOfPlace = place })
                } else Spacer(Modifier.height(8.dp))
            }
        }
    }
    restOfPlace?.let { place ->
        val row = if (place < sets.size) sets[place].row else exercise.rows.getOrNull(place - sets.size)
        val rowKey = if (place < sets.size) null else row?.key
        RestSheet(
            number = numbers.getOrNull(place), exerciseName = exercise.log.exercise.name, currentSeconds = row?.restSec ?: exercise.restSeconds,
            onOnlyThisSet = { actions.onSetRest(id, rowKey, it) }, onAllSets = { actions.onSetRestForAll(id, it) },
            onStart = { actions.onStartRest(id, it) }, onDismiss = { restOfPlace = null }
        )
    }
}

private fun ExerciseView.isOwnRest(row: OpenRow?): Boolean = row?.restSec != null && row.restSec != restSeconds

@Composable
private fun ExerciseMenu(
    exercise: ExerciseView, actions: WorkoutActions, defaultRestSeconds: Int, onNote: () -> Unit, onWarmup: () -> Unit,
    onRecordBarPath: (exerciseId: Int, setIndex: Int, set: SetLog) -> Unit
) {
    val id = exercise.id
    val lift = exercise.log.exercise
    val sets = exercise.log.sets
    var isOpen by remember { mutableStateOf(false) }
    var showRemoveConfirm by remember { mutableStateOf(false) }
    var showRestDialog by remember { mutableStateOf(false) }

    MangaIconButton(Icons.Default.MoreVert, "Exercise options", {
        actions.onStopTyping() // filming and warm-up sets start from what is saved
        isOpen = true
    })
    MangaMenu("exercise menu", isOpen, onDismiss = { isOpen = false }) {
        buildList {
            add(MenuEntry("Start rest") { actions.onStartRest(id, sets.lastOrNull()?.row?.restSec ?: exercise.restSeconds) })
            add(MenuEntry("Rest: ${formatRestLabel(exercise.restSeconds)}") { showRestDialog = true })
            if (exercise.canWarmUp) add(MenuEntry("Warm-up sets", onClick = onWarmup))
            sets.lastOrNull()?.let { set ->
                val numbers = setNumbers(sets.map { it.setType })
                val film = if (StyledLift.of(id)?.isGripLift == true) "Film it" else "Film the bar"
                add(MenuEntry("$film (${numbers[sets.lastIndex].inText})") { onRecordBarPath(id, sets.lastIndex, set) })
            }
            add(MenuEntry(if (exercise.note == null) "Add note" else "Edit note", onClick = onNote))
            if (exercise.options.canMoveUp) add(MenuEntry("Move up") { actions.onMoveExercise(id, -1) })
            if (exercise.options.canMoveDown) add(MenuEntry("Move down") { actions.onMoveExercise(id, 1) })
            if (sets.isEmpty() && exercise.rows.none { it.analysisId != null || it.clip != null }) add(MenuEntry("Replace") { actions.onReplaceExercise(id) })
            if (exercise.options.canLinkNext) add(MenuEntry("Superset with next") { actions.onLinkWithNext(id) })
            if (exercise.options.isLinked) add(MenuEntry("Remove from superset") { actions.onUnlink(id) })
            add(MenuEntry("Remove exercise", isDelete = true) { showRemoveConfirm = true })
        }
    }
    if (showRemoveConfirm) {
        val clips = sets.count { it.clip != null } + exercise.rows.count { it.clip != null }
        ConfirmDialog(
            title = "Remove exercise?",
            message = "${lift.name} and its ${sets.size} logged set${if (sets.size != 1) "s" else ""} will be removed from this workout." +
                videosText(clips, toAnalyse = clips)?.let { " Also gone: $it." }.orEmpty(),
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

/** The line of a closed exercise: how far it is, else the plan, else last time. */
internal fun closedLine(setsDone: Int, openRows: Int, target: String?, lastTime: String?): String? = when {
    setsDone > 0 && openRows > 0 -> "$setsDone of ${setsDone + openRows} sets done"
    setsDone > 0 -> if (setsDone == 1) "1 set done" else "$setsDone sets done"
    else -> target ?: lastTime
}

internal fun shortDate(ms: Long): String = java.text.SimpleDateFormat("d MMM", java.util.Locale.getDefault()).format(java.util.Date(ms))

/** "Same as 18 Dec, 8 sets" */
internal fun repeatLine(repeatOf: RepeatOf): String =
    "Same as ${shortDate(repeatOf.dateMs)}, ${repeatOf.setCount} ${if (repeatOf.setCount == 1) "set" else "sets"}"

/** "Last time, 12 Dec: 100 × 5, 100 × 5, 105 × 3" from the previous session's sets, or null. */
internal fun lastTimeLine(previousSets: List<SetLog>): String? {
    if (previousSets.isEmpty()) return null
    return "Last time, ${shortDate(previousSets.first().timestampMs)}: " + previousSets.joinToString(", ") { "${it.weightKg.fmtKg()} × ${it.reps}" }
}

package com.zudon.app.presentation.screens.workout

import com.zudon.app.domain.model.Exercise
import com.zudon.app.domain.model.ExerciseLog
import com.zudon.app.domain.model.OpenRow
import com.zudon.app.domain.model.PickedStyle
import com.zudon.app.domain.model.RepeatOf
import com.zudon.app.domain.model.RowInput
import com.zudon.app.domain.model.SetLog
import com.zudon.app.domain.model.SetType
import com.zudon.app.domain.model.TargetLoad
import com.zudon.app.domain.model.toTemplateSet
import com.zudon.app.domain.model.weightStepKg
import com.zudon.app.domain.util.SetPlace
import com.zudon.app.domain.util.TargetWeightCalculator
import com.zudon.app.domain.util.setNumbers

// What a tap changes in the workout. Pure, so it can be tested without a screen.

internal fun ActiveWorkoutUiState.logOf(exerciseId: Int): ExerciseLog? = exerciseLogs.firstOrNull { it.exercise.id == exerciseId }

internal fun ActiveWorkoutUiState.withSets(exerciseId: Int, change: (List<SetLog>) -> List<SetLog>): ActiveWorkoutUiState = copy(
    exerciseLogs = exerciseLogs.map { if (it.exercise.id == exerciseId) it.copy(sets = change(it.sets)) else it }
)

internal fun ActiveWorkoutUiState.withSet(exerciseId: Int, setIndex: Int, change: (SetLog) -> SetLog): ActiveWorkoutUiState =
    withSets(exerciseId) { sets -> sets.mapIndexed { i, set -> if (i == setIndex) change(set) else set } }

internal fun ActiveWorkoutUiState.rowsOf(exerciseId: Int): List<OpenRow> = openRows[exerciseId].orEmpty()

/** The types of all sets of the exercise in the order of the list, for their numbers. [nextRow] = as if this row was ticked now. */
internal fun ActiveWorkoutUiState.setTypesOf(exerciseId: Int, nextRow: String? = null): List<SetType> =
    logOf(exerciseId)?.sets.orEmpty().map { it.setType } + rowsOf(exerciseId).sortedByDescending { it.key == nextRow }.map { it.setType }

/** The set at [index] of the list; null = there is none (any more). */
internal fun ActiveWorkoutUiState.setPlaceAt(exerciseId: Int, index: Int, nextRow: String? = null): SetPlace? =
    setTypesOf(exerciseId, nextRow).takeIf { index in it.indices }?.let { SetPlace(it, index) }

/** The set or row that has the video analysis [analysisId]; null = none. */
internal fun ActiveWorkoutUiState.placeOfAnalysis(analysisId: Long): SetPlace? = exerciseLogs.firstNotNullOfOrNull { log ->
    val id = log.exercise.id
    val index = (log.sets.map { it.analysisId } + rowsOf(id).map { it.analysisId }).indexOf(analysisId)
    setPlaceAt(id, index)
}

/** Videos of sets that were unticked. */
internal fun ActiveWorkoutUiState.openVideos(): List<Long> = openRows.values.flatten().mapNotNull { it.analysisId }

/** Videos that aren't analysed yet, of sets that were unticked. */
internal fun ActiveWorkoutUiState.openClips(): List<String> = openRows.values.flatten().mapNotNull { it.clip?.fileName }

/** All videos of the exercise that aren't analysed yet. */
internal fun ActiveWorkoutUiState.clipsOf(exerciseId: Int): List<String> =
    logOf(exerciseId)?.sets.orEmpty().mapNotNull { it.clip?.fileName } + rowsOf(exerciseId).mapNotNull { it.clip?.fileName }

/** The rest of the last ticked set: its own, else that of the exercise. */
internal fun ActiveWorkoutUiState.restAfterLastSet(exerciseId: Int, defaultSeconds: Int): Int {
    val log = logOf(exerciseId) ?: return defaultSeconds
    return log.sets.lastOrNull()?.row?.restSec ?: log.exercise.restTimerSec ?: defaultSeconds
}

internal fun ActiveWorkoutUiState.withRows(exerciseId: Int, change: (List<OpenRow>) -> List<OpenRow>): ActiveWorkoutUiState =
    copy(openRows = openRows + (exerciseId to change(rowsOf(exerciseId))))

internal fun ActiveWorkoutUiState.withRow(exerciseId: Int, rowKey: String, change: (OpenRow) -> OpenRow): ActiveWorkoutUiState =
    withRows(exerciseId) { rows -> rows.map { if (it.key == rowKey) change(it) else it } }

/** A key that no row and no set of the exercise has, also not one that Undo can bring back. */
internal fun ActiveWorkoutUiState.nextRowKey(exerciseId: Int): String = rowKey(nextRowNumber(exerciseId))

internal fun ActiveWorkoutUiState.nextRowNumber(exerciseId: Int): Int {
    val undoable = when (undo) {
        is DeletedSet -> undo.set.row
        is RemovedRow -> undo.row
        is FilledRows, is AddedWarmups, is TickedSet, null -> null
    }
    val used = rowsOf(exerciseId) + logOf(exerciseId)?.sets.orEmpty().mapNotNull { it.row } + listOfNotNull(undoable)
    return 1 + (used.maxOfOrNull { it.key.substringAfterLast(' ').toIntOrNull() ?: -1 } ?: -1)
}

/** The sets of an earlier workout as rows: kg, reps and set type, but not the RPE. */
internal fun sameRows(sets: List<SetLog>, stepKg: Double): List<OpenRow> = planRows(sets.map { it.toTemplateSet() }, maxKg = null, stepKg)

/**
 * One row for every set of last time. A row that is already there keeps what the user did in it. Added warm-ups stay as they are:
 * then only the work sets of last time come.
 */
internal fun ActiveWorkoutUiState.withLastTime(exerciseId: Int): ActiveWorkoutUiState {
    val log = logOf(exerciseId) ?: return this
    val (warmups, before) = rowsOf(exerciseId).partition { it.isAddedWarmup }
    val lastSets = previousPerformance[exerciseId].orEmpty().filter { warmups.isEmpty() || !it.isWarmup }
    if (log.sets.isNotEmpty() || lastSets.isEmpty()) return this
    val firstNew = nextRowNumber(exerciseId)
    val filled = sameRows(lastSets, log.exercise.weightStepKg).mapIndexed { i, new ->
        val old = before.getOrNull(i) ?: return@mapIndexed new.copy(key = rowKey(firstNew + i))
        old.copy(target = new.target, weightKg = new.weightKg, setType = old.setType.takeIf { it != SetType.WORK } ?: new.setType)
    }
    return withRows(exerciseId) { warmups + filled + before.drop(filled.size) }.copy(
        repeats = repeats + (exerciseId to RepeatOf(lastSets.first().timestampMs, lastSets.size)),
        undo = FilledRows(exerciseId, before, filled.drop(before.size).map { it.key }.toSet(), lastSets.size)
    )
}

/**
 * [row] is ticked and becomes [set]. An empty row right below it starts with the same kg and reps, but not a work set
 * below a warm-up. "% of top set" follows a top set.
 */
internal fun ActiveWorkoutUiState.withTicked(exerciseId: Int, row: OpenRow, set: SetLog): ActiveWorkoutUiState {
    val below = rowsOf(exerciseId).dropWhile { it.key != row.key }.drop(1).firstOrNull()
        ?.takeIf { it.target == null && (it.isWarmup || !set.isWarmup) }
    val ticked = withSets(exerciseId) { it + set.copy(row = row.copy(style = null, analysisId = null, clip = null)) }.withRows(exerciseId) { rows ->
        rows.filterNot { it.key == row.key }
            .map { if (it.key == below?.key) it.copy(weightKg = set.weightKg, reps = set.reps) else it }
    }
    return if (set.setType == SetType.TOP_SET) ticked.withTopSet(exerciseId, set.weightKg) else ticked
}

internal fun ActiveWorkoutUiState.withTopSet(exerciseId: Int, topSetKg: Double): ActiveWorkoutUiState {
    val stepKg = logOf(exerciseId)?.exercise?.weightStepKg ?: return this
    return withRows(exerciseId) { it.afterTopSet(topSetKg, stepKg) }
}

/**
 * The set that was logged at [setMs] is an open row again, the first one, with its plan and its own rest. [rowKey] = the row it was
 * ticked in, or a new one. "% of top set" goes back to the top set before it, or to the plan.
 */
internal fun ActiveWorkoutUiState.withUnticked(exerciseId: Int, setMs: Long, rowKey: String, style: PickedStyle?): ActiveWorkoutUiState {
    val log = logOf(exerciseId) ?: return this
    val set = log.sets.firstOrNull { it.timestampMs == setMs } ?: return this
    val row = (set.row ?: OpenRow(rowKey)).copy(setType = set.setType, style = style, analysisId = set.analysisId, clip = set.clip)
    val left = log.sets.filterNot { it.timestampMs == setMs }.renumbered()
    val undoLeft = undo.takeUnless { it is TickedSet && it.setMs == setMs }
    return copy(undo = undoLeft).withSets(exerciseId) { left }.withRows(exerciseId) { rows ->
        val all = listOf(row) + rows
        if (set.setType != SetType.TOP_SET) return@withRows all
        val topSetKg = left.lastOrNull { it.setType == SetType.TOP_SET }?.weightKg
        if (topSetKg != null) all.afterTopSet(topSetKg, log.exercise.weightStepKg)
        else all.asPlanned(targets[exerciseId].orEmpty(), log.exercise.weightStepKg)
    }
}

/** The set just logged from [rowKey] was ticked in the bar: it can be undone there. */
internal fun ActiveWorkoutUiState.withTickedInBar(exerciseId: Int, rowKey: String): ActiveWorkoutUiState {
    val set = logOf(exerciseId)?.sets?.lastOrNull()?.takeIf { it.row?.key == rowKey } ?: return this
    return copy(undo = TickedSet(exerciseId, set.timestampMs))
}

/** Another rest after one set: [rowKey] = an open row, null = the last ticked set. */
internal fun ActiveWorkoutUiState.withOwnRest(exerciseId: Int, rowKey: String?, seconds: Int): ActiveWorkoutUiState {
    if (rowKey != null) return withRow(exerciseId, rowKey) { it.copy(restSec = seconds) }
    val newRow = OpenRow(nextRowKey(exerciseId)) // a set of v0.128.0 doesn't know its row
    return withSet(exerciseId, logOf(exerciseId)?.sets.orEmpty().lastIndex) { it.copy(row = (it.row ?: newRow).copy(restSec = seconds)) }
}

/** The rest of the exercise; null = the default one. */
internal fun ActiveWorkoutUiState.withRestTimer(exerciseId: Int, seconds: Int?): ActiveWorkoutUiState = copy(
    exerciseLogs = exerciseLogs.map { if (it.exercise.id == exerciseId) it.copy(exercise = it.exercise.copy(restTimerSec = seconds)) else it }
)

/** What was typed in the rows that Undo brings back. */
internal fun RowInputs.bringBack(undo: Undoable) = when (undo) {
    is RemovedRow -> this[RowId(undo.exerciseId, undo.row.key)] = undo.input
    // Their keys are free again, so a new row must not find what was typed in them.
    is FilledRows -> undo.newKeys.forEach { this[RowId(undo.exerciseId, it)] = null }
    is AddedWarmups -> {
        undo.newKeys.forEach { this[RowId(undo.exerciseId, it)] = null }
        undo.inputs.forEach { (key, input) -> this[RowId(undo.exerciseId, key)] = input }
    }
    is DeletedSet, is TickedSet -> Unit
}

/** The video that is gone too when this can't be undone any more. */
internal val Undoable.video: Long?
    get() = when (this) {
        is DeletedSet -> set.analysisId
        is RemovedRow -> row.analysisId
        is FilledRows, is AddedWarmups, is TickedSet -> null
    }

/** The same for its video that isn't analysed yet. */
internal val Undoable.clip: String?
    get() = when (this) {
        is DeletedSet -> set.clip?.fileName
        is RemovedRow -> row.clip?.fileName
        is FilledRows, is AddedWarmups, is TickedSet -> null
    }

/** All sets rest as long as the exercise says. */
internal fun ActiveWorkoutUiState.withoutOwnRest(exerciseId: Int): ActiveWorkoutUiState =
    withRows(exerciseId) { rows -> rows.map { it.copy(restSec = null) } }
        .withSets(exerciseId) { sets -> sets.map { set -> set.copy(row = set.row?.copy(restSec = null)) } }

private fun List<SetLog>.renumbered() = mapIndexed { i, set -> set.copy(setNumber = i + 1) }

/** The set goes, but stays in [ActiveWorkoutUiState.undo]. */
internal fun ActiveWorkoutUiState.withDeletedSet(exerciseId: Int, setIndex: Int): ActiveWorkoutUiState {
    val removed = logOf(exerciseId)?.sets?.getOrNull(setIndex) ?: return this
    return withSets(exerciseId) { sets -> sets.filterIndexed { i, _ -> i != setIndex }.renumbered() }
        .copy(undo = DeletedSet(exerciseId, setIndex, removed))
}

/** The row goes, but stays in [ActiveWorkoutUiState.undo] with [input], what was typed in it. */
internal fun ActiveWorkoutUiState.withoutRow(exerciseId: Int, rowKey: String, input: RowInput?): ActiveWorkoutUiState {
    val index = rowsOf(exerciseId).indexOfFirst { it.key == rowKey }
    if (index < 0) return this
    return withRows(exerciseId) { it.filterIndexed { i, _ -> i != index } }
        .copy(undo = RemovedRow(exerciseId, index, rowsOf(exerciseId)[index], input))
}

/** What the Undo bar says; a set that is gone has the number it had before. */
internal fun ActiveWorkoutUiState.undoText(undo: Undoable): String {
    val types = setTypesOf(undo.exerciseId)
    val sets = logOf(undo.exerciseId)?.sets.orEmpty()
    fun nameWith(type: SetType, index: Int): String {
        val place = index.coerceIn(0, types.size)
        return setNumbers(types.take(place) + type + types.drop(place))[place].name
    }
    return when (undo) {
        is DeletedSet -> "${nameWith(undo.set.setType, undo.index)} deleted"
        is RemovedRow -> "${nameWith(undo.row.setType, sets.size + undo.index)} removed"
        is FilledRows -> "${undo.setCount} sets filled in"
        is TickedSet -> "${setNumbers(types).getOrNull(sets.indexOfFirst { it.timestampMs == undo.setMs })?.name ?: "Set"} logged"
        is AddedWarmups -> if (undo.newKeys.size == 1) "1 warm-up set added" else "${undo.newKeys.size} warm-up sets added"
    }
}

/** Undo: back at its old position. */
internal fun ActiveWorkoutUiState.withUndone(): ActiveWorkoutUiState {
    val state = copy(undo = null)
    if (undo == null || logOf(undo.exerciseId) == null) return state
    fun <T> List<T>.with(index: Int, item: T) = toMutableList().apply { add(index.coerceIn(0, size), item) }
    return when (undo) {
        is DeletedSet -> state.withSets(undo.exerciseId) { it.with(undo.index, undo.set).renumbered() }
        is RemovedRow -> state.withRows(undo.exerciseId) { it.with(undo.index, undo.row) }
        is FilledRows -> state.copy(repeats = repeats - undo.exerciseId).withRows(undo.exerciseId) { rows ->
            rows.filterNot { it.key in undo.newKeys }.map { row -> undo.before.firstOrNull { it.key == row.key } ?: row }
        }
        is AddedWarmups -> state.withRows(undo.exerciseId) { it.withoutAdded(undo) }
        is TickedSet -> state // unticked by the view model, like a tap on the red tick
    }
}

internal fun ActiveWorkoutUiState.withoutExercise(exerciseId: Int): ActiveWorkoutUiState = copy(
    exerciseLogs = workoutSupersets.clean(exerciseLogs.filter { it.exercise.id != exerciseId }).numbered(),
    openRows = openRows - exerciseId,
    targets = targets - exerciseId,
    repeats = repeats - exerciseId,
    templateNotes = templateNotes - exerciseId,
    previousPerformance = previousPerformance - exerciseId,
    openExerciseIds = openExerciseIds - exerciseId
)

/** Does nothing when it's already in the workout, except for its [previousSets]. */
internal fun ActiveWorkoutUiState.withAdded(
    exercise: Exercise, planned: List<OpenRow>, note: String?, supersetGroup: Int?, previousSets: List<SetLog>,
    /** [planned] are the sets of an earlier workout, not a plan. */
    repeatOf: RepeatOf? = null
): ActiveWorkoutUiState {
    val state = copy(previousPerformance = previousPerformance + (exercise.id to previousSets))
    if (logOf(exercise.id) != null) return state
    return state.copy(
        exerciseLogs = exerciseLogs + ExerciseLog(
            exercise = exercise, sets = emptyList(), orderIndex = exerciseLogs.size, supersetGroup = supersetGroup
        ),
        openRows = openRows + (exercise.id to planned.ifEmpty { listOf(OpenRow(rowKey(0))) }),
        targets = if (planned.isEmpty() || repeatOf != null) targets else targets + (exercise.id to planned.mapNotNull { it.target }),
        repeats = if (repeatOf == null) repeats else repeats + (exercise.id to repeatOf),
        templateNotes = if (note == null) templateNotes else templateNotes + (exercise.id to note)
    )
}

/** Changes the order or the supersets; [change] gets the exercises and the place of [exerciseId]. */
internal fun ActiveWorkoutUiState.withOrder(exerciseId: Int, change: (List<ExerciseLog>, Int) -> List<ExerciseLog>): ActiveWorkoutUiState {
    val index = exerciseLogs.indexOfFirst { it.exercise.id == exerciseId }
    return if (index < 0) this else copy(exerciseLogs = change(exerciseLogs, index).numbered())
}

internal fun List<ExerciseLog>.numbered(): List<ExerciseLog> = mapIndexed { index, log -> log.copy(orderIndex = index) }

/**
 * Puts [exercise] in the place of one without logged sets, with its rows and superset. Planned reps, types and rest stay, % and RPE
 * use [maxKg] of the new exercise; a fixed kg is dropped, it says nothing about another exercise.
 */
internal fun ActiveWorkoutUiState.withReplaced(
    exerciseId: Int, exercise: Exercise, maxKg: Double?, previousSets: List<SetLog>
): ActiveWorkoutUiState {
    val old = logOf(exerciseId) ?: return this
    // A row with a video stays with the exercise in the video.
    if (old.sets.isNotEmpty() || logOf(exercise.id) != null || rowsOf(exerciseId).any { it.analysisId != null || it.clip != null }) return this
    val planned = rowsOf(exerciseId).mapNotNull { it.target }.map {
        if (it.loadMode == TargetLoad.KG) it.copy(loadMode = TargetLoad.NONE, targetKg = null) else it
    }
    val weights = TargetWeightCalculator.weightsKg(planned, maxKg, exercise.weightStepKg)
    var next = 0
    val rows = rowsOf(exerciseId).map { row ->
        if (row.target == null) row.copy(weightKg = null, reps = null, style = null)
        else row.copy(target = planned[next], weightKg = weights[next++], maxKg = maxKg, style = null)
    }
    return copy(
        exerciseLogs = exerciseLogs.map { if (it.exercise.id == exerciseId) it.copy(exercise = exercise) else it },
        openRows = openRows - exerciseId + (exercise.id to rows),
        targets = (targets - exerciseId).let { if (planned.isEmpty()) it else it + (exercise.id to planned) },
        repeats = repeats - exerciseId,
        templateNotes = templateNotes - exerciseId,
        previousPerformance = previousPerformance - exerciseId + (exercise.id to previousSets),
        currentExerciseId = if (currentExerciseId == exerciseId) exercise.id else currentExerciseId,
        openExerciseIds = if (exerciseId in openExerciseIds) openExerciseIds - exerciseId + exercise.id else openExerciseIds
    )
}

/**
 * Does the rest start after the set just logged for [exerciseId]? In a superset only when no exercise below it still has its set of
 * this round to do. A plan or a repeated workout says how many sets those have; without one they always come next. Warm-ups and the
 * other sets have their own rounds, and a warm-up only waits for warm-ups.
 */
internal fun ActiveWorkoutUiState.startsRestAfter(exerciseId: Int): Boolean {
    val index = exerciseLogs.indexOfFirst { it.exercise.id == exerciseId }
    if (index < 0) return true
    val isWarmup = exerciseLogs[index].sets.lastOrNull()?.isWarmup == true
    fun done(log: ExerciseLog) = log.sets.count { it.isWarmup == isWarmup }
    val setsDone = done(exerciseLogs[index])
    return workoutSupersets.membersOf(exerciseLogs, index)
        .dropWhile { it.exercise.id != exerciseId }.drop(1)
        .none { log ->
            val id = log.exercise.id
            val alwaysNext = !isWarmup && id !in targets && id !in repeats
            done(log) < setsDone && (alwaysNext || rowsOf(id).any { it.isWarmup == isWarmup })
        }
}

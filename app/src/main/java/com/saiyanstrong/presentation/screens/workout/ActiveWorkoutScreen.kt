package com.saiyanstrong.presentation.screens.workout

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saiyanstrong.domain.model.LiftStyle
import com.saiyanstrong.domain.model.LoadSuggestion
import com.saiyanstrong.domain.model.SaiyanStage
import com.saiyanstrong.domain.model.SetLog
import com.saiyanstrong.domain.model.VideoAnalysisSummary
import com.saiyanstrong.domain.util.HeroPose
import com.saiyanstrong.domain.util.WorkContext
import com.saiyanstrong.domain.util.WorkSummary
import com.saiyanstrong.presentation.components.ConfirmDialog
import com.saiyanstrong.presentation.components.FitText
import com.saiyanstrong.presentation.components.Hero
import com.saiyanstrong.presentation.components.MangaButton
import com.saiyanstrong.presentation.components.MangaIconButton
import com.saiyanstrong.presentation.components.SaiyanSpacing
import com.saiyanstrong.presentation.components.SecondaryButton
import com.saiyanstrong.presentation.components.SmallButton
import com.saiyanstrong.presentation.components.cutBox
import com.saiyanstrong.presentation.components.missingSetsNote
import com.saiyanstrong.presentation.components.panelEnter
import com.saiyanstrong.presentation.theme.LocalAppearance
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.OnInk
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.util.WeightFormatter
import com.saiyanstrong.util.WorkFormatter
import java.util.Calendar
import kotlinx.coroutines.delay

private const val UNDO_MS = 4_000L

internal fun Double.fmtKg(): String = WeightFormatter.format(this).replace(" kg", "")

internal fun LoadSuggestion.label(): String = when (this) {
    is LoadSuggestion.MoreWeight -> "Try ${targetWeightKg.fmtKg()} kg"
    is LoadSuggestion.MoreReps -> "Try $targetReps reps"
    LoadSuggestion.Hold -> "Hold this weight"
    LoadSuggestion.EaseOff -> "Ease off"
}

@Composable
fun ActiveWorkoutScreen(
    onWorkoutFinished: (Long) -> Unit,
    onMinimise: () -> Unit,
    onRecordBarPath: (exerciseId: Int, setIndex: Int, set: SetLog) -> Unit = { _, _, _ -> },
    /** Films a row that isn't ticked: STOP ticks it. [setIndex] = its place in the list, [set] = what it will be. */
    onFilmRow: (row: RowId, setIndex: Int, set: SetLog) -> Unit = { _, _, _ -> },
    onOpenAnalysis: (analysisId: Long) -> Unit = {},
    onOpenExercisePage: (exerciseId: Int) -> Unit = {},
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
    val start by workoutViewModel.start.collectAsStateWithLifecycle()
    val elapsedSeconds = workoutViewModel.elapsedSeconds.collectAsStateWithLifecycle()
    val restSeconds = workoutViewModel.restSeconds.collectAsStateWithLifecycle()
    val defaultRestSeconds by workoutViewModel.defaultRestSeconds.collectAsStateWithLifecycle()
    LaunchedEffect(uiState.completedSessionId) { uiState.completedSessionId?.let(onWorkoutFinished) }
    val asksForNotification by workoutViewModel.asksForNotification.collectAsStateWithLifecycle()
    // Stays until it's answered, also when the rest ends before that.
    var showNotificationQuestion by remember { mutableStateOf(false) }
    val isFirstRest = asksForNotification && uiState.rest != null
    LaunchedEffect(isFirstRest) { if (isFirstRest) showNotificationQuestion = true }
    if (showNotificationQuestion) RestNotificationQuestion(
        onAsked = { showNotificationQuestion = false; workoutViewModel.onNotificationAsked() }, onAllowed = workoutViewModel::onNotificationsAllowed
    )
    var chartOf by rememberSaveable { mutableStateOf<Int?>(null) }
    uiState.exerciseLogs.firstOrNull { it.exercise.id == chartOf }?.exercise?.let { exercise ->
        ProgressSheet(
            exercise.id, exercise.name, onOpenPage = { chartOf = null; onOpenExercisePage(exercise.id) }, onDismiss = { chartOf = null }
        )
    }
    ActiveWorkoutContent(
        uiState = uiState, inputs = workoutViewModel.rowInputs, actions = workoutViewModel,
        startedMs = start.startedMs, elapsedSeconds = { elapsedSeconds.value }, restSeconds = { restSeconds.value },
        defaultRestSeconds = defaultRestSeconds,
        workContext = workContext, liftStyles = liftStyles, analysisSummaries = analysisSummaries,
        onMinimise = onMinimise, onRecordBarPath = onRecordBarPath, onOpenAnalysis = onOpenAnalysis,
        onFilm = { row -> workoutViewModel.setToFilm(row)?.let { (setIndex, set) -> onFilmRow(row, setIndex, set) } },
        onShowChart = { chartOf = it }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ActiveWorkoutContent(
    uiState: ActiveWorkoutUiState,
    inputs: RowInputs,
    actions: WorkoutActions,
    startedMs: Long,
    /** Read only by the clock, so a second redraws nothing else. */
    elapsedSeconds: () -> Int,
    /** The same for the rest: only its bar and its line read it. */
    restSeconds: () -> Int? = { null },
    defaultRestSeconds: Int = REST_DURATION_SECONDS,
    workContext: WorkContext? = null,
    liftStyles: Map<Int, List<LiftStyle>> = emptyMap(),
    analysisSummaries: Map<Long, VideoAnalysisSummary> = emptyMap(),
    onMinimise: () -> Unit = {},
    onRecordBarPath: (exerciseId: Int, setIndex: Int, set: SetLog) -> Unit = { _, _, _ -> },
    onOpenAnalysis: (Long) -> Unit = {},
    onFilm: (RowId) -> Unit = {},
    onShowChart: (exerciseId: Int) -> Unit = {}
) {
    val work = remember(uiState.exerciseLogs, workContext) { workContext?.let { WorkSummary.of(uiState.exerciseLogs, it) } }
    // The bar stays behind the keyboard; the time shows at the top then.
    val isTyping = WindowInsets.isImeVisible
    var showFinishQuestion by remember { mutableStateOf(false) }
    if (showFinishQuestion) ConfirmDialog(
        title = "Finish without this set?",
        message = "A set with a video isn't ticked. If you finish now, the set and its video are gone.",
        confirmLabel = "Finish", dismissLabel = "Go back", onConfirm = actions::onFinishWorkout, onDismiss = { showFinishQuestion = false }
    )

    var showBarFinishQuestion by remember { mutableStateOf(false) }
    // The bar's Finish stands where the tick of the last set was, so it always asks.
    if (showBarFinishQuestion) ConfirmDialog(
        title = "Finish the workout?", message = setsLine(uiState, work), confirmLabel = "Finish", dismissLabel = "Go back",
        onConfirm = actions::onFinishWorkout, onDismiss = { showBarFinishQuestion = false }
    )
    /** Where the bar sends the user: an exercise, and with a row to its kg cell. */
    var goTo by remember { mutableStateOf<GoTo?>(null) }
    var askKgIn by remember { mutableStateOf<RowId?>(null) }

    Column(Modifier.fillMaxSize().background(LocalManga.current.paper).imePadding()) {
        WorkoutTopBar(
            elapsedSeconds,
            status = { restSeconds()?.takeIf { isTyping }?.let { "Rest ${formatElapsed(it)}" } ?: setsLine(uiState, work) },
            canFinish = uiState.exerciseLogs.any { it.sets.isNotEmpty() }, onMinimise = onMinimise,
            onFinish = { if (uiState.openVideos().isEmpty()) actions.onFinishWorkout() else showFinishQuestion = true }
        )
        Box(Modifier.fillMaxWidth().weight(1f)) {
            when {
                !uiState.isLoaded -> Unit
                uiState.exerciseLogs.isEmpty() -> BlankPage(actions::onAddExerciseClicked)
                else -> {
                    // Coming back to a running workout starts at the exercise being done; 0 = the line with the details.
                    val listState = rememberLazyListState(uiState.currentBlock().let { if (it > 0) it + 1 else 0 })
                    KeepInPlace(listState, uiState)
                    LaunchedEffect(goTo) {
                        val target = goTo ?: return@LaunchedEffect
                        val index = workoutSupersets.blocks(uiState.exerciseLogs).indexOfFirst { block -> block.any { it.exercise.id == target.exerciseId } }
                        if (index >= 0) listState.animateScrollToItem(index + 1)
                        askKgIn = target.rowKey?.let { RowId(target.exerciseId, it) }
                        goTo = null
                    }
                    LazyColumn(
                        Modifier.fillMaxSize(), state = listState,
                        contentPadding = PaddingValues(SaiyanSpacing.Gap), verticalArrangement = Arrangement.spacedBy(SaiyanSpacing.Gap)
                    ) {
                        item(key = "details") { WorkoutDetails(uiState, startedMs, work) }
                        itemsIndexed(workoutSupersets.blocks(uiState.exerciseLogs), key = { _, block -> block.first().exercise.id }) { index, block ->
                            val isOpen = uiState.isOpen(block)
                            val move = if (LocalAppearance.current.movingPanels) Modifier.animateItem() else Modifier
                            // The ones further down come in by scrolling, so they are simply there.
                            SupersetFrame(block.size, if (index < 4) move.panelEnter(index) else move) {
                                block.forEach { log ->
                                    val exercise = uiState.viewOf(log, liftStyles[log.exercise.id].orEmpty(), defaultRestSeconds)
                                    if (isOpen) ExercisePanel(
                                        exercise, inputs, actions, restSeconds = restSeconds, defaultRestSeconds = defaultRestSeconds, workContext = workContext,
                                        analysisSummaries = analysisSummaries, onRecordBarPath = onRecordBarPath, onOpenAnalysis = onOpenAnalysis,
                                        askKgIn = askKgIn?.takeIf { it.exerciseId == exercise.id }?.key, onAskedForKg = { askKgIn = null },
                                        onShowChart = { onShowChart(exercise.id) }
                                    ) else ClosedExercise(exercise, onOpen = { actions.onOpenExercise(exercise.id) })
                                }
                            }
                        }
                        item(key = "add") { SecondaryButton("Add exercise", actions::onAddExerciseClicked, Modifier.fillMaxWidth()) }
                    }
                }
            }
            uiState.undo?.let { UndoBar(it, uiState.undoText(it), actions, Modifier.align(Alignment.BottomCenter)) }
        }
        if (uiState.isLoaded && !isTyping) WorkoutBar(
            uiState, inputs, restSeconds, actions,
            onFinish = { if (uiState.openVideos().isEmpty()) showBarFinishQuestion = true else showFinishQuestion = true },
            onGoTo = { exerciseId, rowKey -> actions.onOpenExercise(exerciseId); goTo = GoTo(exerciseId, rowKey) },
            onFilm = onFilm
        )
    }

    if (uiState.isExercisePickerVisible) {
        val inWorkout = uiState.exerciseLogs.map { it.exercise.id }.toSet()
        ExercisePickerSheet(
            exercises = if (uiState.replacingExerciseId == null) uiState.availableExercises
            else uiState.availableExercises.filterNot { it.id in inWorkout },
            usage = uiState.exerciseUsage,
            onExerciseSelected = actions::onExerciseSelected,
            onDismiss = actions::onExercisePickerDismissed
        )
    }
}

private data class GoTo(val exerciseId: Int, val rowKey: String?)

/** When exercises open or close, the one being done stays at its height on the screen. */
@Composable
private fun KeepInPlace(listState: LazyListState, uiState: ActiveWorkoutUiState) {
    val shown = remember { object { var openIds = uiState.openExerciseIds } }
    SideEffect {
        if (shown.openIds == uiState.openExerciseIds) return@SideEffect
        shown.openIds = uiState.openExerciseIds
        val index = uiState.currentBlock()
        if (index < 0) return@SideEffect
        val key = workoutSupersets.blocks(uiState.exerciseLogs)[index].first().exercise.id
        // Where it was a moment ago; 1 = the line with the details above the exercises.
        listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }?.let { listState.requestScrollToItem(index + 1, -it.offset) }
    }
}

@Composable
private fun WorkoutTopBar(elapsedSeconds: () -> Int, status: () -> String, canFinish: Boolean, onMinimise: () -> Unit, onFinish: () -> Unit) {
    val colors = LocalManga.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = SaiyanSpacing.Gap).padding(top = 8.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        MangaIconButton(Icons.Default.KeyboardArrowDown, "Minimise", onMinimise)
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Clock(elapsedSeconds)
            Status(status)
        }
        SmallButton("Finish", onFinish, enabled = canFinish)
    }
}

@Composable
private fun Clock(elapsedSeconds: () -> Int) =
    FitText(formatElapsed(elapsedSeconds()), SaiyanType.MovingNumber.copy(fontSize = 24.sp, lineHeight = 30.sp), LocalManga.current.ink, centered = true)

@Composable
private fun Status(text: () -> String) = Text(text(), style = SaiyanType.Small, color = LocalManga.current.ink, textAlign = TextAlign.Center)

/** "2 sets, 8.4 kJ" */
private fun setsLine(uiState: ActiveWorkoutUiState, work: WorkSummary?): String {
    val sets = uiState.exerciseLogs.sumOf { it.sets.size }
    return when (sets) {
        0 -> "No sets yet"
        1 -> "1 set"
        else -> "$sets sets"
    } + work?.kilojoules?.takeIf { sets > 0 }?.let { ", ${WorkFormatter.format(it, work.estimated)}" }.orEmpty()
}

/** Above the exercises, so it scrolls away: the workout's name, kWh and tonnage. */
@Composable
private fun WorkoutDetails(uiState: ActiveWorkoutUiState, startedMs: Long, work: WorkSummary?) = Column {
    val colors = LocalManga.current
    FitText(workoutTitle(startedMs), SaiyanType.Title, colors.ink)
    val sets = uiState.exerciseLogs.flatMap { it.sets }
    if (sets.isNotEmpty()) {
        Text(
            listOfNotNull(
                work?.kilojoules?.let { WorkFormatter.formatKwh(it, work.estimated) },
                "${WeightFormatter.formatVolume(sets.sumOf { it.volumeKg })} tonnage",
                work?.let { missingSetsNote(it.missingSets) }
            ).joinToString(" · "),
            style = SaiyanType.Small, color = colors.muted
        )
    }
}

/** A thick line on the left joins the exercises of a superset; a single exercise stands alone. */
@Composable
private fun SupersetFrame(size: Int, modifier: Modifier, exercises: @Composable () -> Unit) {
    val ink = LocalManga.current.ink
    val line = if (size < 2) Modifier else Modifier.drawBehind { drawRect(ink, size = Size(8.dp.toPx(), this.size.height)) }.padding(start = 16.dp)
    Column(modifier.then(line), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (size > 1) Row(
            Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Link, contentDescription = null, tint = ink, modifier = Modifier.size(22.dp))
            FitText("SUPERSET", SaiyanType.Title, ink, Modifier.weight(1f))
            Text(if (size == 2) "Rest after both" else "Rest after all $size", style = SaiyanType.Small, color = ink)
        }
        exercises()
    }
}

@Composable
private fun BlankPage(onAddExercise: () -> Unit) {
    val colors = LocalManga.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(SaiyanSpacing.Screen),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(SaiyanSpacing.Gap)
    ) {
        Hero(
            HeroPose.PRESS, SaiyanStage.BASE,
            Modifier.fillMaxWidth().height(260.dp).cutBox("blank page", colors.panel, colors.ink, dashed = true, clip = true)
        )
        FitText("A blank page", SaiyanType.Display, colors.ink, centered = true)
        Text("Add your first exercise to start drawing.", style = SaiyanType.Body, color = colors.ink, textAlign = TextAlign.Center)
        MangaButton("Add exercise", onAddExercise, Modifier.fillMaxWidth())
    }
}

private fun ActiveWorkoutUiState.undoText(undo: Undoable): String = when (undo) {
    is DeletedSet -> "Set ${undo.index + 1} deleted"
    is RemovedRow -> "Set ${logOf(undo.exerciseId)?.sets.orEmpty().size + undo.index + 1} removed"
    is FilledRows -> "${undo.setCount} sets filled in"
    is TickedSet -> "Set ${undo.setNumber} logged"
    is AddedWarmups -> if (undo.newKeys.size == 1) "1 warm-up set added" else "${undo.newKeys.size} warm-up sets added"
}

/** For a few seconds after a swipe, "Same as last time" or a tick in the bar. When it goes away by itself, a swiped set is gone for good. */
@Composable
private fun UndoBar(undo: Undoable, text: String, actions: WorkoutActions, modifier: Modifier) {
    val accessibility = LocalAccessibilityManager.current
    LaunchedEffect(undo) {
        delay(accessibility?.calculateRecommendedTimeoutMillis(UNDO_MS, containsText = true, containsControls = true) ?: UNDO_MS)
        actions.onUndoGone()
    }
    val ink = LocalManga.current.ink
    OnInk {
        Row(
            modifier.fillMaxWidth().padding(8.dp).background(ink).padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text, style = SaiyanType.Body, color = LocalManga.current.ink, modifier = Modifier.weight(1f))
            SmallButton("Undo", actions::onUndo)
        }
    }
}

/** "Evening workout", from the time it started. */
private fun workoutTitle(startedMs: Long): String =
    when (Calendar.getInstance().apply { timeInMillis = startedMs }.get(Calendar.HOUR_OF_DAY)) {
        in 0..4 -> "Night workout"
        in 5..11 -> "Morning workout"
        in 12..16 -> "Afternoon workout"
        else -> "Evening workout"
    }

package com.zudon.app.presentation.screens.workout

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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zudon.app.domain.model.LiftStyle
import com.zudon.app.domain.model.LoadSuggestion
import com.zudon.app.domain.model.SetLog
import com.zudon.app.domain.model.VideoAnalysisSummary
import com.zudon.app.domain.usecase.LiftMax
import com.zudon.app.domain.util.HeroPose
import com.zudon.app.domain.util.LiftArt
import com.zudon.app.domain.util.SetPlace
import com.zudon.app.domain.util.WorkContext
import com.zudon.app.domain.util.WorkSummary
import com.zudon.app.presentation.components.ConfirmDialog
import com.zudon.app.presentation.components.FitText
import com.zudon.app.presentation.components.MangaButton
import com.zudon.app.presentation.components.MangaIconButton
import com.zudon.app.presentation.components.NumberPadLayout
import com.zudon.app.presentation.components.PadState
import com.zudon.app.presentation.components.ZudonSpacing
import com.zudon.app.presentation.components.SecondaryButton
import com.zudon.app.presentation.components.SketchPicture
import com.zudon.app.presentation.components.SmallButton
import com.zudon.app.presentation.components.cutBox
import com.zudon.app.presentation.components.missingSetsNote
import com.zudon.app.presentation.components.panelEnter
import com.zudon.app.presentation.theme.LocalAppearance
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.OnInk
import com.zudon.app.presentation.theme.ZudonType
import com.zudon.app.util.WeightFormatter
import com.zudon.app.util.WorkFormatter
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
    onThrownAway: () -> Unit,
    onMinimise: () -> Unit,
    onRecordBarPath: (exerciseId: Int, place: SetPlace, set: SetLog) -> Unit = { _, _, _ -> },
    /** Films a row that isn't ticked: STOP ticks it. [place] = where it will be then, [set] = what it will be. */
    onFilmRow: (row: RowId, place: SetPlace, set: SetLog) -> Unit = { _, _, _ -> },
    onOpenAnalysis: (analysisId: Long, place: SetPlace?) -> Unit = { _, _ -> },
    onOpenClip: (exerciseId: Int, place: SetPlace, set: SetLog) -> Unit = { _, _, _ -> },
    onOpenExercisePage: (exerciseId: Int) -> Unit = {},
    /** Results from the bar-path screen (see NavGraph), consumed once applied. */
    barPathLink: String? = null,
    barPathReps: String? = null,
    onBarPathLinkConsumed: () -> Unit = {},
    onBarPathRepsConsumed: () -> Unit = {},
    workoutViewModel: ActiveWorkoutViewModel = hiltViewModel(),
    maxViewModel: WorkoutMaxViewModel = hiltViewModel()
) {
    LaunchedEffect(barPathLink) { barPathLink?.let { workoutViewModel.videoLinks.onLinked(it); onBarPathLinkConsumed() } }
    LaunchedEffect(barPathReps) { barPathReps?.let { workoutViewModel.videoLinks.onRepsUpdate(it); onBarPathRepsConsumed() } }
    val analysisSummaries by workoutViewModel.analysisSummaries.collectAsStateWithLifecycle()
    val liftStyles by workoutViewModel.liftStyles.collectAsStateWithLifecycle()
    val workContext by workoutViewModel.workContext.collectAsStateWithLifecycle()
    val uiState by workoutViewModel.uiState.collectAsStateWithLifecycle()
    val start by workoutViewModel.start.collectAsStateWithLifecycle()
    val elapsedSeconds = workoutViewModel.elapsedSeconds.collectAsStateWithLifecycle()
    val restSeconds = workoutViewModel.restSeconds.collectAsStateWithLifecycle()
    val defaultRestSeconds by workoutViewModel.defaultRestSeconds.collectAsStateWithLifecycle()
    val hasOwnPad by workoutViewModel.hasOwnPad.collectAsStateWithLifecycle()
    // Another app, the phone locked or turned, or another screen on top.
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { workoutViewModel.onStopTyping() }
    LaunchedEffect(uiState.completedSessionId) { uiState.completedSessionId?.let(onWorkoutFinished) }
    LaunchedEffect(uiState.isThrownAway) { if (uiState.isThrownAway) onThrownAway() }
    val asksForNotification by workoutViewModel.asksForNotification.collectAsStateWithLifecycle()
    // Stays until it's answered, also when the rest ends before that.
    var showNotificationQuestion by remember { mutableStateOf(false) }
    val isFirstRest = asksForNotification && uiState.rest != null
    LaunchedEffect(isFirstRest) { if (isFirstRest) showNotificationQuestion = true }
    if (showNotificationQuestion) RestNotificationQuestion(
        onAsked = { showNotificationQuestion = false; workoutViewModel.onNotificationAsked() }, onAllowed = workoutViewModel::onNotificationsAllowed
    )
    val maxes by maxViewModel.maxes.collectAsStateWithLifecycle()
    // Once the whole workout is there, not for each of its exercises.
    val exerciseIds = remember(uiState.isLoaded, uiState.exerciseLogs) {
        if (uiState.isLoaded) uiState.exerciseLogs.map { it.exercise.id }.toSet() else emptySet()
    }
    LaunchedEffect(exerciseIds) { maxViewModel.onShow(exerciseIds) }
    var chartOf by rememberSaveable { mutableStateOf<Int?>(null) }
    uiState.exerciseLogs.firstOrNull { it.exercise.id == chartOf }?.exercise?.let { exercise ->
        ProgressSheet(
            exercise.id, exercise.name, maxes[exercise.id], onDismiss = { chartOf = null },
            onOpenPage = { chartOf = null; workoutViewModel.onLeaveRunning(); onOpenExercisePage(exercise.id) }
        )
    }
    /** Filming a set again whose video isn't analysed yet: its place, and what opens the camera. */
    var replaceQuestion by remember { mutableStateOf<Pair<SetPlace, () -> Unit>?>(null) }
    replaceQuestion?.let { (place, film) ->
        ConfirmDialog(
            title = "Replace the video of ${place.number.inText}?", message = "It isn't analysed yet. It goes when the new one is there.",
            confirmLabel = "Film again", dismissLabel = "Keep it", onConfirm = film, onDismiss = { replaceQuestion = null }
        )
    }
    fun asking(set: SetLog, place: SetPlace, film: () -> Unit) = if (set.clip == null) film() else replaceQuestion = place to film
    ActiveWorkoutContent(
        uiState = uiState, inputs = workoutViewModel.rowInputs, actions = workoutViewModel,
        start = start, elapsedSeconds = { elapsedSeconds.value }, restSeconds = { restSeconds.value },
        defaultRestSeconds = defaultRestSeconds,
        workContext = workContext, liftStyles = liftStyles, maxes = maxes, analysisSummaries = analysisSummaries,
        onMinimise = { workoutViewModel.onLeaveRunning(); onMinimise() },
        onRecordBarPath = { id, setIndex, set ->
            workoutViewModel.uiState.value.setPlaceAt(id, setIndex)?.let { place -> asking(set, place) { onRecordBarPath(id, place, set) } }
        },
        onOpenAnalysis = { onOpenAnalysis(it, workoutViewModel.uiState.value.placeOfAnalysis(it)) },
        onOpenClip = { id, setIndex, _ ->
            workoutViewModel.onStopTyping() // the analysis uses the kg and reps that are in the cells now
            val state = workoutViewModel.uiState.value
            val set = state.logOf(id)?.sets?.getOrNull(setIndex)
            val place = state.setPlaceAt(id, setIndex)
            if (set != null && place != null) onOpenClip(id, place, set)
        },
        onFilm = { row ->
            workoutViewModel.setToFilm(row)?.let { (setIndex, set) ->
                workoutViewModel.uiState.value.setPlaceAt(row.exerciseId, setIndex, nextRow = row.key)
                    ?.let { place -> asking(set, place) { onFilmRow(row, place, set) } }
            }
        },
        onShowChart = { chartOf = it }, hasOwnPad = hasOwnPad
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ActiveWorkoutContent(
    uiState: ActiveWorkoutUiState,
    inputs: RowInputs,
    actions: WorkoutActions,
    start: WorkoutStart,
    /** Read only by the clock, so a second redraws nothing else. */
    elapsedSeconds: () -> Int,
    /** The same for the rest: only its bar and its line read it. */
    restSeconds: () -> Int? = { null },
    defaultRestSeconds: Int = REST_DURATION_SECONDS,
    workContext: WorkContext? = null,
    liftStyles: Map<Int, List<LiftStyle>> = emptyMap(),
    maxes: Map<Int, LiftMax> = emptyMap(),
    analysisSummaries: Map<Long, VideoAnalysisSummary> = emptyMap(),
    onMinimise: () -> Unit = {},
    onRecordBarPath: (exerciseId: Int, setIndex: Int, set: SetLog) -> Unit = { _, _, _ -> },
    onOpenAnalysis: (Long) -> Unit = {},
    onOpenClip: (exerciseId: Int, setIndex: Int, set: SetLog) -> Unit = { _, _, _ -> },
    onFilm: (RowId) -> Unit = {},
    onShowChart: (exerciseId: Int) -> Unit = {},
    /** false = the phone's keyboard types the numbers. */
    hasOwnPad: Boolean = false
) {
    val title = @Composable { WorkoutTitle(start, draft = { uiState.toDraft(start, inputs.all.value) }, actions) }
    val work = remember(uiState.exerciseLogs, workContext) { workContext?.let { WorkSummary.of(uiState.exerciseLogs, it) } }
    // The bar stays behind the keyboard, and the pad takes its place; the time shows at the top then.
    val pad = if (hasOwnPad) remember { PadState() } else null
    val isTyping = WindowInsets.isImeVisible || pad?.isOpen == true
    var finishQuestion by remember { mutableStateOf<FinishQuestion?>(null) }
    finishQuestion?.let {
        ConfirmDialog(
            title = it.title, message = it.message, confirmLabel = "Finish", dismissLabel = "Go back",
            onConfirm = actions::onFinishWorkout, onDismiss = { finishQuestion = null }
        )
    }
    /** true = something isn't ticked, and the app asks about it. */
    fun asksBeforeFinish(): Boolean {
        finishQuestion = finishQuestion(uiState.typedButNotTicked(inputs.all.value), hasOpenVideo = uiState.openVideos().isNotEmpty() || uiState.openClips().isNotEmpty())
        return finishQuestion != null
    }

    var showBarFinishQuestion by remember { mutableStateOf(false) }
    // The bar's Finish stands where the tick of the last set was, so it always asks.
    if (showBarFinishQuestion) ConfirmDialog(
        title = "Finish the workout?", message = setsLine(uiState, work), confirmLabel = "Finish", dismissLabel = "Go back",
        onConfirm = actions::onFinishWorkout, onDismiss = { showBarFinishQuestion = false }
    )
    /** Where the bar sends the user: an exercise, and with a row to its kg cell. */
    var goTo by remember { mutableStateOf<GoTo?>(null) }
    var askKgIn by remember { mutableStateOf<RowId?>(null) }

    NumberPadLayout(pad, Modifier.background(LocalManga.current.paper).imePadding()) {
        WorkoutTopBar(
            elapsedSeconds,
            status = { restSeconds()?.takeIf { isTyping }?.let { "Rest ${formatElapsed(it)}" } ?: setsLine(uiState, work) },
            canFinish = uiState.exerciseLogs.any { it.sets.isNotEmpty() }, onMinimise = onMinimise,
            onFinish = { if (!asksBeforeFinish()) actions.onFinishWorkout() }
        )
        Box(Modifier.fillMaxWidth().weight(1f)) {
            when {
                !uiState.isLoaded -> Unit
                uiState.exerciseLogs.isEmpty() -> BlankPage(title, actions::onAddExerciseClicked)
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
                        contentPadding = PaddingValues(ZudonSpacing.Gap), verticalArrangement = Arrangement.spacedBy(ZudonSpacing.Gap)
                    ) {
                        item(key = "details") { WorkoutDetails(title, uiState, work) }
                        itemsIndexed(workoutSupersets.blocks(uiState.exerciseLogs), key = { _, block -> block.first().exercise.id }) { index, block ->
                            val isOpen = uiState.isOpen(block)
                            val move = if (LocalAppearance.current.movingPanels) Modifier.animateItem() else Modifier
                            // The ones further down come in by scrolling, so they are simply there.
                            SupersetFrame(block.size, if (index < 4) move.panelEnter(index) else move) {
                                block.forEach { log ->
                                    val exercise = uiState.viewOf(log, liftStyles[log.exercise.id].orEmpty(), defaultRestSeconds, maxes[log.exercise.id])
                                    if (isOpen) ExercisePanel(
                                        exercise, inputs, actions, restSeconds = restSeconds, defaultRestSeconds = defaultRestSeconds, workContext = workContext,
                                        analysisSummaries = analysisSummaries, onRecordBarPath = onRecordBarPath, onOpenAnalysis = onOpenAnalysis,
                                        onOpenClip = onOpenClip, askKgIn = askKgIn?.takeIf { it.exerciseId == exercise.id }?.key, onAskedForKg = { askKgIn = null },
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
            onFinish = { if (!asksBeforeFinish()) showBarFinishQuestion = true },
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
        Modifier.fillMaxWidth().padding(horizontal = ZudonSpacing.Gap).padding(top = 8.dp, bottom = 6.dp),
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
    FitText(formatElapsed(elapsedSeconds()), ZudonType.MovingNumber.copy(fontSize = 24.sp, lineHeight = 30.sp), LocalManga.current.ink, centered = true)

@Composable
private fun Status(text: () -> String) = Text(text(), style = ZudonType.Small, color = LocalManga.current.ink, textAlign = TextAlign.Center)

/** "2 sets, 8.4 kJ" */
private fun setsLine(uiState: ActiveWorkoutUiState, work: WorkSummary?): String {
    val sets = uiState.exerciseLogs.sumOf { it.sets.size }
    return when (sets) {
        0 -> "No sets yet"
        1 -> "1 set"
        else -> "$sets sets"
    } + work?.kilojoules?.takeIf { sets > 0 }?.let { ", ${WorkFormatter.format(it, work.estimated)}" }.orEmpty()
}

/** Above the exercises, so it scrolls away: the workout's name and note, kWh and tonnage. */
@Composable
private fun WorkoutDetails(title: @Composable () -> Unit, uiState: ActiveWorkoutUiState, work: WorkSummary?) = Column {
    val colors = LocalManga.current
    title()
    val sets = uiState.exerciseLogs.flatMap { it.sets }
    if (sets.isNotEmpty()) {
        Text(
            listOfNotNull(
                work?.kilojoules?.let { WorkFormatter.formatKwh(it, work.estimated) },
                "${WeightFormatter.formatVolume(sets.sumOf { it.volumeKg })} tonnage",
                work?.let { missingSetsNote(it.missingSets) }
            ).joinToString(" · "),
            style = ZudonType.Small, color = colors.muted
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
            FitText("SUPERSET", ZudonType.Title, ink, Modifier.weight(1f))
            Text(if (size == 2) "Rest after both" else "Rest after all $size", style = ZudonType.Small, color = ink)
        }
        exercises()
    }
}

@Composable
private fun BlankPage(title: @Composable () -> Unit, onAddExercise: () -> Unit) {
    val colors = LocalManga.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(ZudonSpacing.Screen),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(ZudonSpacing.Gap)
    ) {
        Column { title() }
        SketchPicture(
            LiftArt(null, HeroPose.PRESS),
            Modifier.fillMaxWidth().height(260.dp).cutBox("blank page", colors.panel, colors.ink, dashed = true, clip = true)
        )
        FitText("A blank page", ZudonType.Display, colors.ink, centered = true)
        Text("Add your first exercise to start drawing.", style = ZudonType.Body, color = colors.ink, textAlign = TextAlign.Center)
        MangaButton("Add exercise", onAddExercise, Modifier.fillMaxWidth())
    }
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
            Text(text, style = ZudonType.Body, color = LocalManga.current.ink, modifier = Modifier.weight(1f))
            SmallButton("Undo", actions::onUndo)
        }
    }
}

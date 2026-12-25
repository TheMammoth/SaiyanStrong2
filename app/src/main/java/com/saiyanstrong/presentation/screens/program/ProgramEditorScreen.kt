package com.saiyanstrong.presentation.screens.program

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.saiyanstrong.domain.model.ActiveProgram
import com.saiyanstrong.domain.model.Program
import com.saiyanstrong.domain.model.ProgramDay
import com.saiyanstrong.domain.model.WeekChange
import com.saiyanstrong.domain.repository.ProgramRepository
import com.saiyanstrong.domain.repository.SessionRepository
import com.saiyanstrong.domain.util.HeroPose
import com.saiyanstrong.domain.util.LiftArt
import com.saiyanstrong.domain.util.ProgramDayState
import com.saiyanstrong.domain.util.ProgramDays
import com.saiyanstrong.presentation.components.ConfirmDialog
import com.saiyanstrong.presentation.components.ExercisePicture
import com.saiyanstrong.presentation.components.LiftRow
import com.saiyanstrong.presentation.components.MangaButton
import com.saiyanstrong.presentation.components.MangaIconButton
import com.saiyanstrong.presentation.components.MangaMenu
import com.saiyanstrong.presentation.components.MenuEntry
import com.saiyanstrong.presentation.components.SaiyanSpacing
import com.saiyanstrong.presentation.components.ScreenHeader
import com.saiyanstrong.presentation.components.SmallButton
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.presentation.theme.SaiyanType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProgramEditorUiState(
    /** null while loading. */
    val program: Program? = null,
    /** The program running now, this one or another. */
    val active: ActiveProgram? = null,
    /** Program day id → done, skipped or today in this run; empty when this program isn't running. */
    val dayStates: Map<Long, ProgramDayState> = emptyMap(),
    /** The program is being changed or deleted, which takes a moment when it's long. */
    val isWorking: Boolean = false
) {
    val isRunning: Boolean get() = program != null && active?.program?.id == program.id
    /** The week the user is in; null = not running. */
    val currentWeek: Int? get() = active?.position?.week?.takeIf { isRunning }
}

/** Every change is saved at once; the days are edited in the template editor. */
@HiltViewModel
class ProgramEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val programRepository: ProgramRepository,
    sessionRepository: SessionRepository
) : ViewModel() {

    private val programId: Long = savedStateHandle["programId"] ?: -1L
    private val isWorking = MutableStateFlow(false)

    /** This program's run, with what is done in it. */
    private val run: Flow<Pair<ActiveProgram?, Map<Long, ProgramDayState>>> =
        combine(programRepository.getActiveProgram(), sessionRepository.getAllSessions()) { active, sessions ->
            val isThis = active?.program?.id == programId
            active to if (active == null || !isThis) emptyMap() else ProgramDays.states(active, ProgramDays.doneDayIds(active.startedMs, sessions))
        }.distinctUntilChanged()

    val uiState: StateFlow<ProgramEditorUiState> = combine(programRepository.getPrograms(), run, isWorking) { programs, (active, states), working ->
        ProgramEditorUiState(programs.firstOrNull { it.id == programId }, active, states, working)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProgramEditorUiState())

    fun onSaveSettings(name: String, weeks: Int, daysPerWeek: Int) = work { programRepository.updateProgram(programId, name, weeks, daysPerWeek) }

    fun onCopyWeek(week: Int, change: WeekChange) = work { programRepository.copyToNextWeek(programId, week, change) }

    fun onStart() {
        viewModelScope.launch { programRepository.startProgram(programId) }
    }

    fun onStop() {
        viewModelScope.launch { programRepository.stopProgram() }
    }

    fun onDelete(onDeleted: () -> Unit) = work {
        programRepository.deleteProgram(programId)
        onDeleted()
    }

    /** One job at a time. */
    private fun work(job: suspend () -> Unit) {
        if (!isWorking.compareAndSet(expect = false, update = true)) return
        viewModelScope.launch {
            try {
                job()
            } finally {
                isWorking.value = false
            }
        }
    }
}

/** [todayCard] = the day of the running program with Start, Back and Skip. */
@Composable
fun ProgramEditorScreen(
    onBack: () -> Unit, onEditDay: (templateId: Long) -> Unit, todayCard: @Composable () -> Unit, viewModel: ProgramEditorViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    ProgramEditorContent(
        uiState = uiState, onBack = onBack, onEditDay = onEditDay, onSaveSettings = viewModel::onSaveSettings,
        onCopyWeek = viewModel::onCopyWeek, onStart = viewModel::onStart, onStop = viewModel::onStop,
        onDelete = { viewModel.onDelete(onBack) }, todayCard = todayCard
    )
}

private enum class EditorDialog { SETTINGS, DELETE, STOP, SWITCH }

@Composable
private fun ProgramEditorContent(
    uiState: ProgramEditorUiState,
    onBack: () -> Unit = {},
    onEditDay: (Long) -> Unit = {},
    onSaveSettings: (String, Int, Int) -> Unit = { _, _, _ -> },
    onCopyWeek: (Int, WeekChange) -> Unit = { _, _ -> },
    onStart: () -> Unit = {},
    onStop: () -> Unit = {},
    onDelete: () -> Unit = {},
    todayCard: @Composable () -> Unit = {}
) {
    val program = uiState.program
    var dialog by rememberSaveable { mutableStateOf<EditorDialog?>(null) }
    var copyFromWeek by rememberSaveable { mutableStateOf<Int?>(null) }
    /** null = not touched yet: the week the user is in, or the first. */
    var pickedWeeks by rememberSaveable { mutableStateOf<List<Int>?>(null) }
    val openWeeks = pickedWeeks ?: listOf(uiState.currentWeek ?: 1)
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    Scaffold(
        containerColor = LocalManga.current.paper,
        bottomBar = {
            // While it runs, the red button is on today's card.
            if (program != null && !uiState.isRunning) MangaButton(
                "Start program", { if (uiState.active != null) dialog = EditorDialog.SWITCH else onStart() },
                Modifier.fillMaxWidth().padding(SaiyanSpacing.Screen), enabled = program.days.any { it.template.exercises.isNotEmpty() }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            ScreenHeader(title = program?.name.orEmpty(), onBack = onBack, actions = {
                if (program != null) Box(Modifier.padding(end = 12.dp)) { ProgramMenu(uiState.isRunning, onPick = { dialog = it }) }
            })
            if (program != null) LazyColumn(
                state = listState,
                contentPadding = PaddingValues(horizontal = SaiyanSpacing.Screen, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "top") {
                    Column {
                        if (uiState.isRunning) todayCard()
                        ContentsTitle(program, uiState.currentWeek, onGoToWeek = { week ->
                            if (week !in openWeeks) pickedWeeks = openWeeks + week
                            // The top is one item, so a week has its own number as its place.
                            scope.launch { listState.animateScrollToItem(week) }
                        })
                    }
                }
                items((1..program.weeks).toList(), key = { "week_$it" }) { week ->
                    val isOpen = week in openWeeks
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val days = program.daysOfWeek(week)
                        WeekLine(
                            week, days.map { day ->
                                DayBox(
                                    day.position.day, uiState.dayStates[day.id] ?: ProgramDayState.OPEN,
                                    isEmpty = uiState.isRunning && day.template.exercises.isEmpty()
                                )
                            },
                            isCurrent = week == uiState.currentWeek, isOpen = isOpen,
                            onTap = { pickedWeeks = if (isOpen) openWeeks - week else openWeeks + week }
                        )
                        if (isOpen) {
                            days.forEach { day -> DayRow(day, uiState.dayStates[day.id], onClick = { onEditDay(day.template.id) }) }
                            if (week < program.weeks) SmallButton(
                                "Copy to week ${week + 1}", { copyFromWeek = week }, Modifier.fillMaxWidth(), seed = "copy week $week"
                            )
                        }
                    }
                }
            }
        }
    }

    if (uiState.isWorking) WorkingDialog("Working on your program…")
    if (program == null) return
    copyFromWeek?.let { week ->
        CopyWeekDialog(
            week = week, replacesExercises = program.daysOfWeek(week + 1).any { it.template.exercises.isNotEmpty() },
            onCopy = { onCopyWeek(week, it) }, onDismiss = { copyFromWeek = null }
        )
    }
    val close = { dialog = null }
    when (dialog) {
        EditorDialog.SETTINGS -> ProgramSettingsDialog(program, onSave = onSaveSettings, onDismiss = close)
        EditorDialog.DELETE -> ConfirmDialog(
            title = "Delete program?", message = "\"${program.name}\" and all its days will be deleted. Your logged workouts stay.",
            onConfirm = onDelete, onDismiss = close
        )
        EditorDialog.STOP -> ConfirmDialog(
            title = "Stop program?", message = "Your place (${uiState.active?.position?.label}) will be lost. Your logged workouts stay.",
            confirmLabel = "Stop", onConfirm = onStop, onDismiss = close
        )
        EditorDialog.SWITCH -> ConfirmDialog(
            title = "Start this program?", message = "\"${uiState.active?.program?.name}\" is running now. It will be stopped and its place lost.",
            confirmLabel = "Start", onConfirm = onStart, onDismiss = close
        )
        null -> Unit
    }
}

@Composable
private fun ProgramMenu(isRunning: Boolean, onPick: (EditorDialog) -> Unit) {
    var isOpen by remember { mutableStateOf(false) }
    MangaIconButton(Icons.Default.MoreVert, "Program options", { isOpen = true })
    MangaMenu("program menu", isOpen, onDismiss = { isOpen = false }) {
        buildList {
            add(MenuEntry("Name, weeks and days") { onPick(EditorDialog.SETTINGS) })
            if (isRunning) add(MenuEntry("Stop program") { onPick(EditorDialog.STOP) })
            add(MenuEntry("Delete program", isDelete = true) { onPick(EditorDialog.DELETE) })
        }
    }
}

/** "Contents" and, while the program runs, the week the user is in. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ContentsTitle(program: Program, currentWeek: Int?, onGoToWeek: (Int) -> Unit) {
    val colors = LocalManga.current
    Column {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) { Text("Contents", style = SaiyanType.Title, color = colors.ink) }
            if (currentWeek != null) Box(
                Modifier.heightIn(min = 48.dp).clickable(onClickLabel = "Go to this week", role = Role.Button) { onGoToWeek(currentWeek) },
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    "Week $currentWeek of ${program.weeks}", style = SaiyanType.Body.copy(textDecoration = TextDecoration.Underline), color = colors.ink
                )
            }
        }
        Text("${program.sizeLabel()}. Tap a week to open it, then a day to plan it.", style = SaiyanType.Small, color = colors.muted)
    }
}

/** A day of an open week: its first lift, its name and all its exercises. [state] null = the program isn't running. */
@Composable
private fun DayRow(day: ProgramDay, state: ProgramDayState?, onClick: () -> Unit) {
    val status = when (state) {
        ProgramDayState.TODAY -> ", today"
        ProgramDayState.DONE -> ", done"
        ProgramDayState.SKIPPED -> ", skipped"
        ProgramDayState.OPEN, null -> ""
    }
    LiftRow(
        seed = "day ${day.position.week} ${day.position.day}", title = day.template.name,
        detail = day.template.exerciseNames.joinToString(", ").ifEmpty { "Empty" }, onClick = onClick, modifier = Modifier.padding(start = 12.dp),
        arrow = Icons.AutoMirrored.Filled.KeyboardArrowRight, onClickLabel = "Edit", over = "Day ${day.position.day}$status", detailLines = 4
    ) { ExercisePicture(LiftArt(day.template.exerciseIds.firstOrNull(), HeroPose.PLATE), it, dark = true) }
}

@PreviewLightDark
@Preview(name = "Big text", fontScale = 1.5f)
@Composable
private fun ProgramEditorPreview() = SaiyanTheme {
    ProgramEditorContent(
        ProgramEditorUiState(previewActiveProgram.program, previewActiveProgram, ProgramDays.states(previewActiveProgram, setOf(10)))
    )
}

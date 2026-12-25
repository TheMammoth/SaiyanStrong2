package com.saiyanstrong.presentation.screens.program

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.saiyanstrong.domain.model.ActiveProgram
import com.saiyanstrong.domain.model.ProgramDay
import com.saiyanstrong.domain.model.ProgramResult
import com.saiyanstrong.domain.repository.ExerciseRepository
import com.saiyanstrong.domain.repository.ProgramRepository
import com.saiyanstrong.domain.repository.UserRepository
import com.saiyanstrong.domain.usecase.GetProgramResultUseCase
import com.saiyanstrong.domain.usecase.MoveProgramUseCase
import com.saiyanstrong.domain.util.HeroPose
import com.saiyanstrong.domain.util.LiftArt
import com.saiyanstrong.domain.util.ProgramPlanner
import com.saiyanstrong.domain.util.artFor
import com.saiyanstrong.presentation.components.ConfirmDialog
import com.saiyanstrong.presentation.components.FitText
import com.saiyanstrong.presentation.components.LiftPicture
import com.saiyanstrong.presentation.components.MangaButton
import com.saiyanstrong.presentation.components.SaiyanSpacing
import com.saiyanstrong.presentation.components.SecondaryButton
import com.saiyanstrong.presentation.components.cutBox
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.presentation.theme.SaiyanType
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class TodayProgramViewModel @Inject constructor(
    private val programRepository: ProgramRepository,
    private val moveProgramUseCase: MoveProgramUseCase,
    getProgramResultUseCase: GetProgramResultUseCase,
    private val userRepository: UserRepository,
    exerciseRepository: ExerciseRepository
) : ViewModel() {

    val activeProgram: StateFlow<ActiveProgram?> = programRepository.getActiveProgram()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The drawing for the first exercise of the day; null = still loading. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val art: StateFlow<LiftArt?> = activeProgram
        .map { active -> active?.today?.template?.exerciseIds?.firstOrNull() }
        .distinctUntilChanged()
        .flatMapLatest { exerciseId -> if (exerciseId == null) flowOf(null) else exerciseRepository.getExerciseById(exerciseId) }
        .map { exercise -> exercise?.let(::artFor) ?: LiftArt(null, HeroPose.PRESS) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Only when no program is running. */
    val programResult: StateFlow<ProgramResult?> = getProgramResultUseCase.execute()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun onRunAgain(programId: Long) {
        viewModelScope.launch { programRepository.startProgram(programId) }
    }

    fun onCloseResult(runId: Long) {
        viewModelScope.launch { userRepository.setClosedProgramRunId(runId) }
    }

    fun onSkip() {
        viewModelScope.launch { moveProgramUseCase.skipDay() }
    }

    fun onBack() {
        viewModelScope.launch { moveProgramUseCase.goBack() }
    }
}

/**
 * The day of the running program with Start, Back and Skip. After the last day the result; else nothing.
 * [isMainAction] = Start is the red button of the screen. [showsProgramName] = false on the program's own page.
 */
@Composable
fun TodayProgramCard(
    onStart: (ProgramDay) -> Unit, isMainAction: Boolean = false, showsProgramName: Boolean = true, viewModel: TodayProgramViewModel = hiltViewModel()
) {
    val activeProgram by viewModel.activeProgram.collectAsStateWithLifecycle()
    val programResult by viewModel.programResult.collectAsStateWithLifecycle()
    val art by viewModel.art.collectAsStateWithLifecycle()
    val active = activeProgram
    val result = programResult
    when {
        active != null -> TodayProgramContent(
            active, art, isMainAction, onStart, onSkip = viewModel::onSkip, onBack = viewModel::onBack, showsProgramName = showsProgramName
        )
        result != null -> ProgramResultCard(
            result, onRunAgain = { viewModel.onRunAgain(result.run.program.id) }, onClose = { viewModel.onCloseResult(result.run.id) }
        )
    }
}

@Composable
private fun TodayProgramContent(
    active: ActiveProgram, art: LiftArt?, isMainAction: Boolean,
    onStart: (ProgramDay) -> Unit, onSkip: () -> Unit, onBack: () -> Unit, showsProgramName: Boolean = true
) {
    val colors = LocalManga.current
    val program = active.program
    val today = active.today
    val isFirst = ProgramPlanner.previous(active.position, program.daysPerWeek) == null
    val isLast = ProgramPlanner.next(active.position, program.weeks, program.daysPerWeek) == null
    var confirmSkipLast by remember { mutableStateOf(false) }

    if (confirmSkipLast) {
        ConfirmDialog(
            title = "Skip the last day?", message = "This is the last day of \"${program.name}\". Skipping it finishes the program.",
            confirmLabel = "Finish", onConfirm = onSkip, onDismiss = { confirmSkipLast = false }
        )
    }
    Column(
        Modifier.fillMaxWidth().padding(bottom = SaiyanSpacing.Gap).cutBox("program today", colors.panel, colors.ink, clip = true)
    ) {
        DayPicture(active, art, showsProgramName)
        Box(Modifier.fillMaxWidth().height(3.dp).background(colors.ink))
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                today?.template?.exerciseNames?.joinToString(", ")?.ifEmpty { null } ?: "No exercises planned",
                style = SaiyanType.Small, color = colors.muted, maxLines = 3, overflow = TextOverflow.Ellipsis
            )
            val start = { today?.let(onStart); Unit }
            val startLabel = "Start day ${active.position.day}"
            if (isMainAction) MangaButton(startLabel, start, Modifier.fillMaxWidth(), enabled = today != null)
            else SecondaryButton(startLabel, start, Modifier.fillMaxWidth(), enabled = today != null)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton("Back", onBack, Modifier.weight(1f), enabled = !isFirst)
                SecondaryButton("Skip", { if (isLast) confirmSkipLast = true else onSkip() }, Modifier.weight(1f))
            }
        }
    }
}

/** The day's name on the left, its first lift on the right. */
@Composable
private fun DayPicture(active: ActiveProgram, art: LiftArt?, showsProgramName: Boolean) = LiftPicture(art, "program day") {
    val colors = LocalManga.current
    FitText(active.today?.template?.name ?: active.program.name, SaiyanType.Title, colors.ink, maxLines = 4)
    Text(if (showsProgramName) active.program.name else "Today", style = SaiyanType.Small, color = colors.ink)
    Text("Week ${active.position.week}, day ${active.position.day}", style = SaiyanType.Small, color = colors.ink)
}

@PreviewLightDark
@Preview(name = "Big text", fontScale = 1.5f)
@Composable
private fun TodayProgramPreview() {
    SaiyanTheme {
        Column {
            TodayProgramContent(previewActiveProgram, LiftArt(null, HeroPose.BENCH), isMainAction = true, onStart = {}, onSkip = {}, onBack = {})
            TodayProgramContent(previewActiveProgram, LiftArt(null, HeroPose.SQUAT), isMainAction = false, onStart = {}, onSkip = {}, onBack = {})
        }
    }
}

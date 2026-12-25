package com.saiyanstrong.presentation.screens.program

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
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
import com.saiyanstrong.domain.model.SaiyanStage
import com.saiyanstrong.domain.repository.ExerciseRepository
import com.saiyanstrong.domain.repository.ProgramRepository
import com.saiyanstrong.domain.repository.UserRepository
import com.saiyanstrong.domain.usecase.GetProgramResultUseCase
import com.saiyanstrong.domain.usecase.MoveProgramUseCase
import com.saiyanstrong.domain.util.HeroPose
import com.saiyanstrong.domain.util.ProgramPlanner
import com.saiyanstrong.domain.util.poseFor
import com.saiyanstrong.presentation.components.ConfirmDialog
import com.saiyanstrong.presentation.components.FitText
import com.saiyanstrong.presentation.components.Hero
import com.saiyanstrong.presentation.components.MangaButton
import com.saiyanstrong.presentation.components.SaiyanSpacing
import com.saiyanstrong.presentation.components.SecondaryButton
import com.saiyanstrong.presentation.components.SpeedLines
import com.saiyanstrong.presentation.components.cutBox
import com.saiyanstrong.presentation.components.isBigText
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
    val pose: StateFlow<HeroPose?> = activeProgram
        .map { active -> active?.today?.template?.exerciseIds?.firstOrNull() }
        .distinctUntilChanged()
        .flatMapLatest { exerciseId -> if (exerciseId == null) flowOf(null) else exerciseRepository.getExerciseById(exerciseId) }
        .map { exercise -> exercise?.let(::poseFor) ?: HeroPose.PRESS }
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
 * [isMainAction] = Start is the red button of the screen.
 */
@Composable
fun TodayProgramCard(onStart: (ProgramDay) -> Unit, isMainAction: Boolean = false, viewModel: TodayProgramViewModel = hiltViewModel()) {
    val activeProgram by viewModel.activeProgram.collectAsStateWithLifecycle()
    val programResult by viewModel.programResult.collectAsStateWithLifecycle()
    val pose by viewModel.pose.collectAsStateWithLifecycle()
    val active = activeProgram
    val result = programResult
    when {
        active != null -> TodayProgramContent(active, pose, isMainAction, onStart, onSkip = viewModel::onSkip, onBack = viewModel::onBack)
        result != null -> ProgramResultCard(
            result, onRunAgain = { viewModel.onRunAgain(result.run.program.id) }, onClose = { viewModel.onCloseResult(result.run.id) }
        )
    }
}

@Composable
private fun TodayProgramContent(
    active: ActiveProgram, pose: HeroPose?, isMainAction: Boolean,
    onStart: (ProgramDay) -> Unit, onSkip: () -> Unit, onBack: () -> Unit,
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
        DayPicture(active, pose)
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

/** The day's name in a flat box on the left, the first lift on the right; the box alone with big text. */
@Composable
private fun DayPicture(active: ActiveProgram, pose: HeroPose?) {
    val colors = LocalManga.current
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Box(Modifier.weight(1.3f).fillMaxHeight().heightIn(min = 130.dp), contentAlignment = Alignment.CenterStart) {
            SpeedLines(Modifier.matchParentSize())
            Column(Modifier.padding(12.dp).cutBox("program day", colors.panel, colors.ink).padding(horizontal = 12.dp, vertical = 10.dp)) {
                FitText(active.today?.template?.name ?: active.program.name, SaiyanType.Title, colors.ink, maxLines = 4)
                Text(active.program.name, style = SaiyanType.Small, color = colors.ink)
                Text("Week ${active.position.week}, day ${active.position.day}", style = SaiyanType.Small, color = colors.ink)
            }
        }
        // Always solid ink: only the hero of the Power Level changes with the stage.
        if (!isBigText()) {
            if (pose != null) Hero(pose, SaiyanStage.SSJ3, Modifier.weight(1f).fillMaxHeight()) else Spacer(Modifier.weight(1f))
        }
    }
}

@PreviewLightDark
@Preview(name = "Big text", fontScale = 1.5f)
@Composable
private fun TodayProgramPreview() {
    SaiyanTheme {
        Column {
            TodayProgramContent(previewActiveProgram, HeroPose.BENCH, isMainAction = true, onStart = {}, onSkip = {}, onBack = {})
            TodayProgramContent(previewActiveProgram, HeroPose.SQUAT, isMainAction = false, onStart = {}, onSkip = {}, onBack = {})
        }
    }
}

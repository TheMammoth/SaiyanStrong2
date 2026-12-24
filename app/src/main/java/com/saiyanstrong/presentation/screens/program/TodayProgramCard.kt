package com.saiyanstrong.presentation.screens.program

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.saiyanstrong.domain.model.ActiveProgram
import com.saiyanstrong.domain.model.ProgramDay
import com.saiyanstrong.domain.model.ProgramResult
import com.saiyanstrong.domain.repository.ProgramRepository
import com.saiyanstrong.domain.repository.UserRepository
import com.saiyanstrong.domain.usecase.GetProgramResultUseCase
import com.saiyanstrong.domain.usecase.MoveProgramUseCase
import com.saiyanstrong.domain.util.ProgramPlanner
import com.saiyanstrong.presentation.components.ArmorCard
import com.saiyanstrong.presentation.components.ConfirmDialog
import com.saiyanstrong.presentation.components.SaiyanSpacing
import com.saiyanstrong.presentation.components.SecondaryButton
import com.saiyanstrong.presentation.theme.LocalSaiyanAccent
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.TextHigh
import com.saiyanstrong.presentation.theme.TextMuted
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class TodayProgramViewModel @Inject constructor(
    private val programRepository: ProgramRepository,
    private val moveProgramUseCase: MoveProgramUseCase,
    getProgramResultUseCase: GetProgramResultUseCase,
    private val userRepository: UserRepository
) : ViewModel() {

    val activeProgram: StateFlow<ActiveProgram?> = programRepository.getActiveProgram()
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

/** "Today: Week 3 · Day 2" with Start, Skip and Back. After the last day the result; else nothing. */
@Composable
fun TodayProgramCard(onStart: (ProgramDay) -> Unit, viewModel: TodayProgramViewModel = hiltViewModel()) {
    val activeProgram by viewModel.activeProgram.collectAsStateWithLifecycle()
    val programResult by viewModel.programResult.collectAsStateWithLifecycle()
    val active = activeProgram
    val result = programResult
    when {
        active != null -> TodayProgramContent(active, onStart, onSkip = viewModel::onSkip, onBack = viewModel::onBack)
        result != null -> ProgramResultCard(
            result, onRunAgain = { viewModel.onRunAgain(result.run.program.id) }, onClose = { viewModel.onCloseResult(result.run.id) }
        )
    }
}

@Composable
private fun TodayProgramContent(active: ActiveProgram, onStart: (ProgramDay) -> Unit, onSkip: () -> Unit, onBack: () -> Unit) {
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
    ArmorCard("program today", modifier = Modifier.padding(bottom = SaiyanSpacing.Gap), highlight = LocalSaiyanAccent.current) {
        Text("Today: ${active.position.label}", style = SaiyanType.Small, color = LocalSaiyanAccent.current)
        Text(
            today?.template?.name ?: program.name, style = SaiyanType.Heading, color = TextHigh,
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        Text(
            today?.template?.exerciseNames?.joinToString(", ")?.ifEmpty { null } ?: "No exercises planned",
            style = SaiyanType.Small, color = TextMuted, maxLines = 2, overflow = TextOverflow.Ellipsis
        )
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically
        ) {
            SecondaryButton("Start", onClick = { today?.let(onStart) }, enabled = today != null, modifier = Modifier.weight(1f))
            TextButton(onClick = onBack, enabled = !isFirst) {
                Text("Back", style = SaiyanType.Body, color = if (isFirst) TextMuted.copy(alpha = 0.4f) else TextMuted)
            }
            TextButton(onClick = { if (isLast) confirmSkipLast = true else onSkip() }) {
                Text("Skip", style = SaiyanType.Body, color = TextMuted)
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun TodayProgramPreview() {
    SaiyanTheme { TodayProgramContent(previewActiveProgram, onStart = {}, onSkip = {}, onBack = {}) }
}

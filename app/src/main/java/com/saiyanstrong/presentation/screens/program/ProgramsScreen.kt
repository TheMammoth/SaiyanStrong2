package com.saiyanstrong.presentation.screens.program

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.saiyanstrong.domain.model.ActiveProgram
import com.saiyanstrong.domain.model.BuiltInProgram
import com.saiyanstrong.domain.model.Program
import com.saiyanstrong.domain.model.ProgramDay
import com.saiyanstrong.domain.model.ProgramPosition
import com.saiyanstrong.domain.model.TemplateExercise
import com.saiyanstrong.domain.model.WorkoutTemplate
import com.saiyanstrong.domain.repository.BuiltInProgramRepository
import com.saiyanstrong.domain.repository.ProgramRepository
import com.saiyanstrong.presentation.components.ArmorCard
import com.saiyanstrong.presentation.components.SaiyanButton
import com.saiyanstrong.presentation.components.SaiyanSpacing
import com.saiyanstrong.presentation.components.ScreenHeader
import com.saiyanstrong.presentation.components.SectionTitle
import com.saiyanstrong.presentation.theme.LocalSaiyanAccent
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.TextHigh
import com.saiyanstrong.presentation.theme.TextMuted
import com.saiyanstrong.presentation.theme.Void
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProgramsUiState(
    val isLoading: Boolean = true,
    val programs: List<Program> = emptyList(),
    val activeProgramId: Long? = null,
    val builtIns: List<BuiltInProgram> = emptyList()
)

@HiltViewModel
class ProgramsViewModel @Inject constructor(
    private val programRepository: ProgramRepository,
    builtInProgramRepository: BuiltInProgramRepository
) : ViewModel() {

    val uiState: StateFlow<ProgramsUiState> = combine(
        programRepository.getPrograms(), programRepository.getActiveProgram(), flow { emit(builtInProgramRepository.getPrograms()) }
    ) { programs, active, builtIns -> ProgramsUiState(false, programs, active?.program?.id, builtIns) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProgramsUiState())

    private val _createdProgramIds = MutableSharedFlow<Long>(extraBufferCapacity = 1)
    /** A new program, to open right away. */
    val createdProgramIds: SharedFlow<Long> = _createdProgramIds.asSharedFlow()

    fun onCreate(name: String, weeks: Int, daysPerWeek: Int) {
        viewModelScope.launch { _createdProgramIds.emit(programRepository.createProgram(name, weeks, daysPerWeek)) }
    }
}

@Composable
fun ProgramsScreen(
    onBack: () -> Unit,
    onOpenProgram: (Long) -> Unit,
    onOpenBuiltIn: (key: String) -> Unit,
    programCard: @Composable () -> Unit = {},
    viewModel: ProgramsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.createdProgramIds.collect(onOpenProgram) }
    ProgramsContent(uiState, onBack, onOpenProgram, onOpenBuiltIn, viewModel::onCreate, programCard)
}

@Composable
private fun ProgramsContent(
    uiState: ProgramsUiState,
    onBack: () -> Unit = {},
    onOpenProgram: (Long) -> Unit = {},
    onOpenBuiltIn: (String) -> Unit = {},
    onCreate: (String, Int, Int) -> Unit = { _, _, _ -> },
    programCard: @Composable () -> Unit = {}
) {
    var showNew by remember { mutableStateOf(false) }
    if (showNew) ProgramSettingsDialog(program = null, onSave = onCreate, onDismiss = { showNew = false })

    Scaffold(
        containerColor = Void,
        bottomBar = {
            SaiyanButton(onClick = { showNew = true }, modifier = Modifier.fillMaxWidth().padding(SaiyanSpacing.Screen)) {
                Text("New program", style = SaiyanType.Heading)
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            ScreenHeader(title = "Programs", onBack = onBack)
            LazyColumn(
                contentPadding = PaddingValues(horizontal = SaiyanSpacing.Screen, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item { programCard() }
                if (uiState.programs.isEmpty() && !uiState.isLoading) item {
                    ArmorCard("no programs") {
                        Text("No programs yet", style = SaiyanType.Heading, color = TextHigh)
                        Text(
                            "A program is a plan of weeks and days. The app shows you the next workout and moves on when you finish it.",
                            style = SaiyanType.Small, color = TextMuted, modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
                items(uiState.programs, key = { it.id }) { program ->
                    ArmorCard("program ${program.id}", onClick = { onOpenProgram(program.id) }) {
                        Text(program.name, style = SaiyanType.Heading, color = TextHigh)
                        Text(program.sizeLabel(), style = SaiyanType.Small, color = TextMuted)
                        if (program.id == uiState.activeProgramId) {
                            Text("Running now", style = SaiyanType.Small, color = LocalSaiyanAccent.current)
                        }
                    }
                }
                if (uiState.builtIns.isNotEmpty()) item { SectionTitle("Built-in programs", Modifier.padding(top = 8.dp)) }
                items(uiState.builtIns, key = { it.key }) { program ->
                    ArmorCard("built-in ${program.key}", onClick = { onOpenBuiltIn(program.key) }) {
                        Text(program.name, style = SaiyanType.Heading, color = TextHigh)
                        Text(
                            "${program.level} · ${sizeLabel(program.weeks, program.daysPerWeek)}",
                            style = SaiyanType.Small, color = LocalSaiyanAccent.current
                        )
                        Text(program.goal, style = SaiyanType.Small, color = TextMuted, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
        }
    }
}

internal fun Program.sizeLabel(): String = sizeLabel(weeks, daysPerWeek)

internal fun sizeLabel(weeks: Int, daysPerWeek: Int): String =
    (if (weeks == 1) "1 week" else "$weeks weeks") + " · " + (if (daysPerWeek == 1) "1 day" else "$daysPerWeek days") + " per week"

internal val previewActiveProgram: ActiveProgram = run {
    val names = listOf("Heavy squat", "Bench volume", "Deadlift")
    val days = (1..2).flatMap { week ->
        names.mapIndexed { index, name ->
            ProgramDay(
                id = week * 10L + index, position = ProgramPosition(week, index + 1),
                template = WorkoutTemplate(name = name, createdMs = 0, exercises = listOf(TemplateExercise(1, "Squat (Barbell)"), TemplateExercise(2, "Leg press")))
            )
        }
    }
    ActiveProgram(1, 0, Program(1, "Spring block", weeks = 2, daysPerWeek = 3, days = days), ProgramPosition(1, 2))
}

@PreviewLightDark
@Composable
private fun ProgramsPreview() {
    SaiyanTheme { ProgramsContent(ProgramsUiState(false, listOf(previewActiveProgram.program), 1, listOf(previewBuiltInProgram))) }
}

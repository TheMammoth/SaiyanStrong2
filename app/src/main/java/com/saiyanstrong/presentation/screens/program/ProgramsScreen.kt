package com.saiyanstrong.presentation.screens.program

import com.saiyanstrong.presentation.components.LiftRow
import com.saiyanstrong.presentation.components.MangaButton
import com.saiyanstrong.presentation.components.MangaPanel
import com.saiyanstrong.presentation.theme.LocalManga
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import kotlinx.coroutines.flow.MutableStateFlow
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
import com.saiyanstrong.presentation.components.SaiyanSpacing
import com.saiyanstrong.presentation.components.ScreenHeader
import com.saiyanstrong.presentation.components.SectionTitle
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.presentation.theme.SaiyanType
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
    val builtIns: List<BuiltInProgram> = emptyList(),
    /** A new program is being saved: a long one takes a moment. */
    val isCreating: Boolean = false
)

@HiltViewModel
class ProgramsViewModel @Inject constructor(
    private val programRepository: ProgramRepository,
    builtInProgramRepository: BuiltInProgramRepository
) : ViewModel() {

    private val isCreating = MutableStateFlow(false)

    val uiState: StateFlow<ProgramsUiState> = combine(
        programRepository.getPrograms(), programRepository.getActiveProgram(), flow { emit(builtInProgramRepository.getPrograms()) }, isCreating
    ) { programs, active, builtIns, creating -> ProgramsUiState(false, programs, active?.program?.id, builtIns, creating) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProgramsUiState())

    private val _createdProgramIds = MutableSharedFlow<Long>(extraBufferCapacity = 1)
    /** A new program, to open right away. */
    val createdProgramIds: SharedFlow<Long> = _createdProgramIds.asSharedFlow()

    fun onCreate(name: String, weeks: Int, daysPerWeek: Int) {
        if (!isCreating.compareAndSet(expect = false, update = true)) return
        viewModelScope.launch {
            try {
                _createdProgramIds.emit(programRepository.createProgram(name, weeks, daysPerWeek))
            } finally {
                isCreating.value = false
            }
        }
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
    var showNew by rememberSaveable { mutableStateOf(false) }
    if (showNew) ProgramSettingsDialog(program = null, onSave = onCreate, onDismiss = { showNew = false })
    if (uiState.isCreating) WorkingDialog("Making your program…")

    val colors = LocalManga.current
    Scaffold(
        containerColor = colors.paper,
        bottomBar = {
            MangaButton("New program", { showNew = true }, Modifier.fillMaxWidth().padding(SaiyanSpacing.Screen), enabled = !uiState.isCreating)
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
                    MangaPanel("no programs") {
                        Text("No programs yet", style = SaiyanType.Heading, color = colors.ink)
                        Text(
                            "A program is a plan of weeks and days. The app shows you the next workout and moves on when you finish it.",
                            style = SaiyanType.Small, color = colors.muted, modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
                items(uiState.programs, key = { it.id }) { program ->
                    LiftRow(
                        "program ${program.id}", program.name, program.sizeLabel(), { onOpenProgram(program.id) },
                        arrow = Icons.AutoMirrored.Filled.KeyboardArrowRight, over = if (program.id == uiState.activeProgramId) "Running now" else null
                    ) { WeeksTile(program.weeks, it) }
                }
                if (uiState.builtIns.isNotEmpty()) item { SectionTitle("Built-in programs", Modifier.padding(top = 8.dp)) }
                items(uiState.builtIns, key = { it.key }) { program ->
                    LiftRow(
                        "built-in ${program.key}", program.name, program.goal, { onOpenBuiltIn(program.key) },
                        arrow = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        over = "${program.level} · ${sizeLabel(program.weeks, program.daysPerWeek)}", detailLines = Int.MAX_VALUE
                    ) { WeeksTile(program.weeks, it) }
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

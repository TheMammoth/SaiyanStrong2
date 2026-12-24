package com.saiyanstrong.presentation.screens.program

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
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
import com.saiyanstrong.presentation.components.ConfirmDialog
import com.saiyanstrong.presentation.components.SaiyanButton
import com.saiyanstrong.presentation.components.SaiyanSpacing
import com.saiyanstrong.presentation.components.ScreenHeader
import com.saiyanstrong.presentation.components.SecondaryButton
import com.saiyanstrong.presentation.components.SectionTitle
import com.saiyanstrong.presentation.theme.Armor
import com.saiyanstrong.presentation.theme.ArmorShape
import com.saiyanstrong.presentation.theme.Hairline
import com.saiyanstrong.presentation.theme.LocalSaiyanAccent
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.TextHigh
import com.saiyanstrong.presentation.theme.TextMuted
import com.saiyanstrong.presentation.theme.Void
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProgramEditorUiState(
    /** null while loading. */
    val program: Program? = null,
    /** The program running now, this one or another. */
    val active: ActiveProgram? = null
) {
    val isRunning: Boolean get() = program != null && active?.program?.id == program.id
}

/** Every change is saved at once; the days are edited in the template editor. */
@HiltViewModel
class ProgramEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val programRepository: ProgramRepository
) : ViewModel() {

    private val programId: Long = savedStateHandle["programId"] ?: -1L

    val uiState: StateFlow<ProgramEditorUiState> = combine(
        programRepository.getPrograms(), programRepository.getActiveProgram()
    ) { programs, active -> ProgramEditorUiState(programs.firstOrNull { it.id == programId }, active) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProgramEditorUiState())

    fun onSaveSettings(name: String, weeks: Int, daysPerWeek: Int) {
        viewModelScope.launch { programRepository.updateProgram(programId, name, weeks, daysPerWeek) }
    }

    fun onCopyWeek(week: Int, change: WeekChange) {
        viewModelScope.launch { programRepository.copyToNextWeek(programId, week, change) }
    }

    fun onStart() {
        viewModelScope.launch { programRepository.startProgram(programId) }
    }

    fun onStop() {
        viewModelScope.launch { programRepository.stopProgram() }
    }

    fun onDelete(onDeleted: () -> Unit) {
        viewModelScope.launch {
            programRepository.deleteProgram(programId)
            onDeleted()
        }
    }
}

@Composable
fun ProgramEditorScreen(onBack: () -> Unit, onEditDay: (templateId: Long) -> Unit, viewModel: ProgramEditorViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    ProgramEditorContent(
        uiState = uiState, onBack = onBack, onEditDay = onEditDay, onSaveSettings = viewModel::onSaveSettings,
        onCopyWeek = viewModel::onCopyWeek, onStart = viewModel::onStart, onStop = viewModel::onStop,
        onDelete = { viewModel.onDelete(onBack) }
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
    onDelete: () -> Unit = {}
) {
    val program = uiState.program
    var dialog by remember { mutableStateOf<EditorDialog?>(null) }
    var copyFromWeek by remember { mutableStateOf<Int?>(null) }

    Scaffold(
        containerColor = Void,
        bottomBar = {
            val buttonModifier = Modifier.fillMaxWidth().padding(SaiyanSpacing.Screen)
            if (uiState.isRunning) SecondaryButton("Stop program", onClick = { dialog = EditorDialog.STOP }, modifier = buttonModifier)
            else SaiyanButton(
                onClick = { if (uiState.active != null) dialog = EditorDialog.SWITCH else onStart() },
                enabled = program != null && program.days.any { it.template.exercises.isNotEmpty() }, modifier = buttonModifier
            ) { Text("Start program", style = SaiyanType.Heading) }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            ScreenHeader(title = program?.name.orEmpty(), onBack = onBack, actions = {
                IconButton(onClick = { dialog = EditorDialog.SETTINGS }, enabled = program != null) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit name, weeks and days", tint = LocalSaiyanAccent.current)
                }
                IconButton(onClick = { dialog = EditorDialog.DELETE }, enabled = program != null) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete program", tint = TextMuted)
                }
            })
            if (program != null) LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(horizontal = SaiyanSpacing.Screen, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text("${program.sizeLabel()}. Tap a day to plan it.", style = SaiyanType.Small, color = TextMuted)
                }
                for (week in 1..program.weeks) {
                    item(key = "week_$week", span = { GridItemSpan(maxLineSpan) }) {
                        SectionTitle(
                            "Week $week", modifier = Modifier.padding(top = 8.dp),
                            action = if (week < program.weeks) "Copy to week ${week + 1}" else null, onAction = { copyFromWeek = week }
                        )
                    }
                    items(program.daysOfWeek(week), key = { it.id }) { day ->
                        DayCard(
                            day, isToday = uiState.isRunning && uiState.active?.position == day.position,
                            onClick = { onEditDay(day.template.id) }
                        )
                    }
                }
            }
        }
    }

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
private fun DayCard(day: ProgramDay, isToday: Boolean, onClick: () -> Unit) {
    val accent = LocalSaiyanAccent.current
    Column(
        Modifier.fillMaxWidth().height(112.dp).clip(ArmorShape).background(Armor)
            .border(1.dp, if (isToday) accent else Hairline, ArmorShape)
            .clickable(onClick = onClick).padding(12.dp)
    ) {
        Row {
            Text("Day ${day.position.day}", style = SaiyanType.Small, color = TextMuted, modifier = Modifier.weight(1f))
            if (isToday) Text("Today", style = SaiyanType.Small, color = accent)
        }
        Text(day.template.name, style = SaiyanType.Heading, color = TextHigh, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(2.dp))
        Text(
            day.template.exerciseNames.joinToString(", ").ifEmpty { "Empty" },
            style = SaiyanType.Small, color = TextMuted, maxLines = 2, overflow = TextOverflow.Ellipsis
        )
    }
}

@PreviewLightDark
@Composable
private fun ProgramEditorPreview() {
    SaiyanTheme { ProgramEditorContent(ProgramEditorUiState(previewActiveProgram.program, previewActiveProgram)) }
}

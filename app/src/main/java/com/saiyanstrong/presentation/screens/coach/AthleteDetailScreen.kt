package com.saiyanstrong.presentation.screens.coach

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.ExerciseCategory
import com.saiyanstrong.domain.model.ExerciseLog
import com.saiyanstrong.domain.model.SetLog
import com.saiyanstrong.domain.model.WorkoutSession
import com.saiyanstrong.domain.model.WorkoutTemplate
import com.saiyanstrong.presentation.components.MangaPanel
import com.saiyanstrong.presentation.components.MangaSheet
import com.saiyanstrong.presentation.components.RowLine
import com.saiyanstrong.presentation.components.SaiyanSpacing
import com.saiyanstrong.presentation.components.ScreenHeader
import com.saiyanstrong.presentation.components.ScreenPreviews
import com.saiyanstrong.presentation.components.SmallButton
import com.saiyanstrong.presentation.components.ValueRow
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.util.WeightFormatter
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AthleteDetailScreen(
    onBack: () -> Unit,
    viewModel: AthleteDetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val myTemplates by viewModel.myTemplates.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { snackbarHostState.showSnackbar(it) }
    }

    if (uiState.showTemplatePicker) {
        MangaSheet("push a template", viewModel::onDismissTemplatePicker) {
            TemplateList(myTemplates, onPick = viewModel::onPushTemplate)
        }
    }

    AthleteDetailContent(uiState, onBack, onPushTemplate = viewModel::onShowTemplatePicker, snackbarHostState)
}

@Composable
private fun AthleteDetailContent(
    uiState: AthleteDetailUiState, onBack: () -> Unit, onPushTemplate: () -> Unit, snackbarHostState: SnackbarHostState
) {
    Scaffold(snackbarHost = { CoachSnackbars(snackbarHostState) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            ScreenHeader(title = "Athlete history", onBack = onBack)
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = SaiyanSpacing.Screen, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Read-only", style = SaiyanType.Body, color = LocalManga.current.muted, modifier = Modifier.weight(1f))
                SmallButton(
                    if (uiState.isPushing) "Pushing…" else "Push template", onPushTemplate, enabled = !uiState.isPushing, seed = "push template"
                )
            }

            when {
                uiState.isLoading -> CoachMessage("Loading history…")
                uiState.error != null -> CoachMessage(uiState.error, isError = true)
                uiState.sessions.isEmpty() -> CoachMessage("No sessions logged yet.")
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(SaiyanSpacing.Screen),
                    verticalArrangement = Arrangement.spacedBy(SaiyanSpacing.Gap)
                ) {
                    items(uiState.sessions) { session -> ReadOnlySessionCard(session) }
                }
            }
        }
    }
}

/** The content of the sheet; a tap on a line pushes that template. */
@Composable
private fun TemplateList(templates: List<WorkoutTemplate>, onPick: (WorkoutTemplate) -> Unit) {
    val colors = LocalManga.current
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(SaiyanSpacing.Screen)) {
        Text("Push a template", style = SaiyanType.Title, color = colors.ink, modifier = Modifier.padding(bottom = 8.dp))
        if (templates.isEmpty()) {
            Text(
                "You don't have any templates yet — save one from a finished workout first.",
                style = SaiyanType.Body, color = colors.muted
            )
        }
        templates.forEachIndexed { index, template ->
            if (index > 0) RowLine()
            ValueRow(template.name, "Push", hint = "${template.exerciseIds.size} exercises", onClick = { onPick(template) })
        }
    }
}

@Composable
private fun ReadOnlySessionCard(session: WorkoutSession) {
    val colors = LocalManga.current
    val date = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(session.dateMs))
    MangaPanel("session ${session.id}") {
        Text(session.title.ifBlank { date }, style = SaiyanType.Heading, color = colors.ink)
        Text(date, style = SaiyanType.Small, color = colors.muted, modifier = Modifier.padding(bottom = 4.dp))
        session.exerciseLogs.forEach { log ->
            val bestSet = log.sets.maxByOrNull { it.weightKg }
            ValueRow("${log.sets.size} × ${log.exercise.name}", bestSet?.let { "${WeightFormatter.format(it.weightKg)} × ${it.reps}" })
            RowLine()
        }
        ValueRow("Volume ${WeightFormatter.formatVolume(session.totalVolumeKg)}", "+${session.powerEarned} power")
    }
}

private fun previewLog(name: String, weightKg: Double) = ExerciseLog(
    exercise = Exercise(1, name, ExerciseCategory.entries.first(), emptyList(), emptyList(), "", ""),
    sets = List(3) { SetLog(setNumber = it + 1, weightKg = weightKg, reps = 5) }, orderIndex = 0
)

@ScreenPreviews
@Composable
private fun AthleteDetailPreview() = SaiyanTheme {
    val session = WorkoutSession(
        id = 1, dateMs = 1_760_000_000_000, durationMs = 0, totalVolumeKg = 8_250.0, powerEarned = 9_100, title = "Heavy lower body, week 3",
        exerciseLogs = listOf(previewLog("Squat (Barbell)", 182.5), previewLog("Romanian Deadlift with a long name (Barbell)", 140.0))
    )
    AthleteDetailContent(
        AthleteDetailUiState(isLoading = false, sessions = listOf(session, session.copy(id = 2, title = ""))), {}, {}, SnackbarHostState()
    )
}

@ScreenPreviews
@Composable
private fun AthleteDetailEmptyPreview() = SaiyanTheme {
    AthleteDetailContent(AthleteDetailUiState(isLoading = false, isPushing = true), {}, {}, SnackbarHostState())
}

@ScreenPreviews
@Composable
private fun TemplateListPreview() = SaiyanTheme {
    TemplateList(listOf(WorkoutTemplate(1, "Heavy lower body", 0, emptyList()), WorkoutTemplate(2, "Bench and back, light", 0, emptyList())), {})
}

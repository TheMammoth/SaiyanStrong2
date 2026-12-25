package com.saiyanstrong.presentation.screens.program

import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.components.MangaPanel
import com.saiyanstrong.presentation.components.MangaButton
import androidx.compose.runtime.mutableStateOf
import com.saiyanstrong.presentation.screens.template.setLines
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saiyanstrong.domain.model.BuiltInDay
import com.saiyanstrong.domain.model.BuiltInExercise
import com.saiyanstrong.domain.model.BuiltInProgram
import com.saiyanstrong.domain.model.BuiltInSets
import com.saiyanstrong.domain.model.PlannedDay
import com.saiyanstrong.domain.model.TemplateExercise
import com.saiyanstrong.domain.usecase.ExerciseMax
import com.saiyanstrong.presentation.components.ArmorTextField
import com.saiyanstrong.presentation.components.SaiyanSpacing
import com.saiyanstrong.presentation.components.ScreenHeader
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.util.WeightFormatter

/** Every day of a library program, and "Use this program". */
@Composable
fun BuiltInProgramScreen(onBack: () -> Unit, onCreated: (programId: Long) -> Unit, viewModel: BuiltInProgramViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(uiState.createdProgramId) { uiState.createdProgramId?.let(onCreated) }
    BuiltInProgramContent(uiState, onBack, viewModel::onStartKgChange, viewModel::onUse)
}

@Composable
private fun BuiltInProgramContent(
    uiState: BuiltInProgramUiState,
    onBack: () -> Unit = {},
    onStartKgChange: (Int, String) -> Unit = { _, _ -> },
    onUse: () -> Unit = {}
) {
    val program = uiState.program
    var openWeeks by rememberSaveable { mutableStateOf(listOf(1)) }
    val colors = LocalManga.current
    if (uiState.isSaving && uiState.createdProgramId == null) WorkingDialog("Making your program…")
    Scaffold(
        containerColor = colors.paper,
        bottomBar = {
            MangaButton("Use this program", onUse, Modifier.fillMaxWidth().padding(SaiyanSpacing.Screen), enabled = uiState.canUse)
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding()) {
            ScreenHeader(title = program?.name.orEmpty(), onBack = onBack)
            if (program != null) LazyColumn(
                contentPadding = PaddingValues(horizontal = SaiyanSpacing.Screen, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Text("${program.level} · ${sizeLabel(program.weeks, program.daysPerWeek)}", style = SaiyanType.Small, color = LocalManga.current.muted)
                    Text(program.goal, style = SaiyanType.Body, color = LocalManga.current.ink, modifier = Modifier.padding(top = 4.dp))
                    Text(program.details, style = SaiyanType.Small, color = LocalManga.current.muted, modifier = Modifier.padding(top = 4.dp))
                    Text(
                        "\"Use this program\" makes your own copy. You can change every day of it.",
                        style = SaiyanType.Small, color = LocalManga.current.muted, modifier = Modifier.padding(top = 4.dp)
                    )
                }
                if (program.startKg.isNotEmpty()) item { StartKgCard(program, uiState, onStartKgChange) }
                if (uiState.maxes.isNotEmpty()) item { MaxCard(uiState) }
                item { Text("Contents", style = SaiyanType.Title, color = colors.ink, modifier = Modifier.padding(top = 8.dp)) }
                items((1..program.weeks).toList(), key = { "week_$it" }) { week ->
                    val isOpen = week in openWeeks
                    val days = uiState.days.filter { it.position.week == week }
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        WeekLine(
                            week, days.map { DayBox(it.position.day) }, isCurrent = false, isOpen = isOpen,
                            onTap = { openWeeks = if (isOpen) openWeeks - week else openWeeks + week }
                        )
                        if (isOpen) days.forEach { DayPlanCard(it) }
                    }
                }
            }
        }
    }
}

@Composable
private fun StartKgCard(program: BuiltInProgram, uiState: BuiltInProgramUiState, onChange: (Int, String) -> Unit) {
    MangaPanel("first kg") {
        Text("Your first kg", style = SaiyanType.Heading, color = LocalManga.current.ink)
        Text("Start with a weight you can lift easily for all reps.", style = SaiyanType.Small, color = LocalManga.current.muted)
        program.startKg.forEach { (id, _) ->
            ArmorTextField(
                uiState.startKgInputs[id].orEmpty(), { onChange(id, it) }, "${uiState.names[id].orEmpty()}, kg",
                Modifier.fillMaxWidth().padding(top = 8.dp), keyboardType = KeyboardType.Decimal
            )
            if (id !in uiState.startKg) {
                Text("Type a kg up to ${WeightFormatter.format(BuiltInProgramUiState.MAX_START_KG)}.", style = SaiyanType.Small, color = LocalManga.current.redText)
            }
        }
    }
}

@Composable
private fun MaxCard(uiState: BuiltInProgramUiState) {
    MangaPanel("maxes") {
        Text("Your max", style = SaiyanType.Heading, color = LocalManga.current.ink)
        Text("The kg of the main lifts comes from these.", style = SaiyanType.Small, color = LocalManga.current.muted)
        uiState.maxes.forEach { (id, max) ->
            PictureLine(id, "max $id", Modifier.padding(top = 8.dp)) {
                Text(uiState.names[id].orEmpty(), style = SaiyanType.Body, color = LocalManga.current.ink)
                Text(max.label(), style = SaiyanType.Body, color = if (max.kg == null) LocalManga.current.redText else LocalManga.current.ink)
            }
        }
        Text(
            "An automatic max can change during the program. To keep the kg steady, set a fixed one: Exercises, the lift, About, " +
                "\"Max for %\". Without a max the kg starts empty.",
            style = SaiyanType.Small, color = LocalManga.current.muted, modifier = Modifier.padding(top = 8.dp)
        )
    }
}

private fun ExerciseMax.label(): String {
    val maxKg = kg ?: return "No max yet"
    return WeightFormatter.formatOneRm(maxKg) + if (fixedKg != null) " fixed" else " auto"
}

@Composable
private fun DayPlanCard(day: PlannedDay) {
    MangaPanel("day ${day.position.week} ${day.position.day}") {
        Text("Day ${day.position.day}", style = SaiyanType.Small, color = LocalManga.current.muted)
        Text(day.name, style = SaiyanType.Heading, color = LocalManga.current.ink)
        day.exercises.forEach { exercise ->
            PictureLine(exercise.exerciseId, "plan ${exercise.exerciseId}", Modifier.padding(top = 10.dp)) {
                Text(exercise.name, style = SaiyanType.Body, color = LocalManga.current.ink)
                exercise.setLines().forEach { Text(it, style = SaiyanType.Small, color = LocalManga.current.muted) }
            }
        }
    }
}

private fun TemplateExercise.setLines(): List<String> =
    sets.setLines() + listOfNotNull(progressionKg?.let { "+${WeightFormatter.format(it)} when all reps are done" })

internal val previewBuiltInProgram = BuiltInProgram(
    key = "preview", name = "First steps", level = "Beginner", goal = "Learn the main lifts and add a little weight often.",
    details = "Two workouts, A and B, take turns.", weeks = 1, daysPerWeek = 1, maxExerciseIds = listOf(1),
    days = listOf(BuiltInDay(listOf(1), 1, "Day A", listOf(BuiltInExercise(1, listOf(BuiltInSets(count = 3, reps = 5, percent = 80.0))))))
)

@PreviewLightDark
@Composable
private fun BuiltInProgramPreview() {
    SaiyanTheme {
        BuiltInProgramContent(
            BuiltInProgramUiState(previewBuiltInProgram, mapOf(1 to "Squat (Barbell)"), maxes = mapOf(1 to ExerciseMax(200.0, null)))
        )
    }
}

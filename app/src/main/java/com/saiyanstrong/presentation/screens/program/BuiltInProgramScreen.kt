package com.saiyanstrong.presentation.screens.program

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.saiyanstrong.domain.model.TemplateSet
import com.saiyanstrong.domain.usecase.ExerciseMax
import com.saiyanstrong.presentation.components.ArmorCard
import com.saiyanstrong.presentation.components.ArmorTextField
import com.saiyanstrong.presentation.components.SaiyanButton
import com.saiyanstrong.presentation.components.SaiyanChip
import com.saiyanstrong.presentation.components.SaiyanSpacing
import com.saiyanstrong.presentation.components.ScreenHeader
import com.saiyanstrong.presentation.screens.workout.summary
import com.saiyanstrong.presentation.theme.Danger
import com.saiyanstrong.presentation.theme.LocalSaiyanAccent
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.TextHigh
import com.saiyanstrong.presentation.theme.TextMuted
import com.saiyanstrong.presentation.theme.Void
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
    var week by rememberSaveable { mutableIntStateOf(1) }
    Scaffold(
        containerColor = Void,
        bottomBar = {
            SaiyanButton(onClick = onUse, enabled = uiState.canUse, modifier = Modifier.fillMaxWidth().padding(SaiyanSpacing.Screen)) {
                Text("Use this program", style = SaiyanType.Heading)
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding()) {
            ScreenHeader(title = program?.name.orEmpty(), onBack = onBack)
            if (program != null) LazyColumn(
                contentPadding = PaddingValues(horizontal = SaiyanSpacing.Screen, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Text("${program.level} · ${sizeLabel(program.weeks, program.daysPerWeek)}", style = SaiyanType.Small, color = LocalSaiyanAccent.current)
                    Text(program.goal, style = SaiyanType.Body, color = TextHigh, modifier = Modifier.padding(top = 4.dp))
                    Text(program.details, style = SaiyanType.Small, color = TextMuted, modifier = Modifier.padding(top = 4.dp))
                    Text(
                        "\"Use this program\" makes your own copy. You can change every day of it.",
                        style = SaiyanType.Small, color = TextMuted, modifier = Modifier.padding(top = 4.dp)
                    )
                }
                if (program.startKg.isNotEmpty()) item { StartKgCard(program, uiState, onStartKgChange) }
                if (uiState.maxes.isNotEmpty()) item { MaxCard(uiState) }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items((1..program.weeks).toList()) { SaiyanChip("Week $it", selected = it == week, onClick = { week = it }) }
                    }
                }
                items(uiState.days.filter { it.position.week == week }, key = { it.position.day }) { DayPlanCard(it) }
            }
        }
    }
}

@Composable
private fun StartKgCard(program: BuiltInProgram, uiState: BuiltInProgramUiState, onChange: (Int, String) -> Unit) {
    ArmorCard("first kg") {
        Text("Your first kg", style = SaiyanType.Heading, color = TextHigh)
        Text("Start with a weight you can lift easily for all reps.", style = SaiyanType.Small, color = TextMuted)
        program.startKg.forEach { (id, _) ->
            ArmorTextField(
                uiState.startKgInputs[id].orEmpty(), { onChange(id, it) }, "${uiState.names[id].orEmpty()}, kg",
                Modifier.fillMaxWidth().padding(top = 8.dp), keyboardType = KeyboardType.Decimal
            )
            if (id !in uiState.startKg) {
                Text("Type a kg up to ${WeightFormatter.format(BuiltInProgramUiState.MAX_START_KG)}.", style = SaiyanType.Small, color = Danger)
            }
        }
    }
}

@Composable
private fun MaxCard(uiState: BuiltInProgramUiState) {
    ArmorCard("maxes") {
        Text("Your max", style = SaiyanType.Heading, color = TextHigh)
        Text("The kg of the main lifts comes from these.", style = SaiyanType.Small, color = TextMuted)
        uiState.maxes.forEach { (id, max) ->
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(uiState.names[id].orEmpty(), style = SaiyanType.Body, color = TextHigh, modifier = Modifier.weight(1f))
                Text(max.label(), style = SaiyanType.Body, color = if (max.kg == null) Danger else TextHigh)
            }
        }
        Text(
            "An automatic max can change during the program. To keep the kg steady, set a fixed one: Exercises, the lift, About, " +
                "\"Max for %\". Without a max the kg starts empty.",
            style = SaiyanType.Small, color = TextMuted, modifier = Modifier.padding(top = 8.dp)
        )
    }
}

private fun ExerciseMax.label(): String {
    val maxKg = kg ?: return "No max yet"
    return WeightFormatter.formatOneRm(maxKg) + if (fixedKg != null) " fixed" else " auto"
}

@Composable
private fun DayPlanCard(day: PlannedDay) {
    ArmorCard("day ${day.position.week} ${day.position.day}") {
        Text("Day ${day.position.day}", style = SaiyanType.Small, color = TextMuted)
        Text(day.name, style = SaiyanType.Heading, color = TextHigh)
        day.exercises.forEach { exercise ->
            Text(exercise.name, style = SaiyanType.Body, color = TextHigh, modifier = Modifier.padding(top = 8.dp))
            exercise.setLines().forEach { Text(it, style = SaiyanType.Small, color = TextMuted) }
        }
    }
}

/** Equal sets in one line: "3 sets: 5 × 80%". */
private fun TemplateExercise.setLines(): List<String> {
    val groups = mutableListOf<Pair<TemplateSet, Int>>()
    sets.forEach { set ->
        val last = groups.lastOrNull()
        if (last?.first == set) groups[groups.lastIndex] = set to last.second + 1 else groups += set to 1
    }
    return groups.map { (set, count) -> (if (count == 1) "1 set: " else "$count sets: ") + set.summary() } +
        listOfNotNull(progressionKg?.let { "+${WeightFormatter.format(it)} when all reps are done" })
}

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

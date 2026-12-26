package com.saiyanstrong.presentation.screens.workout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.saiyanstrong.domain.model.DraftExercise
import com.saiyanstrong.domain.model.ProgramDay
import com.saiyanstrong.domain.model.SetLog
import com.saiyanstrong.domain.model.WorkoutDraft
import com.saiyanstrong.domain.util.videosText
import com.saiyanstrong.presentation.components.ConfirmDialog
import com.saiyanstrong.presentation.components.DeleteButton
import com.saiyanstrong.presentation.components.FitText
import com.saiyanstrong.presentation.components.MangaButton
import com.saiyanstrong.presentation.components.MangaDialog
import com.saiyanstrong.presentation.components.MangaPanel
import com.saiyanstrong.presentation.components.SaiyanSpacing
import com.saiyanstrong.presentation.components.SmallButton
import com.saiyanstrong.presentation.navigation.Screen
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.presentation.theme.SaiyanType
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.launch

/** Every way into the workout goes through here: with an unfinished one, the app asks before it starts another. */
class WorkoutStarter(
    /** The unfinished workout, or null. */
    val running: WorkoutDraft?,
    /** A route of [Screen.ActiveWorkout]. */
    val start: (route: String) -> Unit,
    val onContinue: () -> Unit,
    val onThrowAway: (WorkoutDraft) -> Unit,
    /** From the notification: opens the workout, if there still is one. */
    val openRunning: () -> Unit
) {
    fun startDay(day: ProgramDay) = start(Screen.ActiveWorkout.createRoute(templateId = day.template.id, programDayId = day.id))
}

@Composable
fun rememberWorkoutStarter(navController: NavHostController, viewModel: RunningWorkoutViewModel = hiltViewModel()): WorkoutStarter {
    val running by viewModel.running.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    /** What the user wanted to start, and the workout that is in the way. */
    var question by remember { mutableStateOf<Pair<String, WorkoutDraft>?>(null) }

    val open = { route: String ->
        // A double tap must not open two workouts.
        if (navController.currentDestination?.route != Screen.ActiveWorkout.route) {
            navController.forgetWorkoutScreens()
            navController.navigate(route)
        }
    }
    // The screen finds the unfinished workout by itself.
    val onContinue = { open(Screen.ActiveWorkout.createRoute()) }

    question?.let { (route, draft) ->
        StartAnotherDialog(
            draft, onDismiss = { question = null },
            onContinue = { question = null; onContinue() },
            onThrowAway = { question = null; scope.launch { viewModel.throwAway(draft); open(route) } }
        )
    }
    return WorkoutStarter(
        running = running,
        start = { route -> scope.launch { viewModel.find()?.let { question = route to it } ?: open(route) } },
        onContinue = onContinue,
        onThrowAway = { draft -> scope.launch { viewModel.throwAway(draft); navController.forgetWorkoutScreens() } },
        openRunning = { scope.launch { if (viewModel.find() != null) onContinue() } }
    )
}

/** Workout screens that wait behind another tab: they would show an older copy of the workout, or one that is thrown away. */
private fun NavHostController.forgetWorkoutScreens() {
    val firstScreens = listOf(Screen.WorkoutLanding.route, Screen.Programs.route, Screen.ActiveWorkout.route)
    // By id: by route it would try to read "{templateId}" as a number.
    graph.filter { it.route in firstScreens }.forEach { clearBackStack(it.id) }
}

/** On top of Home and the Workout tab while a workout isn't finished. */
@Composable
fun RunningWorkoutCard(draft: WorkoutDraft, onContinue: () -> Unit, onThrowAway: (WorkoutDraft) -> Unit) {
    val colors = LocalManga.current
    var showConfirm by remember { mutableStateOf(false) }
    if (showConfirm) ThrowAwayDialog(draft, onConfirm = { onThrowAway(draft) }, onDismiss = { showConfirm = false })
    MangaPanel("running workout", Modifier.padding(bottom = SaiyanSpacing.Gap)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            FitText("Workout running", SaiyanType.Title, colors.ink)
            Text("${draft.setsText()}, started ${draft.startText()}", style = SaiyanType.Body, color = colors.ink)
            MangaButton("Continue", onContinue, Modifier.fillMaxWidth())
            DeleteButton("Throw away", { showConfirm = true }, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun StartAnotherDialog(draft: WorkoutDraft, onContinue: () -> Unit, onThrowAway: () -> Unit, onDismiss: () -> Unit) {
    var showConfirm by remember { mutableStateOf(false) }
    if (showConfirm) {
        ThrowAwayDialog(draft, onThrowAway, onDismiss = { showConfirm = false })
        return
    }
    MangaDialog(
        "A workout is running", onDismiss,
        buttons = {
            SmallButton("Continue it", onContinue, Modifier.weight(1f), solid = true)
            DeleteButton("Throw away", { showConfirm = true }, Modifier.weight(1f))
        }
    ) {
        Text(
            "${draft.setsText()}, started ${draft.startText()}. Finish it or throw it away before you start another one.",
            style = SaiyanType.Body, color = LocalManga.current.ink
        )
    }
}

@Composable
internal fun ThrowAwayDialog(draft: WorkoutDraft, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val videos = videosText(draft.analysisIds.size + draft.clips.size, toAnalyse = draft.clips.size)
    val gone = draft.setsText() + videos?.let { " and $it" }.orEmpty()
    ConfirmDialog(
        title = "Throw away this workout?", message = "$gone. Started ${draft.startText()}. You can't undo this.",
        confirmLabel = "Throw away", dismissLabel = "Keep it", onConfirm = onConfirm, onDismiss = onDismiss
    )
}

private fun WorkoutDraft.setsText() = when (setCount) {
    0 -> "No sets yet"
    1 -> "1 set"
    else -> "$setCount sets"
}

/** "18:32", with the date if it wasn't today. */
private fun WorkoutDraft.startText(): String {
    val date = DateFormat.getDateInstance(DateFormat.MEDIUM)
    val time = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(startMs))
    return if (date.format(Date(startMs)) == date.format(Date())) time else "${date.format(Date(startMs))}, $time"
}

@PreviewLightDark
@Preview(name = "Big text", fontScale = 1.5f)
@Composable
private fun RunningWorkoutPreview() = SaiyanTheme {
    RunningWorkoutCard(
        WorkoutDraft(startedMs = 1_766_600_000_000, exercises = listOf(DraftExercise(1, List(4) { SetLog(setNumber = it + 1, weightKg = 100.0, reps = 5) }))),
        onContinue = {}, onThrowAway = {}
    )
}

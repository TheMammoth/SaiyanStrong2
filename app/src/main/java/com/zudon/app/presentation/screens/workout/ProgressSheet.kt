package com.zudon.app.presentation.screens.workout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zudon.app.domain.usecase.ExerciseMax
import com.zudon.app.domain.usecase.LiftMax
import com.zudon.app.presentation.components.FitText
import com.zudon.app.presentation.components.MangaSheet
import com.zudon.app.presentation.components.SmallButton
import com.zudon.app.presentation.screens.exercises.ChartCard
import com.zudon.app.presentation.screens.exercises.ChartPoint
import com.zudon.app.presentation.screens.exercises.ChartRange
import com.zudon.app.presentation.screens.exercises.EarlierTime
import com.zudon.app.presentation.screens.exercises.EqualSets
import com.zudon.app.presentation.screens.exercises.ExerciseProgress
import com.zudon.app.presentation.screens.exercises.filterRange
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType
import com.zudon.app.util.WeightFormatter

/** The chart button of an exercise: how it went until today, without leaving the workout. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProgressSheet(
    exerciseId: Int, exerciseName: String, max: LiftMax?, onOpenPage: () -> Unit, onDismiss: () -> Unit,
    viewModel: ProgressViewModel = hiltViewModel()
) {
    LaunchedEffect(exerciseId) { viewModel.onShow(exerciseId) }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    MangaSheet("progress sheet", onDismiss, rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        ProgressContent(exerciseName, max, uiState?.takeIf { it.exerciseId == exerciseId }, onOpenPage)
    }
}

@Composable
private fun ProgressContent(exerciseName: String, max: LiftMax?, uiState: ProgressUiState?, onOpenPage: () -> Unit) = Column(
    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 16.dp).padding(bottom = 16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp)
) {
    val colors = LocalManga.current
    FitText(exerciseName, ZudonType.Title, colors.ink, maxLines = 2)
    max?.sourceText()?.let { Text(it, style = ZudonType.Body, color = colors.ink) }
    if (uiState != null) {
        val progress = uiState.progress
        if (progress.e1RmChart.isEmpty()) Text("No earlier workouts with this lift.", style = ZudonType.Body, color = colors.ink)
        // Without kg there is no 1RM to show.
        if (progress.bestWeightKg > 0) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                BestNumber("Best estimated 1RM", WeightFormatter.formatOneRm(progress.bestE1RmKg), Modifier.weight(1f))
                BestNumber("Heaviest", WeightFormatter.format(progress.bestWeightKg), Modifier.weight(1f))
            }
            val points = remember(progress) { filterRange(progress.e1RmChart, ChartRange.THREE_MONTHS, System.currentTimeMillis()) }
            if (points.size >= 2) ChartCard("Last 3 months (est. 1RM, kg)", points)
            else Text("The chart needs two workouts with this lift in the last 3 months.", style = ZudonType.Body, color = colors.ink)
        }
        if (uiState.lastTimes.isNotEmpty()) Column {
            uiState.lastTimes.forEachIndexed { index, time ->
                if (index > 0) HorizontalDivider(thickness = 2.dp, color = colors.ink)
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(shortDate(time.dateMs), style = ZudonType.Body, color = colors.muted, modifier = Modifier.weight(1f))
                    Text(time.sets.joinToString(", ") { it.text() }, style = ZudonType.Body, color = colors.ink, modifier = Modifier.weight(3f))
                }
            }
        }
    }
    SmallButton("Open the exercise page", onOpenPage, Modifier.fillMaxWidth())
}

@Composable
private fun BestNumber(label: String, value: String, modifier: Modifier) = Column(modifier) {
    Text(label, style = ZudonType.Small, color = LocalManga.current.muted)
    FitText(value, ZudonType.Display, LocalManga.current.ink)
}

/** "220 × 4 (3 sets)", or "12 reps" without kg. */
internal fun EqualSets.text(): String =
    (if (weightKg > 0) "${weightKg.fmtKg()} × $reps" else if (reps == 1) "1 rep" else "$reps reps") + if (count > 1) " ($count sets)" else ""

@PreviewLightDark
@Preview(name = "Big text", fontScale = 1.5f, widthDp = 320)
@Composable
private fun ProgressPreview() = ZudonTheme {
    val now = System.currentTimeMillis()
    val week = 7 * 86_400_000L
    ProgressContent(
        "Deadlift", LiftMax(ExerciseMax(autoKg = 258.3, fixedKg = null)),
        ProgressUiState(
            1, ExerciseProgress(258.3, 250.0, listOf(235.0, 241.0, 239.0, 258.3).mapIndexed { index, kg -> ChartPoint(now - (4 - index) * week, kg) }),
            listOf(
                EarlierTime(now - week, listOf(EqualSets(250.0, 1, 1), EqualSets(220.0, 4, 3))), EarlierTime(now - 2 * week, listOf(EqualSets(242.5, 1, 1)))
            )
        ),
        onOpenPage = {}
    )
}

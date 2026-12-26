package com.saiyanstrong.presentation.screens.week

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saiyanstrong.domain.model.Muscle
import com.saiyanstrong.domain.util.LiftWork
import com.saiyanstrong.domain.util.TrainingWeek
import com.saiyanstrong.domain.util.WorkSummary
import com.saiyanstrong.presentation.components.FitText
import com.saiyanstrong.presentation.components.MangaIconButton
import com.saiyanstrong.presentation.components.MangaPanel
import com.saiyanstrong.presentation.components.RowLine
import com.saiyanstrong.presentation.components.SaiyanSpacing
import com.saiyanstrong.presentation.components.ScreenHeader
import com.saiyanstrong.presentation.components.ScreenPreviews
import com.saiyanstrong.presentation.components.SmallButton
import com.saiyanstrong.presentation.components.ValueRow
import com.saiyanstrong.presentation.components.WhyKjSheet
import com.saiyanstrong.presentation.components.missingSetsNote
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.Slant
import com.saiyanstrong.util.WeightFormatter
import com.saiyanstrong.util.WorkFormatter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** One training week: work per lift and hard sets per muscle. */
@Composable
fun WeekScreen(onBack: () -> Unit, viewModel: WeekViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showWhy by rememberSaveable { mutableStateOf(false) }
    if (showWhy) WhyKjSheet(onDismiss = { showWhy = false })

    WeekPage(state, onBack, onWhy = { showWhy = true }, onEarlier = viewModel::onEarlier, onLater = viewModel::onLater)
}

/** [state] = null: still loading. */
@Composable
private fun WeekPage(state: WeekUiState?, onBack: () -> Unit, onWhy: () -> Unit, onEarlier: () -> Unit, onLater: () -> Unit) {
    val colors = LocalManga.current
    Column(Modifier.fillMaxSize().background(colors.paper)) {
        ScreenHeader(title = "Weekly work", onBack = onBack, actions = {
            SmallButton("Why kJ?", onWhy, Modifier.padding(start = 8.dp, end = 12.dp))
        })
        if (state == null) return@Column
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = SaiyanSpacing.Screen).padding(bottom = SaiyanSpacing.Section),
            verticalArrangement = Arrangement.spacedBy(SaiyanSpacing.Gap)
        ) {
            WeekPicker(state, onEarlier, onLater)
            if (state.summary.sets == 0) {
                Text(
                    "No sets logged this week.", style = SaiyanType.Body, color = colors.ink, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp)
                )
            } else {
                WeekContent(state)
            }
        }
    }
}

@Composable
private fun WeekPicker(state: WeekUiState, onEarlier: () -> Unit, onLater: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        MangaIconButton(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Earlier week", onEarlier, enabled = state.hasEarlier)
        Text(
            weekLabel(state.week, state.weeksAgo), style = SaiyanType.Title, color = LocalManga.current.ink,
            textAlign = TextAlign.Center, modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
        )
        MangaIconButton(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Later week", onLater, enabled = state.weeksAgo > 0)
    }
}

@Composable
private fun WeekContent(state: WeekUiState) {
    val summary = state.summary
    val colors = LocalManga.current
    MangaPanel("week") {
        Text("Work", style = SaiyanType.Body, color = colors.ink)
        FitText(summary.kilojoules?.let { WorkFormatter.format(it, summary.estimated) } ?: "—", SaiyanType.Display, colors.ink)
        summary.kilojoules?.let {
            Text(WorkFormatter.formatKwh(it, summary.estimated), style = SaiyanType.Body, color = colors.ink)
        }
        Text(
            "${summary.hardSets} hard ${if (summary.hardSets == 1) "set" else "sets"} of ${summary.sets}",
            style = SaiyanType.Body, color = colors.ink
        )
        Text(
            "${WeightFormatter.formatVolume(summary.tonnageKg)} tonnage, ${state.sessions} ${if (state.sessions == 1) "session" else "sessions"}",
            style = SaiyanType.Small, color = colors.muted
        )
        missingSetsNote(summary.missingSets)?.let {
            Text("$it. Open the workout in History and tap \"— kJ\" to see why.", style = SaiyanType.Small, color = colors.muted)
        }
    }

    if (summary.perLift.isNotEmpty()) MangaPanel("work per lift", slant = Slant.LEFT) {
        Text("Work per lift", style = SaiyanType.Title, color = colors.ink)
        val max = summary.perLift.first().kilojoules
        summary.perLift.forEach { LiftBar(it, max) }
    }

    if (summary.hardSetsByMuscle.isNotEmpty()) MangaPanel("week list") {
        Text("Hard sets per muscle", style = SaiyanType.Title, color = colors.ink)
        Text("Main muscles count 1 per hard set, helpers 0.5.", style = SaiyanType.Small, color = colors.muted)
        summary.hardSetsByMuscle.entries.forEachIndexed { index, (muscle, sets) ->
            if (index > 0) RowLine()
            ValueRow(muscle.label, WorkFormatter.formatSets(sets), valueStyle = SaiyanType.Number)
        }
    }
}

/** Name and value above a bar; the longest bar is the week's biggest lift. */
@Composable
private fun LiftBar(lift: LiftWork, maxKilojoules: Double) {
    val fraction = if (maxKilojoules > 0.0) (lift.kilojoules / maxKilojoules).toFloat().coerceIn(0.01f, 1f) else 0.01f
    Column {
        ValueRow(lift.exerciseName, WorkFormatter.format(lift.kilojoules, lift.estimated))
        Box(Modifier.fillMaxWidth(fraction).height(12.dp).background(LocalManga.current.ink))
    }
}

private fun weekLabel(week: TrainingWeek, weeksAgo: Int): String = when (weeksAgo) {
    0 -> "This week"
    1 -> "Last week"
    else -> {
        val format = SimpleDateFormat("d MMM", Locale.US)
        "${format.format(Date(week.startMs))} – ${format.format(Date(week.endMs - 1))}"
    }
}

private val previewSummary = WorkSummary(
    kilojoules = 142.6, estimated = true, missingSets = 2, sets = 31, hardSets = 18, tonnageKg = 14_250.0,
    perLift = listOf(
        LiftWork("Squat (Barbell)", 62.4, false), LiftWork("Close-grip bench press with a three second pause", 21.0, true), LiftWork("Curl", 0.0, true)
    ),
    hardSetsByMuscle = mapOf(Muscle.QUADS to 9.5, Muscle.HAMSTRINGS to 0.5)
)

@Composable
private fun WeekPreviewOf(summary: WorkSummary) = SaiyanTheme {
    WeekPage(WeekUiState(TrainingWeek.of(1_700_000_000_000), weeksAgo = 0, sessions = 1, summary = summary, hasEarlier = true), {}, {}, {}, {})
}

@ScreenPreviews
@Composable
private fun WeekPreview() = WeekPreviewOf(previewSummary)

@ScreenPreviews
@Composable
private fun EmptyWeekPreview() = WeekPreviewOf(WorkSummary(null, false, 0, 0, 0, 0.0, emptyList(), emptyMap()))

package com.saiyanstrong.presentation.screens.week

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saiyanstrong.domain.util.LiftWork
import com.saiyanstrong.domain.util.TrainingWeek
import com.saiyanstrong.presentation.components.ArmorCard
import com.saiyanstrong.presentation.components.SaiyanSpacing
import com.saiyanstrong.presentation.components.ScreenHeader
import com.saiyanstrong.presentation.components.SectionGap
import com.saiyanstrong.presentation.components.SectionTitle
import com.saiyanstrong.presentation.components.WhyKjSheet
import com.saiyanstrong.presentation.components.missingSetsNote
import com.saiyanstrong.presentation.theme.LocalSaiyanAccent
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.TextHigh
import com.saiyanstrong.presentation.theme.TextMuted
import com.saiyanstrong.presentation.theme.Void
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

    Column(Modifier.fillMaxSize().background(Void)) {
        ScreenHeader(title = "Weekly work", onBack = onBack, actions = {
            TextButton(onClick = { showWhy = true }) {
                Text("Why kJ?", style = SaiyanType.Body, color = LocalSaiyanAccent.current)
            }
        })
        state?.let { s ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = SaiyanSpacing.Screen)) {
                WeekPicker(s, onEarlier = viewModel::onEarlier, onLater = viewModel::onLater)
                Spacer(Modifier.height(SaiyanSpacing.Gap))
                if (s.summary.sets == 0) {
                    Text(
                        "No sets logged this week.", style = SaiyanType.Body, color = TextMuted, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp)
                    )
                } else {
                    WeekContent(s)
                }
                Spacer(Modifier.height(SaiyanSpacing.Section))
            }
        }
    }
}

@Composable
private fun WeekPicker(state: WeekUiState, onEarlier: () -> Unit, onLater: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onEarlier, enabled = state.hasEarlier) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Earlier week",
                tint = if (state.hasEarlier) TextHigh else TextMuted.copy(alpha = 0.3f)
            )
        }
        Text(
            weekLabel(state.week, state.weeksAgo), style = SaiyanType.Heading, color = TextHigh,
            textAlign = TextAlign.Center, modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onLater, enabled = state.weeksAgo > 0) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Later week",
                tint = if (state.weeksAgo > 0) TextHigh else TextMuted.copy(alpha = 0.3f)
            )
        }
    }
}

@Composable
private fun WeekContent(state: WeekUiState) {
    val summary = state.summary
    ArmorCard("week", highlight = LocalSaiyanAccent.current) {
        Text("Work", style = SaiyanType.Small, color = TextMuted)
        Text(
            summary.kilojoules?.let { WorkFormatter.format(it, summary.estimated) } ?: "—",
            style = SaiyanType.Number.copy(fontSize = 34.sp, lineHeight = 38.sp), color = TextHigh
        )
        summary.kilojoules?.let {
            Text(WorkFormatter.formatKwh(it, summary.estimated), style = SaiyanType.Body, color = TextHigh)
        }
        Text(
            "${summary.hardSets} hard ${if (summary.hardSets == 1) "set" else "sets"} of ${summary.sets}",
            style = SaiyanType.Body, color = TextHigh
        )
        Text(
            "${WeightFormatter.formatVolume(summary.tonnageKg)} tonnage · ${state.sessions} ${if (state.sessions == 1) "session" else "sessions"}",
            style = SaiyanType.Small, color = TextMuted
        )
        missingSetsNote(summary.missingSets)?.let {
            Text("$it. Open the workout in History and tap \"— kJ\" to see why.", style = SaiyanType.Small, color = TextMuted)
        }
    }

    if (summary.perLift.isNotEmpty()) {
        SectionGap()
        SectionTitle("Work per lift")
        val max = summary.perLift.first().kilojoules
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            summary.perLift.forEach { LiftBar(it, max) }
        }
    }

    if (summary.hardSetsByMuscle.isNotEmpty()) {
        SectionGap()
        SectionTitle("Hard sets per muscle")
        Text(
            "Main muscles count 1 per hard set, helpers 0.5.", style = SaiyanType.Small, color = TextMuted,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        ArmorCard("week list") {
            summary.hardSetsByMuscle.forEach { (muscle, sets) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                    Text(muscle.label, style = SaiyanType.Body, color = TextHigh, modifier = Modifier.weight(1f))
                    Text(WorkFormatter.formatSets(sets), style = SaiyanType.Body.copy(fontFeatureSettings = "tnum"), color = TextHigh)
                }
            }
        }
    }
}

/** Name and value above a thin bar; the longest bar is the week's biggest lift. */
@Composable
private fun LiftBar(lift: LiftWork, maxKilojoules: Double) {
    val fraction = if (maxKilojoules > 0.0) (lift.kilojoules / maxKilojoules).toFloat().coerceIn(0.01f, 1f) else 0.01f
    Column {
        Row(Modifier.fillMaxWidth()) {
            Text(
                lift.exerciseName, style = SaiyanType.Body, color = TextHigh, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(end = 8.dp)
            )
            Text(
                WorkFormatter.format(lift.kilojoules, lift.estimated),
                style = SaiyanType.Body.copy(fontFeatureSettings = "tnum"), color = TextHigh
            )
        }
        Box(
            Modifier.padding(top = 4.dp).fillMaxWidth(fraction).height(10.dp)
                .background(LocalSaiyanAccent.current, RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))
        )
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

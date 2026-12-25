package com.saiyanstrong.presentation.screens.exercises

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.saiyanstrong.domain.model.ExerciseMedia
import com.saiyanstrong.domain.util.artFor
import com.saiyanstrong.presentation.components.FitText
import com.saiyanstrong.presentation.components.MangaPanel
import com.saiyanstrong.presentation.components.StartAndFinish
import com.saiyanstrong.presentation.components.isBigText
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.util.PowerFormatter
import com.saiyanstrong.util.WeightFormatter
import java.text.DateFormat
import java.util.Date

// The About, Records and History tabs as items of the exercise page. Charts: ExerciseCharts.kt.

internal fun LazyListScope.aboutItems(
    uiState: ExerciseDetailUiState, media: ExerciseMedia?, maxCard: @Composable () -> Unit, romCard: @Composable () -> Unit, styleCard: (@Composable () -> Unit)?
) {
    val exercise = uiState.exercise ?: return
    item(key = "pictures") { StartAndFinish(artFor(exercise)) }
    item(key = "max") { maxCard() }
    item(key = "rom") { romCard() }
    if (styleCard != null) item(key = "styles") { styleCard() }
    item(key = "category") { TextPanel("Category", exercise.category.name.pretty()) }
    item(key = "primary") { TextPanel("Primary muscles", exercise.primaryMuscles.joinToString(", ") { it.name.pretty() }) }
    if (exercise.secondaryMuscles.isNotEmpty()) {
        item(key = "secondary") { TextPanel("Secondary muscles", exercise.secondaryMuscles.joinToString(", ") { it.name.pretty() }) }
    }
    val steps = media?.instructions.orEmpty()
    if (steps.isNotEmpty()) item(key = "instructions") {
        val colors = LocalManga.current
        MangaPanel("instructions") {
            Text("Instructions", style = SaiyanType.Title, color = colors.ink)
            steps.forEachIndexed { index, step ->
                Row(Modifier.padding(top = 8.dp)) {
                    Text("${index + 1}.", style = SaiyanType.Body.copy(fontWeight = FontWeight.Bold), color = colors.ink, modifier = Modifier.padding(end = 8.dp))
                    Text(step, style = SaiyanType.Body, color = colors.ink)
                }
            }
        }
    }
    item(key = "lifetime") { RecordPanel("Total sets", "${uiState.totalSets}") }
    item(key = "lifetime volume") { RecordPanel("Total volume", WeightFormatter.formatVolume(uiState.totalVolumeKg)) }
}

internal fun LazyListScope.recordItems(uiState: ExerciseDetailUiState) {
    if (uiState.sessionHistory.isEmpty()) {
        item(key = "no records") { EmptyTabPanel("No records yet. Log a set to set your first PR.") }
        return
    }
    val single = uiState.bestSingle
    item(key = "1RM") {
        RecordPanel("1RM", single?.let { WeightFormatter.format(it.weightKg) } ?: "—", single?.let { "Your best single, ${formatShortDate(it.dateMs)}" } ?: "No single yet")
    }
    item(key = "estimated 1RM") { RecordPanel("Estimated 1RM", WeightFormatter.formatOneRm(uiState.bestE1RmKg), "Worked out from your best set") }
    item(key = "max weight") { RecordPanel("Max weight", WeightFormatter.format(uiState.bestWeightKg)) }
    item(key = "max volume") { RecordPanel("Max session volume", WeightFormatter.formatVolume(uiState.maxSessionVolumeKg)) }
    uiState.bestPower?.let { (set, power) ->
        item(key = "best power") {
            RecordPanel(
                "Best horsepower", PowerFormatter.format(power.watts, power.estimated),
                "${PowerFormatter.formatWatts(power.watts)}, ${WeightFormatter.format(set.weightKg)} × ${set.reps}, ${formatShortDate(set.dateMs)}"
            )
        }
    }
    if (uiState.repMaxRecords.isNotEmpty()) item(key = "rep table") { RepTable(uiState.repMaxRecords) }
}

internal fun LazyListScope.historyItems(uiState: ExerciseDetailUiState, styleNames: Map<Long, String>) {
    if (uiState.sessionHistory.isEmpty()) {
        item(key = "no history") { EmptyTabPanel("Not performed yet. Previous performances of this lift will show here.") }
        return
    }
    items(uiState.sessionHistory, key = { "history ${it.dateMs}" }) { WorkoutPanel(it, uiState, styleNames) }
}

/** A name, a big number and maybe a line about it. */
@Composable
private fun RecordPanel(label: String, value: String, detail: String? = null) {
    val colors = LocalManga.current
    MangaPanel(label) {
        Text(label, style = SaiyanType.Body, color = colors.ink)
        FitText(value, SaiyanType.Display, colors.ink)
        detail?.let { Text(it, style = SaiyanType.Small, color = colors.muted) }
    }
}

@Composable
private fun TextPanel(title: String, text: String) {
    val colors = LocalManga.current
    MangaPanel(title) {
        Text(title, style = SaiyanType.Small, color = colors.muted)
        Text(text, style = SaiyanType.Body, color = colors.ink)
    }
}

/** The best set for every number of reps. With big text the estimate stands under the set. */
@Composable
private fun RepTable(records: List<RepMaxRecord>) {
    val colors = LocalManga.current
    val bigText = isBigText()
    MangaPanel("rep table") {
        Text("Best set per number of reps", style = SaiyanType.Title, color = colors.ink)
        records.forEachIndexed { i, record ->
            if (i > 0) HorizontalDivider(thickness = 2.dp, color = colors.ink)
            val estimate = "Est. 1RM ${WeightFormatter.formatOneRm(record.estimatedOneRmKg)}"
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.widthIn(min = 56.dp).padding(end = 12.dp)) {
                    Text("${record.reps}", style = SaiyanType.Number, color = colors.ink)
                    Text(if (record.reps == 1) "rep" else "reps", style = SaiyanType.Small, color = colors.muted)
                }
                Column(Modifier.weight(1f)) {
                    Text(WeightFormatter.format(record.weightKg), style = SaiyanType.Heading, color = colors.ink)
                    Text(formatShortDate(record.dateMs), style = SaiyanType.Small, color = colors.muted)
                    if (bigText) Text(estimate, style = SaiyanType.Small, color = colors.ink)
                }
                if (!bigText) Text(estimate, style = SaiyanType.Small, color = colors.ink)
            }
        }
    }
}

@Composable
private fun WorkoutPanel(group: SessionHistoryGroup, uiState: ExerciseDetailUiState, styleNames: Map<Long, String>) {
    val colors = LocalManga.current
    val best = group.sets.maxByOrNull { epley(it.weightKg, it.reps) }
    MangaPanel("history ${group.dateMs}") {
        Text(formatFullDate(group.dateMs), style = SaiyanType.Title, color = colors.ink)
        Text(
            "${group.sets.size} ${if (group.sets.size == 1) "set" else "sets"}, ${WeightFormatter.formatVolume(group.sets.sumOf { it.weightKg * it.reps })}",
            style = SaiyanType.Small, color = colors.muted
        )
        group.sets.forEachIndexed { index, set ->
            val isBest = set === best
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${index + 1}", style = SaiyanType.Body, color = colors.muted, modifier = Modifier.widthIn(min = 24.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "${WeightFormatter.format(set.weightKg)} × ${set.reps}" + if (set.isFailure) "  F" else "",
                        style = SaiyanType.Body.copy(fontWeight = if (isBest) FontWeight.Bold else FontWeight.Normal),
                        color = if (set.isFailure) colors.redText else colors.ink
                    )
                    uiState.powerBySetId[set.setLogId]?.let {
                        Text(PowerFormatter.format(it.watts, it.estimated), style = SaiyanType.Small, color = colors.ink)
                    }
                    styleNames[set.styleId]?.let { Text(it, style = SaiyanType.Small, color = colors.muted) }
                }
                if (isBest) Text("Best", style = SaiyanType.Heading, color = colors.ink)
            }
        }
    }
}

@Composable
internal fun EmptyTabPanel(message: String) = MangaPanel("empty tab") {
    Text(message, style = SaiyanType.Body, color = LocalManga.current.ink)
}

private fun epley(weightKg: Double, reps: Int): Double = if (reps <= 1) weightKg else weightKg * (1.0 + reps / 30.0)

private fun String.pretty(): String = replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }

private fun formatShortDate(dateMs: Long): String = DateFormat.getDateInstance(DateFormat.SHORT).format(Date(dateMs))

private fun formatFullDate(dateMs: Long): String = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(dateMs))

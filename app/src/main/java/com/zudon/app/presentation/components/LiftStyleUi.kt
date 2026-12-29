package com.zudon.app.presentation.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zudon.app.domain.model.LiftStyle
import com.zudon.app.domain.model.RepStop
import com.zudon.app.domain.model.StyledLift
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonType
import java.util.Locale

/** What stopping between reps is called on [lift]. */
fun RepStop.label(lift: StyledLift?): String = when {
    this == RepStop.TOUCH_AND_GO -> "Touch and go"
    lift == StyledLift.DEADLIFT -> "Dead stop"
    else -> "Paused"
}

/** "Low bar · hips at 40 cm", for a pull-up or dip "60 cm"; null when nothing is set. */
fun LiftStyle.summary(): String? = listOfNotNull(
    barPosition?.label,
    squatHipCm?.let { "hips at ${cm(it)} cm" },
    kneeTravelCm?.let { "knees ${cm(it)} cm forward" },
    arch?.label,
    gripWidthCm?.let { if (StyledLift.of(exerciseId)?.isGripLift == true) "${cm(it)} cm" else "grip ${cm(it)} cm" },
    stance?.label,
    stanceWidthCm?.let { "stance ${cm(it)} cm" },
    repStop?.label(StyledLift.of(exerciseId))
).joinToString(" · ").ifEmpty { null }

private fun cm(value: Double) = if (value % 1.0 == 0.0) value.toLong().toString() else "%.1f".format(Locale.US, value)

/** A set's style ("Competition", "+ Style"); tap to change. [styles] = all styles of the lift; nothing is
 * drawn for lifts without styles. */
@Composable
fun SetStyleChip(styleId: Long?, styles: List<LiftStyle>, seed: String, onSelect: (Long?) -> Unit, modifier: Modifier = Modifier) {
    if (styles.isEmpty()) return
    var showSheet by remember { mutableStateOf(false) }
    val current = styles.firstOrNull { it.id == styleId }
    SetChip(current?.name ?: "+ Style", isSet = current != null, seed = seed, onClick = { showSheet = true }, modifier = modifier)
    if (showSheet) {
        StylePickerSheet(styleId, styles, onSelect = { onSelect(it); showSheet = false }, onDismiss = { showSheet = false })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StylePickerSheet(currentId: Long?, styles: List<LiftStyle>, onSelect: (Long?) -> Unit, onDismiss: () -> Unit) {
    MangaSheet("pick a style", onDismiss) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding()
                .padding(horizontal = 20.dp).padding(bottom = 20.dp)
        ) {
            Text("STYLE", style = ZudonType.Title, color = LocalManga.current.ink, modifier = Modifier.padding(bottom = 8.dp))
            styles.filter { !it.archived || it.id == currentId }.forEach { style ->
                StyleOption(style.name, style.summary(), selected = style.id == currentId) { onSelect(style.id) }
            }
            StyleOption("No style", null, selected = currentId == null) { onSelect(null) }
            Text(
                "Add or change styles on the lift's About tab in Exercises.",
                style = ZudonType.Small, color = LocalManga.current.muted, modifier = Modifier.padding(top = 12.dp)
            )
        }
    }
}

@Composable
private fun StyleOption(name: String, detail: String?, selected: Boolean, onClick: () -> Unit) {
    val colors = LocalManga.current
    Column(
        Modifier.fillMaxWidth()
            .then(if (selected) Modifier.cutBox(name, colors.ink, colors.ink) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp)
    ) {
        Text(
            name, style = ZudonType.Body.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal),
            color = if (selected) colors.onInk else colors.ink
        )
        detail?.let { Text(it, style = ZudonType.Small, color = if (selected) colors.onInk else colors.muted) }
    }
}

/** The style of a filmed set: "By reps" (singles Competition, 2+ Gym), one of the styles, or none. A lift that starts with
 * Normal has that in place of "By reps". */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StyleChoiceRow(styles: List<LiftStyle>, choice: Long, onSelect: (Long) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val startsWithNormal = styles.firstOrNull()?.let { StyledLift.of(it.exerciseId) }?.startsWithNormal == true
        // For a filmed set of any reps; null = Normal was removed.
        val normalId = if (startsWithNormal) LiftStyle.forReps(styles, reps = 1)?.id else null
        if (!startsWithNormal) ZudonChip("By reps", selected = choice == LiftStyle.AUTO_ID, onClick = { onSelect(LiftStyle.AUTO_ID) })
        styles.forEach {
            ZudonChip(it.name, selected = it.id == choice || choice == LiftStyle.AUTO_ID && it.id == normalId, onClick = { onSelect(it.id) })
        }
        val isNone = choice == LiftStyle.NONE_ID || choice == LiftStyle.AUTO_ID && startsWithNormal && normalId == null
        ZudonChip("No style", selected = isNone, onClick = { onSelect(LiftStyle.NONE_ID) })
    }
}

/** "All" plus one chip per style. [selectedId] null = all. */
@Composable
fun StyleFilterRow(styles: List<LiftStyle>, selectedId: Long?, onSelect: (Long?) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ZudonChip("All", selected = selectedId == null, onClick = { onSelect(null) })
        styles.forEach { ZudonChip(it.name, selected = it.id == selectedId, onClick = { onSelect(it.id) }) }
    }
}

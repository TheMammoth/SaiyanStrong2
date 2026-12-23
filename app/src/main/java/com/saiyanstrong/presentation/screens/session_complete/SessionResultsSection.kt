package com.saiyanstrong.presentation.screens.session_complete

import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import com.saiyanstrong.presentation.theme.Armor
import com.saiyanstrong.presentation.theme.ArmorRaised
import com.saiyanstrong.presentation.theme.ArmorShape
import com.saiyanstrong.presentation.theme.ChipShape
import com.saiyanstrong.presentation.theme.Danger
import com.saiyanstrong.presentation.theme.Hairline
import com.saiyanstrong.presentation.theme.LocalSaiyanAccent
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.ScouterGreen
import com.saiyanstrong.presentation.theme.TextHigh
import com.saiyanstrong.presentation.theme.TextMuted
import com.saiyanstrong.presentation.theme.Void
import com.saiyanstrong.domain.model.VideoAnalysisSummary
import com.saiyanstrong.presentation.components.AnalysisThumbnail
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalFocusManager
import com.saiyanstrong.domain.model.BarPathAnalysis
import com.saiyanstrong.domain.model.LiftStyle
import com.saiyanstrong.domain.model.SetLog
import com.saiyanstrong.domain.model.WorkResult
import com.saiyanstrong.presentation.components.ConfirmDialog
import com.saiyanstrong.presentation.components.SetCell
import com.saiyanstrong.presentation.components.SetStyleChip
import com.saiyanstrong.presentation.components.SetWorkLabel
import com.saiyanstrong.presentation.components.StepperRow
import com.saiyanstrong.util.WeightFormatter


private fun Double.fmtKg(): String = WeightFormatter.format(this).replace(" kg", "")

/** Per-exercise card in the RESULTS section: summary header + every logged set, editable inline. */
@Composable
internal fun ExerciseResultCard(
    row: ExerciseRow,
    barPathBySetId: Map<Long, BarPathAnalysis> = emptyMap(),
    analysesBySetId: Map<Long, VideoAnalysisSummary> = emptyMap(),
    onOpenAnalysis: (Long) -> Unit = {},
    onCompareAnalysis: (Long) -> Unit = {},
    onEditSet: (setLogId: Long, weightKg: Double, reps: Int, isFailure: Boolean) -> Unit,
    onDeleteSet: (setLogId: Long) -> Unit,
    workFor: (SetLog) -> WorkResult? = { null },
    styles: List<LiftStyle> = emptyList(),
    onSetStyle: (setLogId: Long, styleId: Long?) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val stepKg = if (row.name.contains("Dumbbell", true) || row.name.contains("Kettlebell", true)) 2.0 else 2.5

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(ArmorShape)
            .background(Armor)
            .border(1.dp, Hairline, ArmorShape)
            .padding(vertical = 12.dp, horizontal = 12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                row.name, style = SaiyanType.Heading, color = TextHigh,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
            )
            Column(horizontalAlignment = Alignment.End) {
                Text("Best ${WeightFormatter.format(row.bestWeightKg)}", style = SaiyanType.Body.copy(fontWeight = FontWeight.Bold), color = LocalSaiyanAccent.current)
                Text("e1RM ${WeightFormatter.formatOneRm(row.estOneRmKg)}", style = SaiyanType.Small, color = TextMuted)
            }
        }

        if (row.sets.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp)) {
                Text("Set",  style = SaiyanType.Small, color = TextMuted, modifier = Modifier.width(32.dp))
                Text("kg",   style = SaiyanType.Small, color = TextMuted, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                Text("Reps", style = SaiyanType.Small, color = TextMuted, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            }
            row.sets.forEach { set ->
                EditableResultSetRow(
                    set = set,
                    stepKg = stepKg,
                    barPathAnalysis = barPathBySetId[set.id],
                    analysis = analysesBySetId[set.id],
                    onOpenAnalysis = onOpenAnalysis, onCompareAnalysis = onCompareAnalysis,
                    onEdit = { kg, reps, fail -> onEditSet(set.id, kg, reps, fail) },
                    onDelete = { onDeleteSet(set.id) },
                    work = workFor(set),
                    styles = styles,
                    onSetStyle = { onSetStyle(set.id, it) },
                    modifier = Modifier.padding(vertical = 1.dp)
                )
            }
        }
    }
}

@Composable
private fun EditableResultSetRow(
    set: SetLog,
    stepKg: Double,
    barPathAnalysis: BarPathAnalysis? = null,
    analysis: VideoAnalysisSummary? = null,
    onOpenAnalysis: (Long) -> Unit = {},
    onCompareAnalysis: (Long) -> Unit = {},
    onEdit: (Double, Int, Boolean) -> Unit,
    onDelete: () -> Unit,
    work: WorkResult? = null,
    styles: List<LiftStyle> = emptyList(),
    onSetStyle: (Long?) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var kgTfv by remember(set.id) { mutableStateOf(TextFieldValue(set.weightKg.fmtKg())) }
    var repsTfv by remember(set.id) { mutableStateOf(TextFieldValue("${set.reps}")) }
    var editFail by remember(set.id) { mutableStateOf(set.isFailure) }
    var focusedCell by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showBarPathDetail by remember(set.id) { mutableStateOf(false) }
    val kgFocus = remember { FocusRequester() }
    val repsFocus = remember { FocusRequester() }
    val focusMgr = LocalFocusManager.current

    fun confirm() {
        val kg = kgTfv.text.toDoubleOrNull() ?: set.weightKg
        val r = repsTfv.text.toIntOrNull() ?: set.reps
        onEdit(kg, r, editFail)
        focusMgr.clearFocus()
    }

    if (showDeleteConfirm) {
        ConfirmDialog(
            title = "Delete set ${set.setNumber}?",
            message = "${set.weightKg.fmtKg()} kg × ${set.reps} will be removed and totals recalculated.",
            onConfirm = onDelete,
            onDismiss = { showDeleteConfirm = false }
        )
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth()
                .clip(ChipShape)
                .background(ArmorRaised)
                .pointerInput(Unit) { detectTapGestures(onLongPress = { showDeleteConfirm = true }) }
                .padding(vertical = 6.dp, horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (editFail) "F" else "${set.setNumber}",
                style = SaiyanType.Body.copy(fontWeight = FontWeight.Bold),
                color = if (editFail) Danger else TextHigh,
                modifier = Modifier.width(32.dp).clickable {
                    val f = !editFail; editFail = f
                    onEdit(kgTfv.text.toDoubleOrNull() ?: set.weightKg, repsTfv.text.toIntOrNull() ?: set.reps, f)
                }
            )
            SetCell(
                value = kgTfv, onValueChange = { kgTfv = it },
                keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next,
                onImeAction = { repsFocus.requestFocus() },
                focusRequester = kgFocus,
                onFocusChanged = { if (it) focusedCell = "kg" else if (focusedCell == "kg") focusedCell = null },
                modifier = Modifier.weight(1f)
            )
            SetCell(
                value = repsTfv, onValueChange = { repsTfv = it },
                keyboardType = KeyboardType.Number, imeAction = ImeAction.Done,
                onImeAction = { confirm() },
                focusRequester = repsFocus,
                onFocusChanged = { if (it) focusedCell = "reps" else if (focusedCell == "reps") focusedCell = null },
                modifier = Modifier.weight(1f)
            )
            if (barPathAnalysis != null) {
                IconButton(onClick = { showBarPathDetail = !showBarPathDetail }) {
                    Icon(Icons.Filled.Speed, contentDescription = "Bar speed", tint = ScouterGreen, modifier = Modifier.size(20.dp))
                }
            }
            analysis?.let {
                AnalysisThumbnail(it.thumbnailPath, it.isPr, onClick = { onOpenAnalysis(it.id) }, onLongClick = { onCompareAnalysis(it.id) }, modifier = Modifier.padding(start = 6.dp))
            }
        }

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).padding(start = 32.dp, top = 3.dp, bottom = 3.dp)) {
                SetStyleChip(set.styleId, styles, onSelect = onSetStyle)
            }
            work?.let { SetWorkLabel(it) }
        }

        when (focusedCell) {
            "kg" -> StepperRow(stepLabel = stepKg.fmtKg(), onStep = { direction ->
                val kg = ((kgTfv.text.toDoubleOrNull() ?: set.weightKg) + direction * stepKg).coerceAtLeast(0.0)
                kgTfv = TextFieldValue(kg.fmtKg())
                onEdit(kg, repsTfv.text.toIntOrNull() ?: set.reps, editFail)
            })
            "reps" -> StepperRow(stepLabel = "1", onStep = { direction ->
                val reps = ((repsTfv.text.toIntOrNull() ?: set.reps) + direction).coerceAtLeast(1)
                repsTfv = TextFieldValue("$reps")
                onEdit(kgTfv.text.toDoubleOrNull() ?: set.weightKg, reps, editFail)
            })
        }

        if (showBarPathDetail && barPathAnalysis != null) {
            BarPathDetailBlock(barPathAnalysis)
        }
    }
}

@Composable
private fun BarPathDetailBlock(analysis: BarPathAnalysis) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .clip(ChipShape)
            .background(Void)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(analysis.velocityZone.label, style = SaiyanType.Body.copy(fontWeight = FontWeight.SemiBold), color = ScouterGreen)
        BarPathStatLine("Peak velocity (approx.)", "%.2f m/s".format(analysis.peakVelocityMs))
        BarPathStatLine("Mean velocity", "%.2f m/s".format(analysis.meanConcentricVelocityMs))
        BarPathStatLine("Peak power", "%.0f W".format(analysis.peakPowerWatts))
        BarPathStatLine("Mean power", "%.0f W".format(analysis.meanPowerWatts))
        BarPathStatLine("Range of motion", "%.1f cm".format(analysis.rangeOfMotionCm))
        BarPathStatLine("Bar path deviation", "%.1f cm".format(analysis.barPathDeviationCm))
    }
}

@Composable
private fun BarPathStatLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = SaiyanType.Small, color = TextMuted)
        Text(value, style = SaiyanType.Small.copy(fontFeatureSettings = "tnum"), color = ScouterGreen)
    }
}

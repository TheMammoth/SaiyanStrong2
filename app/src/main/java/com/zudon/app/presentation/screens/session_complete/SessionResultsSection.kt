package com.zudon.app.presentation.screens.session_complete

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.zudon.app.domain.model.BarPathAnalysis
import com.zudon.app.domain.model.LiftStyle
import com.zudon.app.domain.model.PendingClip
import com.zudon.app.domain.model.SetLog
import com.zudon.app.domain.model.VideoAnalysisSummary
import com.zudon.app.domain.model.WorkResult
import com.zudon.app.domain.util.ConfidenceLevel
import com.zudon.app.domain.util.MetricDisplay
import com.zudon.app.domain.util.MetricKind
import com.zudon.app.domain.util.metricDisplay
import com.zudon.app.domain.util.powerDisplay
import com.zudon.app.domain.util.powerOf
import com.zudon.app.presentation.components.BoxInk
import com.zudon.app.presentation.components.SetChip
import com.zudon.app.presentation.components.AnalysisThumbnail
import com.zudon.app.presentation.components.ConfirmDialog
import com.zudon.app.presentation.components.ExercisePicture
import com.zudon.app.presentation.components.LiftRow
import com.zudon.app.presentation.components.ScreenPreviews
import com.zudon.app.presentation.components.LocalNumberPad
import com.zudon.app.presentation.components.NumberCell
import com.zudon.app.presentation.components.PadSteps
import com.zudon.app.presentation.components.keepInView
import com.zudon.app.presentation.screens.barpath.SIDEWAYS_WIDTH
import com.zudon.app.presentation.screens.workout.cellText
import com.zudon.app.domain.util.PadCellKind
import com.zudon.app.domain.util.SetNumber
import com.zudon.app.domain.util.leftCellText
import com.zudon.app.domain.util.setNumbers
import com.zudon.app.domain.util.steppedKg
import com.zudon.app.domain.util.steppedReps
import com.zudon.app.presentation.components.SetStyleChip
import com.zudon.app.presentation.components.SetWorkLabel
import com.zudon.app.presentation.components.StepperRow
import com.zudon.app.presentation.components.cutBox
import com.zudon.app.presentation.components.isBigText
import com.zudon.app.presentation.components.toNumberOrNull
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType
import com.zudon.app.util.PowerFormatter
import com.zudon.app.domain.util.videosText
import com.zudon.app.presentation.screens.workout.rowLabel
import com.zudon.app.util.WeightFormatter

private fun Double.fmtKg(): String = WeightFormatter.format(this).replace(" kg", "")

/** The number of a set; a tap marks the set as taken to failure. */
private val NumberWidth = 40.dp

/** One exercise: a closed row, a tap opens its sets. Every set can be edited in place. */
@Composable
internal fun ExerciseResultCard(
    row: ExerciseRow,
    isOpen: Boolean,
    onToggle: () -> Unit,
    barPathBySetId: Map<Long, BarPathAnalysis> = emptyMap(),
    analysesBySetId: Map<Long, VideoAnalysisSummary> = emptyMap(),
    clipsBySetId: Map<Long, PendingClip> = emptyMap(),
    onOpenClip: (PendingClip) -> Unit = {},
    onOpenAnalysis: (Long) -> Unit = {},
    onCompareAnalysis: (Long) -> Unit = {},
    onEditSet: (setLogId: Long, weightKg: Double, reps: Int, isFailure: Boolean) -> Unit,
    /** What stands in the cells and isn't saved yet; null = nothing. */
    onTypeSet: (setLogId: Long, typed: TypedSet?) -> Unit = { _, _ -> },
    onDeleteSet: (setLogId: Long) -> Unit,
    workFor: (SetLog) -> WorkResult? = { null },
    styles: List<LiftStyle> = emptyList(),
    onSetStyle: (setLogId: Long, styleId: Long?) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val stepKg = if (row.name.contains("Dumbbell", true) || row.name.contains("Kettlebell", true)) 2.0 else 2.5
    val focusManager = LocalFocusManager.current

    Column(modifier.fillMaxWidth()) {
        LiftRow(
            seed = "result ${row.logId}", title = row.name,
            detail = "${row.totalSets} ${if (row.totalSets == 1) "set" else "sets"}, best ${WeightFormatter.format(row.bestWeightKg)} × ${row.bestReps}\n" +
                "Estimated 1RM ${WeightFormatter.formatOneRm(row.estOneRmKg)}",
            // Leaving the cell first saves what is typed in it.
            onClick = { focusManager.clearFocus(); onToggle() },
            arrow = if (isOpen) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
            onClickLabel = if (isOpen) "Hide the sets" else "Show the sets", detailLines = 4
        ) { ExercisePicture(row.art, it, dark = true) }

        if (isOpen) {
            Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp)) {
                Text("Set",  style = ZudonType.Small, color = LocalManga.current.muted, modifier = Modifier.width(NumberWidth + 8.dp), textAlign = TextAlign.Center)
                Text("kg",   style = ZudonType.Small, color = LocalManga.current.muted, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                Text("Reps", style = ZudonType.Small, color = LocalManga.current.muted, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            }
            val numbers = setNumbers(row.sets.map { it.setType })
            row.sets.forEachIndexed { index, set ->
                EditableResultSetRow(
                    set = set, number = numbers[index],
                    stepKg = stepKg,
                    barPathAnalysis = barPathBySetId[set.id],
                    analysis = analysesBySetId[set.id],
                    clip = clipsBySetId[set.id], onOpenClip = onOpenClip,
                    onOpenAnalysis = onOpenAnalysis, onCompareAnalysis = onCompareAnalysis,
                    onEdit = { kg, reps, fail -> onEditSet(set.id, kg, reps, fail) },
                    onType = { onTypeSet(set.id, it) },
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditableResultSetRow(
    set: SetLog,
    number: SetNumber,
    stepKg: Double,
    barPathAnalysis: BarPathAnalysis? = null,
    analysis: VideoAnalysisSummary? = null,
    clip: PendingClip? = null,
    onOpenClip: (PendingClip) -> Unit = {},
    onOpenAnalysis: (Long) -> Unit = {},
    onCompareAnalysis: (Long) -> Unit = {},
    onEdit: (Double, Int, Boolean) -> Unit,
    onType: (TypedSet?) -> Unit = {},
    onDelete: () -> Unit,
    work: WorkResult? = null,
    styles: List<LiftStyle> = emptyList(),
    onSetStyle: (Long?) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val shownKg = cellText()
    val pad = LocalNumberPad.current
    var savedKg by remember(set.id, pad != null) { mutableStateOf(shownKg(set.weightKg)) }
    var savedReps by remember(set.id) { mutableStateOf("${set.reps}") }
    var kgTfv by remember(set.id, pad != null) { mutableStateOf(TextFieldValue(savedKg)) }
    var repsTfv by remember(set.id) { mutableStateOf(TextFieldValue(savedReps)) }
    var editFail by remember(set.id) { mutableStateOf(set.isFailure) }
    var focusedCell by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showBarPathDetail by remember(set.id) { mutableStateOf(false) }
    val kgFocus = remember { FocusRequester() }
    val repsFocus = remember { FocusRequester() }
    val focusMgr = LocalFocusManager.current

    // Saved a moment ago, for example while the phone was turned: a cell nobody typed in shows it.
    LaunchedEffect(set.weightKg, set.reps) {
        val kg = shownKg(set.weightKg)
        if (kgTfv.text == savedKg && kg != savedKg) kgTfv = TextFieldValue(kg)
        if (repsTfv.text == savedReps && "${set.reps}" != savedReps) repsTfv = TextFieldValue("${set.reps}")
        savedKg = kg
        savedReps = "${set.reps}"
    }

    // The cell can round the kg: a kg that only looks the same as the saved one isn't a new kg.
    fun typedKg(): Double = if (kgTfv.text == shownKg(set.weightKg)) set.weightKg else kgTfv.text.toNumberOrNull() ?: set.weightKg
    fun typedReps(): Int = repsTfv.text.toIntOrNull() ?: set.reps
    fun typedSet(): TypedSet? = TypedSet(typedKg(), typedReps(), editFail).takeIf { it.weightKg != set.weightKg || it.reps != set.reps }

    fun save() {
        val typed = typedSet() ?: return
        onEdit(typed.weightKg, typed.reps, typed.isFailure)
    }

    // The exercise closes while a cell still has the cursor.
    val latestSave by rememberUpdatedState(::save)
    val isTyping by rememberUpdatedState(focusedCell != null)
    DisposableEffect(Unit) { onDispose { if (isTyping) latestSave() } }

    /** Leaving a cell saves it, so closing the exercise never loses what was typed. */
    fun onCellFocus(cell: String, isFocused: Boolean) {
        if (isFocused) focusedCell = cell else if (focusedCell == cell) {
            focusedCell = null
            save()
            if (pad != null) {
                kgTfv = TextFieldValue(leftCellText(kgTfv.text, countsAs = shownKg(set.weightKg)))
                repsTfv = TextFieldValue(leftCellText(repsTfv.text, countsAs = "${set.reps}"))
            }
        }
    }

    fun stepKg(direction: Int): Boolean {
        val before = typedKg()
        val kg = steppedKg(before, direction, stepKg)
        kgTfv = TextFieldValue(shownKg(kg))
        return kg != before
    }
    fun stepReps(direction: Int): Boolean {
        val before = typedReps()
        repsTfv = TextFieldValue("${steppedReps(before, direction)}")
        return typedReps() != before
    }
    /** Holding − or + is saved once, when the finger leaves the key. */
    fun padSteps(label: String, step: (Int) -> Boolean) =
        PadSteps(label, onStep = { direction -> step(direction).also { onType(typedSet()) } }, onDone = { onEdit(typedKg(), typedReps(), editFail) })

    if (showDeleteConfirm) {
        ConfirmDialog(
            title = "Delete ${number.inText}?",
            message = "${set.weightKg.fmtKg()} kg × ${set.reps} will be removed and totals recalculated." +
                videosText(listOfNotNull(analysis, clip).size, listOfNotNull(clip).size)?.let { " Also $it." }.orEmpty(),
            onConfirm = onDelete,
            onDismiss = { showDeleteConfirm = false }
        )
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().keepInView(pad, isTyping = focusedCell != null)
                .cutBox("set ${set.id}", LocalManga.current.panel, LocalManga.current.ink, 2.dp, ink = BoxInk.CLEAN)
                .pointerInput(Unit) { detectTapGestures(onLongPress = { showDeleteConfirm = true }) }
                .padding(start = 8.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(width = NumberWidth, height = 48.dp).clickable(onClickLabel = if (editFail) "Not to failure" else "To failure") {
                    val f = !editFail; editFail = f
                    onEdit(typedKg(), typedReps(), f)
                },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    rowLabel(number, set.setType, editFail), style = ZudonType.Heading,
                    color = if (editFail) LocalManga.current.redText else LocalManga.current.ink
                )
            }
            NumberCell(
                PadCellKind.KG, seed = "set ${set.id} kg", name = number.name,
                value = kgTfv, onValueChange = { kgTfv = it; onType(typedSet()) },
                onLast = { repsFocus.requestFocus() }, steps = padSteps(stepKg.fmtKg(), ::stepKg),
                focusRequester = kgFocus,
                onFocusChanged = { onCellFocus("kg", it) },
                modifier = Modifier.weight(1f)
            )
            NumberCell(
                PadCellKind.REPS, seed = "set ${set.id} reps", name = number.name,
                value = repsTfv, onValueChange = { repsTfv = it; onType(typedSet()) },
                onLast = { focusMgr.clearFocus() }, steps = padSteps("1", ::stepReps),
                focusRequester = repsFocus,
                onFocusChanged = { onCellFocus("reps", it) },
                modifier = Modifier.weight(1f)
            )
            if (barPathAnalysis != null) {
                IconButton(onClick = { showBarPathDetail = !showBarPathDetail }) {
                    Icon(Icons.Filled.Speed, contentDescription = "Bar speed", tint = LocalManga.current.ink, modifier = Modifier.size(20.dp))
                }
            }
            analysis?.let {
                AnalysisThumbnail(it.thumbnailPath, it.isPr, onClick = { onOpenAnalysis(it.id) }, onLongClick = { onCompareAnalysis(it.id) }, modifier = Modifier.padding(start = 6.dp))
            }
        }

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            FlowRow(
                Modifier.weight(1f).padding(start = NumberWidth, top = 3.dp, bottom = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SetStyleChip(set.styleId, styles, seed = "set ${set.id} style", onSelect = onSetStyle)
                if (clip != null) SetChip("▶ Analyse", isSet = true, seed = "set ${set.id} clip", onClick = { focusMgr.clearFocus(); onOpenClip(clip) })
            }
            val numbers = @Composable {
                powerOf(analysis, set.weightKg)?.let {
                    Text(PowerFormatter.format(it.watts, it.estimated), style = ZudonType.Small, color = LocalManga.current.ink, maxLines = 1)
                }
                work?.let { SetWorkLabel(it) }
            }
            if (isBigText()) Column(horizontalAlignment = Alignment.End) { numbers() }
            else Row(verticalAlignment = Alignment.CenterVertically) { numbers() }
        }

        if (pad == null) when (focusedCell) {
            "kg" -> StepperRow(stepLabel = stepKg.fmtKg(), onStep = { direction ->
                val kg = (typedKg() + direction * stepKg).coerceAtLeast(0.0)
                kgTfv = TextFieldValue(kg.fmtKg())
                onEdit(kg, typedReps(), editFail)
            })
            "reps" -> StepperRow(stepLabel = "1", onStep = { direction ->
                val reps = (typedReps() + direction).coerceAtLeast(1)
                repsTfv = TextFieldValue("$reps")
                onEdit(typedKg(), reps, editFail)
            })
        }

        if (showBarPathDetail && barPathAnalysis != null) {
            BarPathDetailBlock(barPathAnalysis, analysis?.confidence, powerDisplay(analysis, set.weightKg))
        }
    }
}

@Composable
private fun BarPathDetailBlock(analysis: BarPathAnalysis, level: ConfidenceLevel?, power: MetricDisplay) {
    // Videos from before the app knew how good they were keep showing their speed, as on their own page.
    fun display(kind: MetricKind) = metricDisplay(kind, level ?: ConfidenceLevel.GREEN)
    val speed = display(MetricKind.VELOCITY)
    val height = display(MetricKind.HEIGHT)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .cutBox("bar speed", LocalManga.current.paper, LocalManga.current.ink, 2.dp, ink = BoxInk.CLEAN)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        if (speed is MetricDisplay.Shown) Text(analysis.velocityZone.label + if (speed.estimated) " est." else "", style = ZudonType.Body.copy(fontWeight = FontWeight.SemiBold), color = LocalManga.current.ink)
        BarPathStatLine("Peak velocity (approx.)", "%.2f m/s".format(analysis.peakVelocityMs), speed)
        BarPathStatLine("Mean velocity", "%.2f m/s".format(analysis.meanConcentricVelocityMs), speed)
        BarPathStatLine("Peak power (approx.)", PowerFormatter.formatBoth(analysis.peakPowerWatts), power)
        BarPathStatLine("Average power", PowerFormatter.formatBoth(analysis.meanPowerWatts), power)
        BarPathStatLine("Range of motion", "%.1f cm".format(analysis.rangeOfMotionCm), height)
        BarPathStatLine(SIDEWAYS_WIDTH, "%.1f cm".format(analysis.barPathDeviationCm), height)
    }
}

@Composable
private fun BarPathStatLine(label: String, value: String, display: MetricDisplay) {
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f)) {
            Text(label, style = ZudonType.Small, color = LocalManga.current.muted)
            if (display is MetricDisplay.Hidden) Text(display.reason, style = ZudonType.Small, color = LocalManga.current.ink)
        }
        val shown = when (display) {
            is MetricDisplay.Hidden -> "—"
            is MetricDisplay.Shown -> value + if (display.estimated) " est." else ""
        }
        Text(shown, style = ZudonType.Small.copy(fontFeatureSettings = "tnum"), color = LocalManga.current.ink)
    }
}

@ScreenPreviews
@Composable
private fun ExerciseResultPreview() = ZudonTheme {
    val sets = listOf(SetLog(1, 1, 102.5, 5), SetLog(2, 12, 0.0, 12, isFailure = true))
    Column(Modifier.background(LocalManga.current.paper).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf(true, false).forEach { isOpen ->
            ExerciseResultCard(
                ExerciseRow("Close-grip bench press with a pause", 102.5, 119.6, totalReps = 17, totalSets = 2, sets = sets, logId = 1, bestReps = 5),
                isOpen, onToggle = {}, onEditSet = { _, _, _, _ -> }, onDeleteSet = {}
            )
        }
    }
}

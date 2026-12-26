package com.saiyanstrong.presentation.screens.workout

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.saiyanstrong.domain.model.LiftStyle
import com.saiyanstrong.domain.model.OpenRow
import com.saiyanstrong.domain.model.PickedStyle
import com.saiyanstrong.domain.model.RowInput
import com.saiyanstrong.domain.model.SetLog
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.model.VideoAnalysisSummary
import com.saiyanstrong.domain.model.WorkResult
import com.saiyanstrong.domain.usecase.SuggestNextLoadUseCase
import com.saiyanstrong.domain.util.leftCellText
import com.saiyanstrong.domain.util.powerOf
import com.saiyanstrong.domain.util.steppedKg
import com.saiyanstrong.domain.util.steppedReps
import com.saiyanstrong.util.PowerFormatter
import com.saiyanstrong.presentation.components.AnalysisThumbnail
import com.saiyanstrong.presentation.components.ConfirmDialog
import com.saiyanstrong.presentation.components.LocalNumberPad
import com.saiyanstrong.presentation.components.RpeBottomSheet
import com.saiyanstrong.presentation.components.SetChip
import com.saiyanstrong.presentation.components.SetStyleChip
import com.saiyanstrong.presentation.components.SetTypeChip
import com.saiyanstrong.presentation.components.SetWorkLabel
import com.saiyanstrong.presentation.components.toNumberOrNull
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanType

/** A set that is done: solid ink with a red tick. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CompletedSetRow(
    /** "exercise 3 set 1": the same for a set before and after it is logged, so its box keeps its shape. */
    seed: String,
    set: SetLog,
    setIndex: Int,
    previousSet: SetLog?,
    stepKg: Double,
    rowChips: RowChips,
    onEdit: (Double, Int, Float?, Boolean) -> Unit,
    /** With the kg and reps in the cells. */
    onUntick: (Double, Int) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    onTyping: () -> Unit = {},
    /** New numbers in the cells that aren't saved yet; null = none. */
    onType: (TypedNumbers?) -> Unit = {},
    /** Saves them. */
    onStopTyping: () -> Unit = {},
    analysis: VideoAnalysisSummary? = null,
    onOpenAnalysis: (Long) -> Unit = {},
    /** For its video that isn't analysed yet. */
    onOpenClip: () -> Unit = {},
    onSetType: (SetType) -> Unit = {},
    work: WorkResult? = null,
    styles: List<LiftStyle> = emptyList(),
    onSetStyle: (Long?) -> Unit = {}
) {
    val shownKg = cellText()
    val hasPad = LocalNumberPad.current != null
    val fields = remember(set.id, setIndex, hasPad) { SetFields(shownKg(set.weightKg), "${set.reps}") }
    var showRpeSheet by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showUntickQuestion by remember { mutableStateOf(false) }
    val power = powerOf(analysis, set.weightKg)?.let { PowerFormatter.format(it.watts, it.estimated) }
    val focusManager = LocalFocusManager.current

    // Untouched text is the set's own kg, which can have more digits than the text shows.
    fun currentKg() = fields.kg.text.takeIf { it != shownKg(set.weightKg) }?.toNumberOrNull()?.coerceAtLeast(0.0) ?: set.weightKg
    fun currentReps() = fields.reps.text.toIntOrNull()?.coerceAtLeast(1) ?: set.reps
    fun save(rpe: Float? = set.rpe, isFailure: Boolean = set.isFailure) = onEdit(currentKg(), currentReps(), rpe, isFailure)
    fun reportTyped() = onType(TypedNumbers(currentKg(), currentReps()).takeIf { it.weightKg != set.weightKg || it.reps != set.reps })
    fun stopTyping() {
        if (hasPad) {
            fields.kg = TextFieldValue(leftCellText(fields.kg.text, countsAs = shownKg(set.weightKg)))
            fields.reps = TextFieldValue(leftCellText(fields.reps.text, countsAs = "${set.reps}"))
        }
        onStopTyping()
    }
    // Changed from outside: the reps the video counted.
    LaunchedEffect(set.weightKg, set.reps) {
        if (currentKg() != set.weightKg || currentReps() != set.reps) fields.set(set.weightKg, set.reps)
    }

    if (showRpeSheet) {
        RpeBottomSheet(set.rpe, onSelect = { save(rpe = it); showRpeSheet = false }, onDismiss = { showRpeSheet = false })
    }
    if (showUntickQuestion) ConfirmDialog(
        title = "Untick this set?", message = "Its video stays with it and is there again when you tick it.", confirmLabel = "Untick",
        onConfirm = { onUntick(currentKg(), currentReps()) }, onDismiss = { showUntickQuestion = false }
    )
    val delete = deleteAsking(set.clip != null, "Set ${set.setNumber}", onDelete)
    SwipeToDeleteRow(delete, modifier) {
        SetRowBox(
            seed, fields, isLogged = true, previousSet = previousSet, stepKg = stepKg, rowChips = rowChips,
            summary = rowSummary(set.rpe, set.setType, set.isFailure, handPickedStyle(styles, set.styleId, set.reps), set.analysisId != null, power, set.clip != null),
            onKg = { fields.kg = it; reportTyped() }, onReps = { fields.reps = it; reportTyped() },
            onRpe = { showRpeSheet = true }, name = "Set ${set.setNumber}",
            onCopy = { fields.set(it.weightKg, it.reps); save() },
            onStep = { kg, reps ->
                fields.set(if (kg == 0) currentKg() else steppedKg(currentKg(), kg, stepKg), if (reps == 0) currentReps() else steppedReps(currentReps(), reps))
                save()
            },
            onDone = { save(); focusManager.clearFocus() },
            onTick = { if (set.analysisId != null || set.clip != null) showUntickQuestion = true else onUntick(currentKg(), currentReps()) },
            onFocus = { hasFocus -> if (hasFocus) onTyping() else stopTyping() },
            number = {
                SetNumberCell(
                    set.setNumber, set.setType, set.isFailure, isLogged = true, isMenuOpen = showMenu, onMenu = { showMenu = it },
                    onSetType = onSetType, onToggleFailure = { save(isFailure = !set.isFailure) }, onDelete = delete
                )
            },
            end = { work?.let { SetWorkLabel(it) } }
        ) {
            RpeChip(set.rpe, seed) { showRpeSheet = true }
            if (set.setType != SetType.WORK) SetTypeChip(set.setType, seed = "$seed type", onClick = { showMenu = true })
            SetStyleChip(set.styleId, styles, seed = "$seed style", onSelect = onSetStyle)
            if (set.clip != null) SetChip("▶ Analyse", isSet = true, seed = "$seed clip", onClick = onOpenClip)
            VideoThumbnail(analysis, onOpenAnalysis)
            power?.let { ChipText(it, LocalManga.current.ink) }
        }
    }
}

/** A row that isn't ticked yet. What is typed goes to [inputs] with every key. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PendingSetRow(
    seed: String,
    id: RowId,
    inputs: RowInputs,
    setNumber: Int,
    row: OpenRow,
    previousSet: SetLog?,
    /** What the row has by itself; a cell the user hasn't touched follows it. null = the kg cell starts empty. */
    startKg: Double?,
    startReps: Int,
    stepKg: Double,
    rowChips: RowChips,
    onLogSet: (Double, Int, Float?, Boolean) -> Unit,
    onSetType: (SetType) -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    onTyping: () -> Unit = {},
    onStopTyping: () -> Unit = {},
    /** What the plan says for this set. */
    targetLabel: String? = null,
    styles: List<LiftStyle> = emptyList(),
    /** Picked by hand for this set or this exercise; null = the style goes with the reps. */
    pickedStyle: PickedStyle? = null,
    onSetStyle: (Long?) -> Unit = {},
    analysis: VideoAnalysisSummary? = null,
    onOpenAnalysis: (Long) -> Unit = {},
    /** True = the cursor goes to the kg cell. */
    asksForKg: Boolean = false,
    onAskedForKg: () -> Unit = {}
) {
    val saved = remember { inputs[id] }
    val shownKg = cellText()
    val hasPad = LocalNumberPad.current != null
    var autoKg by remember { mutableStateOf(startKg?.let(shownKg).orEmpty()) }
    var autoReps by remember { mutableStateOf("$startReps") }
    val fields = remember { SetFields(saved?.kg ?: autoKg, saved?.reps ?: autoReps) }
    var rpe by remember { mutableStateOf(saved?.rpe) }
    var isFailure by remember { mutableStateOf(saved?.isFailure == true) }
    var showRpeSheet by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val tip = remember(previousSet, stepKg) { previousSet?.let { SuggestNextLoadUseCase().execute(it, stepKg) }?.label() }
    val reps = fields.reps.text.toIntOrNull() ?: startReps
    val styleId = if (pickedStyle != null) pickedStyle.id else LiftStyle.forReps(styles, reps)?.id

    /** An untouched cell means exactly the start weight, which can have more digits than the text shows. */
    fun input() = RowInput(
        kg = fields.kg.text.takeIf { it != autoKg }, reps = fields.reps.text.takeIf { it != autoReps }, rpe = rpe, isFailure = isFailure
    )
    fun save() {
        inputs[id] = input()
    }

    LaunchedEffect(startKg, startReps, hasPad) {
        val kg = startKg?.let(shownKg).orEmpty()
        if (fields.kg.text == autoKg && kg != autoKg) fields.kg = TextFieldValue(kg)
        if (fields.reps.text == autoReps && "$startReps" != autoReps) fields.reps = TextFieldValue("$startReps")
        autoKg = kg
        autoReps = "$startReps"
    }

    fun stopTyping() {
        // Not after a tick: then nothing is typed here any more.
        if (hasPad && inputs[id] != null) {
            fields.kg = TextFieldValue(leftCellText(fields.kg.text, countsAs = autoKg))
            fields.reps = TextFieldValue(leftCellText(fields.reps.text, countsAs = autoReps))
            save()
        }
        onStopTyping()
    }

    fun logSet() {
        val values = rowValues(RowStart(startKg, startReps), input())
        // No weight typed and none to start from: ask for it instead of logging a guess.
        val kg = values.kg ?: return fields.kgFocus.requestFocus()
        onLogSet(kg, values.reps, rpe, isFailure)
        focusManager.clearFocus()
    }

    LaunchedEffect(asksForKg) {
        if (asksForKg) {
            fields.kgFocus.requestFocus()
            onAskedForKg()
        }
    }

    if (showRpeSheet) {
        RpeBottomSheet(rpe, onSelect = { rpe = it; save(); showRpeSheet = false }, onDismiss = { showRpeSheet = false })
    }
    val remove = deleteAsking(row.clip != null, "Set $setNumber", onRemove)
    SwipeToDeleteRow(remove, modifier) {
        SetRowBox(
            seed, fields, isLogged = false, previousSet = previousSet, stepKg = stepKg, rowChips = rowChips,
            summary = rowSummary(rpe, row.setType, isFailure, handPickedStyle(styles, styleId, reps), row.analysisId != null, hasClip = row.clip != null),
            onKg = { val isNew = it.text != fields.kg.text; fields.kg = it; if (isNew) save() },
            onReps = { val isNew = it.text != fields.reps.text; fields.reps = it; if (isNew) save() },
            onRpe = { showRpeSheet = true }, name = "Set $setNumber",
            onCopy = { fields.set(it.weightKg, it.reps); save() },
            onStep = { kg, reps ->
                if (kg != 0) {
                    val from = fields.kg.text.takeIf { it != autoKg }?.toNumberOrNull() ?: startKg ?: 0.0
                    fields.kg = TextFieldValue(steppedKg(from, kg, stepKg).kgText())
                }
                if (reps != 0) fields.reps = TextFieldValue("${steppedReps(fields.reps.text.toIntOrNull() ?: startReps, reps)}")
                save()
            },
            onDone = ::logSet, onTick = ::logSet,
            onFocus = { hasFocus -> if (hasFocus) onTyping() else stopTyping() },
            number = {
                SetNumberCell(
                    setNumber, row.setType, isFailure, isLogged = false, isMenuOpen = showMenu, onMenu = { showMenu = it },
                    onSetType = onSetType, onToggleFailure = { isFailure = !isFailure; save() }, onDelete = remove
                )
            }
        ) {
            RpeChip(rpe, seed) { showRpeSheet = true }
            if (row.setType != SetType.WORK) SetTypeChip(row.setType, seed = "$seed type", onClick = { showMenu = true })
            SetStyleChip(styleId, styles, seed = "$seed style", onSelect = onSetStyle)
            tip?.let { ChipText(it, LocalManga.current.ink) }
            targetLabel?.let { ChipText(it, LocalManga.current.muted) }
            // Its result belongs to a set, so it's analysed once the row is ticked.
            if (row.clip != null) ChipText("Video to analyse: tick the set first", LocalManga.current.ink)
            VideoThumbnail(analysis, onOpenAnalysis)
        }
    }
}

/** [onDelete], but with a video that isn't analysed yet it asks first. */
@Composable
private fun deleteAsking(hasClip: Boolean, name: String, onDelete: () -> Unit): () -> Unit {
    var asks by remember { mutableStateOf(false) }
    if (asks) ConfirmDialog(
        title = "$name: delete it?", message = "Its video isn't analysed yet. It goes with the set.", confirmLabel = "Delete", dismissLabel = "Keep it",
        onConfirm = onDelete, onDismiss = { asks = false }
    )
    return if (hasClip) ({ asks = true }) else onDelete
}

/** Text between the chips, on the same height. */
@Composable
private fun ChipText(text: String, color: Color) = Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) {
    Text(text, style = SaiyanType.Small, color = color)
}

@Composable
private fun VideoThumbnail(analysis: VideoAnalysisSummary?, onOpen: (Long) -> Unit) {
    if (analysis != null) Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
        AnalysisThumbnail(analysis.thumbnailPath, analysis.isPr, onClick = { onOpen(analysis.id) })
    }
}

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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.saiyanstrong.domain.model.LiftStyle
import com.saiyanstrong.domain.model.RowInput
import com.saiyanstrong.domain.model.SetLog
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.model.VideoAnalysisSummary
import com.saiyanstrong.domain.model.WorkResult
import com.saiyanstrong.presentation.components.AnalysisThumbnail
import com.saiyanstrong.presentation.components.RpeBottomSheet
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
    onEdit: (Double, Int, Float?, Boolean) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    onTyping: () -> Unit = {},
    analysis: VideoAnalysisSummary? = null,
    onOpenAnalysis: (Long) -> Unit = {},
    onSetType: (SetType) -> Unit = {},
    work: WorkResult? = null,
    styles: List<LiftStyle> = emptyList(),
    onSetStyle: (Long?) -> Unit = {}
) {
    val fields = remember(set.id, setIndex) { SetFields(set.weightKg.fmtKg(), "${set.reps}") }
    var showRpeSheet by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

    // Untouched text is the set's own kg, which can have more digits than the text shows.
    fun currentKg() = fields.kg.text.takeIf { it != set.weightKg.fmtKg() }?.toNumberOrNull()?.coerceAtLeast(0.0) ?: set.weightKg
    fun currentReps() = fields.reps.text.toIntOrNull()?.coerceAtLeast(1) ?: set.reps
    fun save(rpe: Float? = set.rpe, isFailure: Boolean = set.isFailure) = onEdit(currentKg(), currentReps(), rpe, isFailure)
    fun saveIfChanged() {
        if (currentKg() != set.weightKg || currentReps() != set.reps) save()
    }
    // Changed from outside: the reps the video counted.
    LaunchedEffect(set.weightKg, set.reps) {
        if (currentKg() != set.weightKg || currentReps() != set.reps) fields.set(set.weightKg, set.reps)
    }

    if (showRpeSheet) {
        RpeBottomSheet(set.rpe, onSelect = { save(rpe = it); showRpeSheet = false }, onDismiss = { showRpeSheet = false })
    }
    SwipeToDeleteRow(onDelete, modifier) {
        SetRowBox(
            seed, fields, isLogged = true, previousSet = previousSet, stepKg = stepKg,
            onKg = { fields.kg = it }, onReps = { fields.reps = it },
            onCopy = { fields.set(it.weightKg, it.reps); save() },
            onStep = { kg, reps ->
                fields.set((currentKg() + kg * stepKg).coerceAtLeast(0.0), (currentReps() + reps).coerceAtLeast(1))
                save()
            },
            onDone = { save(); focusManager.clearFocus() }, onTick = null,
            onFocus = { hasFocus -> if (hasFocus) onTyping() else saveIfChanged() },
            number = {
                SetNumberCell(
                    set.setNumber, set.setType, set.isFailure, isLogged = true, isMenuOpen = showMenu, onMenu = { showMenu = it },
                    onSetType = onSetType, onToggleFailure = { save(isFailure = !set.isFailure) }, onDelete = onDelete
                )
            },
            end = { work?.let { SetWorkLabel(it) } }
        ) {
            RpeChip(set.rpe, seed) { showRpeSheet = true }
            if (set.setType != SetType.WORK) SetTypeChip(set.setType, seed = "$seed type", onClick = { showMenu = true })
            SetStyleChip(set.styleId, styles, seed = "$seed style", onSelect = onSetStyle)
            analysis?.let {
                Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
                    AnalysisThumbnail(it.thumbnailPath, it.isPr, onClick = { onOpenAnalysis(it.id) })
                }
            }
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
    previousSet: SetLog?,
    /** null = the cell starts empty. */
    initialWeightKg: Double?,
    /** From a template; when it changes, a weight the user hasn't touched follows it. */
    plannedWeightKg: Double?,
    initialReps: Int,
    stepKg: Double,
    onLogSet: (Double, Int, Float?, Boolean, SetType) -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    initialSetType: SetType = SetType.WORK,
    targetLabel: String? = null,
    onTyping: () -> Unit = {}
) {
    val saved = remember { inputs[id] }
    val startReps = remember { "$initialReps" }
    /** The kg the row has by itself. */
    var autoKg by remember { mutableStateOf(initialWeightKg?.fmtKg().orEmpty()) }
    val fields = remember { SetFields(saved?.kg ?: autoKg, saved?.reps ?: startReps) }
    var rpe by remember { mutableStateOf(saved?.rpe) }
    var isFailure by remember { mutableStateOf(saved?.isFailure == true) }
    var setType by remember { mutableStateOf(saved?.setType ?: initialSetType) }
    var showRpeSheet by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

    fun save() {
        inputs[id] = RowInput(
            kg = fields.kg.text.takeIf { it != autoKg }, reps = fields.reps.text.takeIf { it != startReps },
            rpe = rpe, isFailure = isFailure, setType = setType.takeIf { it != initialSetType }
        )
    }

    LaunchedEffect(plannedWeightKg) {
        val text = plannedWeightKg?.fmtKg() ?: return@LaunchedEffect
        if (fields.kg.text == autoKg) fields.kg = TextFieldValue(text)
        autoKg = text
    }

    fun logSet() {
        // No weight typed and none planned: ask for it instead of logging a guess.
        val kg = fields.kg.text.toNumberOrNull() ?: plannedWeightKg ?: initialWeightKg ?: return fields.kgFocus.requestFocus()
        val reps = (fields.reps.text.toIntOrNull() ?: initialReps).coerceAtLeast(1)
        onLogSet(kg.coerceAtLeast(0.0), reps, rpe, isFailure, setType)
        // The next empty row takes this one's place, with its kg and reps only.
        rpe = null
        isFailure = false
        setType = initialSetType
        focusManager.clearFocus()
    }

    if (showRpeSheet) {
        RpeBottomSheet(rpe, onSelect = { rpe = it; save(); showRpeSheet = false }, onDismiss = { showRpeSheet = false })
    }
    SwipeToDeleteRow(onRemove, modifier) {
        SetRowBox(
            seed, fields, isLogged = false, previousSet = previousSet, stepKg = stepKg,
            onKg = { val isNew = it.text != fields.kg.text; fields.kg = it; if (isNew) save() },
            onReps = { val isNew = it.text != fields.reps.text; fields.reps = it; if (isNew) save() },
            onCopy = { fields.set(it.weightKg, it.reps); save() },
            onStep = { kg, reps ->
                if (kg != 0) {
                    val from = fields.kg.text.toNumberOrNull() ?: plannedWeightKg ?: initialWeightKg ?: 0.0
                    fields.kg = TextFieldValue((from + kg * stepKg).coerceAtLeast(0.0).fmtKg())
                }
                if (reps != 0) fields.reps = TextFieldValue("${((fields.reps.text.toIntOrNull() ?: initialReps) + reps).coerceAtLeast(1)}")
                save()
            },
            onDone = ::logSet, onTick = ::logSet,
            onFocus = { hasFocus -> if (hasFocus) onTyping() },
            number = {
                SetNumberCell(
                    setNumber, setType, isFailure, isLogged = false, isMenuOpen = showMenu, onMenu = { showMenu = it },
                    onSetType = { setType = it; save() }, onToggleFailure = { isFailure = !isFailure; save() }, onDelete = onRemove
                )
            }
        ) {
            RpeChip(rpe, seed) { showRpeSheet = true }
            if (setType != SetType.WORK) SetTypeChip(setType, seed = "$seed type", onClick = { showMenu = true })
            targetLabel?.let {
                Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) {
                    Text(it, style = SaiyanType.Small, color = LocalManga.current.muted)
                }
            }
        }
    }
}

package com.saiyanstrong.presentation.screens.workout

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saiyanstrong.domain.model.LiftStyle
import com.saiyanstrong.domain.model.RowInput
import com.saiyanstrong.domain.model.SetLog
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.model.VideoAnalysisSummary
import com.saiyanstrong.domain.model.WorkResult
import com.saiyanstrong.domain.usecase.SuggestNextLoadUseCase
import com.saiyanstrong.presentation.components.AnalysisThumbnail
import com.saiyanstrong.presentation.components.FitText
import com.saiyanstrong.presentation.components.MangaMenu
import com.saiyanstrong.presentation.components.MenuEntry
import com.saiyanstrong.presentation.components.RpeBottomSheet
import com.saiyanstrong.presentation.components.SetCell
import com.saiyanstrong.presentation.components.SetChip
import com.saiyanstrong.presentation.components.SetStyleChip
import com.saiyanstrong.presentation.components.SetTypeChip
import com.saiyanstrong.presentation.components.SetWorkLabel
import com.saiyanstrong.presentation.components.StepperRow
import com.saiyanstrong.presentation.components.cutBox
import com.saiyanstrong.presentation.components.isBigText
import com.saiyanstrong.presentation.components.toNumberOrNull
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.OnInk
import com.saiyanstrong.presentation.theme.SaiyanType

/** The widths the column titles share with the rows. */
internal val SetNumberWidth = 34.dp
internal val TickWidth = 48.dp
internal const val PREVIOUS_WEIGHT = 1.15f
internal const val KG_WEIGHT = 1f
internal const val REPS_WEIGHT = 0.72f

/** The kg and reps cells of one row. Only the row reads them, so typing redraws nothing else. */
@Stable
private class SetFields(kgText: String, repsText: String) {
    var kg by mutableStateOf(TextFieldValue(kgText))
    var reps by mutableStateOf(TextFieldValue(repsText))
    /** The cell with the cursor. */
    var focused by mutableStateOf<String?>(null)
    val kgFocus = FocusRequester()
    val repsFocus = FocusRequester()

    fun set(weightKg: Double, reps: Int) {
        kg = TextFieldValue(weightKg.fmtKg())
        this.reps = TextFieldValue("$reps")
    }
}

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

/**
 * The box both kinds of rows share: number, last time, kg, reps and tick; [chips] under it, with [end] on the right; − and + while
 * a cell has the cursor. With big text last time gets its own line.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SetRowBox(
    seed: String,
    fields: SetFields,
    isLogged: Boolean,
    previousSet: SetLog?,
    stepKg: Double,
    onKg: (TextFieldValue) -> Unit,
    onReps: (TextFieldValue) -> Unit,
    onCopy: (SetLog) -> Unit,
    /** Steps of kg and of reps, one of them 0. */
    onStep: (kg: Int, reps: Int) -> Unit,
    onDone: () -> Unit,
    onTick: (() -> Unit)?,
    onFocus: (Boolean) -> Unit,
    number: @Composable () -> Unit,
    end: @Composable () -> Unit = {},
    chips: @Composable FlowRowScope.() -> Unit
) {
    val page = LocalManga.current
    val isBig = isBigText()
    val suggestion = remember(previousSet, stepKg) { previousSet?.let { SuggestNextLoadUseCase().execute(it, stepKg) }?.label() }
    fun onCellFocus(cell: String, hasFocus: Boolean) {
        if (hasFocus) fields.focused = cell else if (fields.focused == cell) fields.focused = null
        onFocus(hasFocus)
    }
    Column(
        Modifier.fillMaxWidth().cutBox(seed, if (isLogged) page.ink else page.panel, page.ink).padding(horizontal = 8.dp).padding(top = 8.dp, bottom = 4.dp)
    ) {
        val content = @Composable {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                number()
                if (!isBig) PreviousCell(previousSet, suggestion, Modifier.weight(PREVIOUS_WEIGHT), onCopy)
                SetCell(
                    seed = "$seed kg", value = fields.kg, onValueChange = onKg, hint = "kg",
                    keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next, onImeAction = { fields.repsFocus.requestFocus() },
                    focusRequester = fields.kgFocus, onFocusChanged = { onCellFocus("kg", it) }, modifier = Modifier.weight(KG_WEIGHT)
                )
                SetCell(
                    seed = "$seed reps", value = fields.reps, onValueChange = onReps, hint = "reps",
                    keyboardType = KeyboardType.Number, imeAction = ImeAction.Done, onImeAction = onDone,
                    focusRequester = fields.repsFocus, onFocusChanged = { onCellFocus("reps", it) }, modifier = Modifier.weight(REPS_WEIGHT)
                )
                Tick("$seed tick", onTick)
            }
            if (isBig) PreviousLine(previousSet, suggestion, onCopy)
            Row(verticalAlignment = Alignment.CenterVertically) {
                FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp), content = chips)
                end()
            }
            when (fields.focused) {
                "kg" -> StepperRow(stepKg.fmtKg()) { onStep(it, 0) }
                "reps" -> StepperRow("1") { onStep(0, it) }
            }
        }
        if (isLogged) OnInk(content) else content()
    }
}

/** Red once the set is logged; [onClick] = not logged yet. */
@Composable
private fun Tick(seed: String, onClick: (() -> Unit)?) {
    val colors = LocalManga.current
    Box(
        Modifier.size(TickWidth).cutBox(seed, if (onClick == null) colors.red else colors.panel, colors.ink)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Default.Check, contentDescription = if (onClick == null) "Logged" else "Log set",
            tint = if (onClick == null) colors.onRed else colors.ink, modifier = Modifier.size(28.dp)
        )
    }
}

/** The set number. W = warm-up, D = drop set, F = to failure. Tap it for the set menu: set type, failure on or off, delete. */
@Composable
private fun SetNumberCell(
    setNumber: Int,
    setType: SetType,
    isFailure: Boolean,
    isLogged: Boolean,
    isMenuOpen: Boolean,
    onMenu: (Boolean) -> Unit,
    onSetType: (SetType) -> Unit,
    onToggleFailure: () -> Unit,
    onDelete: () -> Unit
) {
    val label = when {
        isFailure -> "F"
        setType == SetType.WARMUP -> "W"
        setType == SetType.DROP -> "D"
        else -> "$setNumber"
    }
    Box {
        Box(
            Modifier.width(SetNumberWidth).heightIn(min = 48.dp).clickable(onClickLabel = "Set options", role = Role.Button) { onMenu(true) }
                .semantics { contentDescription = "Set $setNumber" },
            contentAlignment = Alignment.Center
        ) { FitText(label, SaiyanType.Number.copy(fontSize = 18.sp), LocalManga.current.ink, centered = true) }
        MangaMenu("set menu", isMenuOpen, onDismiss = { onMenu(false) }) {
            SetType.entries.map { MenuEntry(it.label, isChecked = it == setType) { onSetType(it) } } +
                MenuEntry("To failure", isChecked = isFailure, onClick = onToggleFailure) +
                MenuEntry(if (isLogged) "Delete set" else "Remove set", isDelete = true, onClick = onDelete)
        }
    }
}

private fun SetLog.short() = "${weightKg.fmtKg()} × $reps${if (isFailure) " F" else ""}"

/** Last time's numbers for this set, with a tip for today under them. A tap copies them into the row. */
@Composable
private fun PreviousCell(previousSet: SetLog?, suggestion: String?, modifier: Modifier, onCopy: (SetLog) -> Unit) {
    val colors = LocalManga.current
    Column(modifier.heightIn(min = 48.dp).copyOnTap(previousSet, onCopy), verticalArrangement = Arrangement.Center) {
        FitText(previousSet?.short() ?: "—", SaiyanType.Small, colors.muted)
        suggestion?.let { Text(it, style = SaiyanType.Small, color = colors.ink) }
    }
}

@Composable
private fun PreviousLine(previousSet: SetLog?, suggestion: String?, onCopy: (SetLog) -> Unit) {
    if (previousSet == null) return
    Text(
        "Last: ${previousSet.short()}" + suggestion?.let { ", ${it.replaceFirstChar(Char::lowercase)}" }.orEmpty(),
        style = SaiyanType.Small, color = LocalManga.current.ink,
        modifier = Modifier.fillMaxWidth().copyOnTap(previousSet, onCopy).padding(vertical = 8.dp)
    )
}

private fun Modifier.copyOnTap(previousSet: SetLog?, onCopy: (SetLog) -> Unit) =
    if (previousSet == null) this else clickable(onClickLabel = "Copy", role = Role.Button) { onCopy(previousSet) }

@Composable
private fun RpeChip(rpe: Float?, rowSeed: String, onClick: () -> Unit) =
    SetChip(rpe?.let { "RPE ${it.toDouble().fmtKg()}" } ?: "+ RPE", isSet = rpe != null, seed = "$rowSeed RPE", onClick = onClick)

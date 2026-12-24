package com.saiyanstrong.presentation.screens.workout

import com.saiyanstrong.presentation.components.SetChip
import androidx.compose.ui.graphics.Color
import com.saiyanstrong.presentation.components.cutBox
import com.saiyanstrong.presentation.theme.LocalManga
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.saiyanstrong.domain.model.LiftStyle
import com.saiyanstrong.domain.model.SetLog
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.model.VideoAnalysisSummary
import com.saiyanstrong.domain.model.WorkResult
import com.saiyanstrong.domain.usecase.SuggestNextLoadUseCase
import com.saiyanstrong.presentation.components.AnalysisThumbnail
import com.saiyanstrong.presentation.components.RpeBottomSheet
import com.saiyanstrong.presentation.components.SetCell
import com.saiyanstrong.presentation.components.SetStyleChip
import com.saiyanstrong.presentation.components.SetTypeChip
import com.saiyanstrong.presentation.components.SetWorkLabel
import com.saiyanstrong.presentation.components.StepperRow
import com.saiyanstrong.presentation.theme.Armor
import com.saiyanstrong.presentation.theme.ChipShape
import com.saiyanstrong.presentation.theme.Danger
import com.saiyanstrong.presentation.theme.Hairline
import com.saiyanstrong.presentation.theme.LocalSaiyanAccent
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.TextHigh
import com.saiyanstrong.presentation.theme.TextMuted

// ── Completed set row ─────────────────────────────────────────────────────────

@Composable
internal fun CompletedSetRow(
    /** "exercise 3 set 1": the same for a set before and after it is logged, so its box keeps its shape. */
    seed: String,
    set: SetLog,
    setIndex: Int,
    previousSet: SetLog?,
    stepKg: Double = 2.5,
    onEdit: (Double, Int, Float?, Boolean) -> Unit,
    onDelete: () -> Unit,
    analysis: VideoAnalysisSummary? = null,
    onOpenAnalysis: (Long) -> Unit = {},
    onSetType: (SetType) -> Unit = {},
    work: WorkResult? = null,
    styles: List<LiftStyle> = emptyList(),
    onSetStyle: (Long?) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var kgTfv    by remember(set.id, setIndex) { mutableStateOf(TextFieldValue(set.weightKg.fmtKg())) }
    var repsTfv  by remember(set.id, setIndex) { mutableStateOf(TextFieldValue("${set.reps}")) }
    var editFail by remember(set.id, setIndex) { mutableStateOf(set.isFailure) }
    var editRpe  by remember(set.id, setIndex) { mutableStateOf(set.rpe) }
    var focusedCell by remember { mutableStateOf<String?>(null) }
    var showRpeSheet by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    val kgFocus   = remember { FocusRequester() }
    val repsFocus = remember { FocusRequester() }
    val focusMgr  = LocalFocusManager.current
    val suggestion = remember(previousSet, stepKg) { previousSet?.let { SuggestNextLoadUseCase().execute(it, stepKg) } }

    fun currentKg() = kgTfv.text.toDoubleOrNull() ?: set.weightKg
    fun currentReps() = repsTfv.text.toIntOrNull() ?: set.reps
    fun confirm() {
        onEdit(currentKg(), currentReps(), editRpe, editFail)
        focusMgr.clearFocus()
    }

    if (showRpeSheet) {
        RpeBottomSheet(
            currentRpe = editRpe,
            onSelect = { value -> editRpe = value; onEdit(currentKg(), currentReps(), value, editFail); showRpeSheet = false },
            onDismiss = { showRpeSheet = false }
        )
    }

    val accent = LocalSaiyanAccent.current
    SwipeToDeleteRow(onDelete = onDelete, modifier = modifier) {
        Column(Modifier.fillMaxWidth().background(Armor)) {
            Row(
                modifier = Modifier.fillMaxWidth()
                    .cutBox(seed, accent.copy(alpha = 0.10f), LocalManga.current.ink, 2.dp)
                    .padding(vertical = 6.dp, horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SetNumberCell(
                    setNumber = set.setNumber, setType = set.setType, isFailure = editFail, logged = true,
                    expanded = showMenu, onExpand = { showMenu = it },
                    onSetType = onSetType,
                    onToggleFailure = { val f = !editFail; editFail = f; onEdit(currentKg(), currentReps(), editRpe, f) },
                    onDelete = onDelete
                )
                PreviousCell(previousSet, suggestion?.label(), Modifier.weight(1.2f)) { prev ->
                    kgTfv = TextFieldValue(prev.weightKg.fmtKg()); repsTfv = TextFieldValue("${prev.reps}")
                    onEdit(prev.weightKg, prev.reps, editRpe, editFail)
                }
                SetCell(
                    seed = "$seed kg",
                    value = kgTfv, onValueChange = { kgTfv = it },
                    keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next,
                    onImeAction = { repsFocus.requestFocus() },
                    focusRequester = kgFocus,
                    onFocusChanged = { if (it) focusedCell = "kg" else if (focusedCell == "kg") focusedCell = null },
                    modifier = Modifier.weight(1f)
                )
                SetCell(
                    seed = "$seed reps",
                    value = repsTfv, onValueChange = { repsTfv = it },
                    keyboardType = KeyboardType.Number, imeAction = ImeAction.Done,
                    onImeAction = { confirm() },
                    focusRequester = repsFocus,
                    onFocusChanged = { if (it) focusedCell = "reps" else if (focusedCell == "reps") focusedCell = null },
                    modifier = Modifier.weight(0.8f)
                )
                Box(
                    Modifier.width(44.dp).height(36.dp).cutBox("$seed tick", LocalManga.current.red, LocalManga.current.ink, 2.dp),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Default.Check, contentDescription = "Logged", tint = LocalManga.current.onRed, modifier = Modifier.size(20.dp)) }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                RpeChip(rpe = editRpe, seed = "$seed RPE", onClick = { showRpeSheet = true })
                if (set.setType != SetType.WORK) {
                    SetTypeChip(set.setType, seed = "$seed type", onClick = { showMenu = true }, modifier = Modifier.padding(start = 6.dp))
                }
                Box(Modifier.weight(1f).padding(horizontal = 6.dp, vertical = 3.dp)) {
                    SetStyleChip(set.styleId, styles, seed = "$seed style", onSelect = onSetStyle)
                }
                work?.let { SetWorkLabel(it) }
                analysis?.let {
                    AnalysisThumbnail(it.thumbnailPath, it.isPr, onClick = { onOpenAnalysis(it.id) }, modifier = Modifier.padding(top = 3.dp, end = 4.dp))
                }
            }

            when (focusedCell) {
                "kg" -> StepperRow(stepLabel = stepKg.fmtKg(), onStep = { direction ->
                    val kg = (currentKg() + direction * stepKg).coerceAtLeast(0.0)
                    kgTfv = TextFieldValue(kg.fmtKg())
                    onEdit(kg, currentReps(), editRpe, editFail)
                })
                "reps" -> StepperRow(stepLabel = "1", onStep = { direction ->
                    val reps = (currentReps() + direction).coerceAtLeast(1)
                    repsTfv = TextFieldValue("$reps")
                    onEdit(currentKg(), reps, editRpe, editFail)
                })
            }
        }
    }
}

// ── Pending (not yet logged) set row ──────────────────────────────────────────

@Composable
internal fun PendingSetRow(
    seed: String,
    setNumber: Int,
    previousSet: SetLog?,
    /** null = the cell starts empty. */
    initialWeightKg: Double?,
    /** From a template; when it changes, a weight the user hasn't touched follows it. */
    plannedWeightKg: Double? = null,
    initialReps: Int,
    initialSetType: SetType = SetType.WORK,
    targetLabel: String? = null,
    stepKg: Double = 2.5,
    onLogSet: (Double, Int, Float?, Boolean, SetType) -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    var kgTfv     by remember { mutableStateOf(TextFieldValue(initialWeightKg?.fmtKg().orEmpty())) }
    var repsTfv   by remember { mutableStateOf(TextFieldValue("$initialReps")) }
    var isFailure by remember { mutableStateOf(false) }
    var setType   by remember { mutableStateOf(initialSetType) }
    var rpe       by remember { mutableStateOf<Float?>(null) }
    var focusedCell by remember { mutableStateOf<String?>(null) }
    var showRpeSheet by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    val kgFocus   = remember { FocusRequester() }
    val repsFocus = remember { FocusRequester() }
    val focusMgr  = LocalFocusManager.current
    val suggestion = remember(previousSet, stepKg) { previousSet?.let { SuggestNextLoadUseCase().execute(it, stepKg) } }

    var autoKgText by remember { mutableStateOf(kgTfv.text) }
    LaunchedEffect(plannedWeightKg) {
        val text = plannedWeightKg?.fmtKg() ?: return@LaunchedEffect
        if (kgTfv.text == autoKgText) kgTfv = TextFieldValue(text)
        autoKgText = text
    }

    fun logSet() {
        // No weight typed and none planned: ask for it instead of logging a guess.
        val kg = (kgTfv.text.toDoubleOrNull() ?: plannedWeightKg ?: initialWeightKg ?: return kgFocus.requestFocus()).coerceAtLeast(0.0)
        val r  = (repsTfv.text.toIntOrNull()  ?: initialReps).coerceAtLeast(1)
        onLogSet(kg, r, rpe, isFailure, setType)
        focusMgr.clearFocus()
    }

    if (showRpeSheet) {
        RpeBottomSheet(
            currentRpe = rpe,
            onSelect = { value -> rpe = value; showRpeSheet = false },
            onDismiss = { showRpeSheet = false }
        )
    }

    val accent = LocalSaiyanAccent.current
    SwipeToDeleteRow(onDelete = onRemove, modifier = modifier) {
        Column(Modifier.fillMaxWidth().background(Armor)) {
            Row(
                modifier = Modifier.fillMaxWidth()
                    .cutBox(seed, LocalManga.current.panel, LocalManga.current.ink, 2.dp)
                    .padding(vertical = 6.dp, horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SetNumberCell(
                    setNumber = setNumber, setType = setType, isFailure = isFailure, logged = false,
                    expanded = showMenu, onExpand = { showMenu = it },
                    onSetType = { setType = it },
                    onToggleFailure = { isFailure = !isFailure },
                    onDelete = onRemove
                )
                PreviousCell(previousSet, suggestion?.label(), Modifier.weight(1.2f)) { prev ->
                    kgTfv = TextFieldValue(prev.weightKg.fmtKg()); repsTfv = TextFieldValue("${prev.reps}")
                }
                SetCell(
                    seed = "$seed kg",
                    value = kgTfv, onValueChange = { kgTfv = it },
                    keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next,
                    onImeAction = { repsFocus.requestFocus() },
                    focusRequester = kgFocus,
                    onFocusChanged = { if (it) focusedCell = "kg" else if (focusedCell == "kg") focusedCell = null },
                    modifier = Modifier.weight(1f)
                )
                SetCell(
                    seed = "$seed reps",
                    value = repsTfv, onValueChange = { repsTfv = it },
                    keyboardType = KeyboardType.Number, imeAction = ImeAction.Done,
                    onImeAction = { logSet() },
                    focusRequester = repsFocus,
                    onFocusChanged = { if (it) focusedCell = "reps" else if (focusedCell == "reps") focusedCell = null },
                    modifier = Modifier.weight(0.8f)
                )
                Box(
                    Modifier.width(44.dp).height(36.dp)
                        .cutBox("$seed tick", LocalManga.current.panel, LocalManga.current.ink, 2.dp)
                        .clickable { logSet() },
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Default.Check, contentDescription = "Log set", tint = accent, modifier = Modifier.size(20.dp)) }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                RpeChip(rpe = rpe, seed = "$seed RPE", onClick = { showRpeSheet = true })
                if (setType != SetType.WORK) {
                    SetTypeChip(setType, seed = "$seed type", onClick = { showMenu = true }, modifier = Modifier.padding(start = 6.dp))
                }
                targetLabel?.let {
                    Text(it, style = SaiyanType.Small, color = TextMuted, textAlign = TextAlign.End, modifier = Modifier.weight(1f).padding(horizontal = 8.dp))
                }
            }

            when (focusedCell) {
                "kg" -> StepperRow(stepLabel = stepKg.fmtKg(), onStep = { direction ->
                    val kg = ((kgTfv.text.toDoubleOrNull() ?: plannedWeightKg ?: initialWeightKg ?: 0.0) + direction * stepKg).coerceAtLeast(0.0)
                    kgTfv = TextFieldValue(kg.fmtKg())
                })
                "reps" -> StepperRow(stepLabel = "1", onStep = { direction ->
                    val reps = ((repsTfv.text.toIntOrNull() ?: initialReps) + direction).coerceAtLeast(1)
                    repsTfv = TextFieldValue("$reps")
                })
            }
        }
    }
}

// ── Shared pieces ─────────────────────────────────────────────────────────────

/** Swipe a set left to delete it (the screen shows an Undo bar for logged sets). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SwipeToDeleteRow(onDelete: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) onDelete()
            false // the row leaves the list itself; never stay in the swiped position
        },
        positionalThreshold = { it * 0.35f }
    )
    SwipeToDismissBox(
        state = state,
        modifier = modifier,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(
                Modifier.fillMaxSize().background(LocalManga.current.ink).padding(end = 16.dp),
                contentAlignment = Alignment.CenterEnd
            ) { Icon(Icons.Default.Delete, contentDescription = "Delete", tint = LocalManga.current.onInk) }
        }
    ) { content() }
}

/**
 * The set number. W = warm-up, D = drop set, F = to failure. Tap it for the set menu:
 * set type, failure on/off, delete.
 */
@Composable
private fun SetNumberCell(
    setNumber: Int,
    setType: SetType,
    isFailure: Boolean,
    logged: Boolean,
    expanded: Boolean,
    onExpand: (Boolean) -> Unit,
    onSetType: (SetType) -> Unit,
    onToggleFailure: () -> Unit,
    onDelete: () -> Unit
) {
    val accent = LocalSaiyanAccent.current
    val (label, color) = when {
        isFailure -> "F" to Danger
        setType == SetType.WARMUP -> "W" to TextHigh
        setType == SetType.DROP -> "D" to accent
        else -> "$setNumber" to if (logged) TextHigh else TextMuted
    }
    Box(Modifier.width(32.dp)) {
        Text(
            label,
            style = SaiyanType.Body.copy(fontWeight = FontWeight.Bold),
            color = color,
            modifier = Modifier.clip(ChipShape).clickable { onExpand(true) }.padding(horizontal = 4.dp, vertical = 6.dp)
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { onExpand(false) },
            containerColor = Color.Transparent, shadowElevation = 0.dp,
            modifier = Modifier.cutBox("set menu", LocalManga.current.panel, LocalManga.current.ink)
        ) {
            SetType.entries.forEach { type ->
                DropdownMenuItem(
                    text = { Text(type.label, style = SaiyanType.Body) },
                    trailingIcon = { if (type == setType) Icon(Icons.Default.Check, null, tint = accent) },
                    onClick = { onExpand(false); onSetType(type) }
                )
            }
            HorizontalDivider(color = Hairline)
            DropdownMenuItem(
                text = { Text("To failure", style = SaiyanType.Body) },
                trailingIcon = { if (isFailure) Icon(Icons.Default.Check, null, tint = Danger) },
                onClick = { onExpand(false); onToggleFailure() }
            )
            DropdownMenuItem(
                text = { Text(if (logged) "Delete set" else "Remove set", style = SaiyanType.Body, color = Danger) },
                leadingIcon = { Icon(Icons.Default.Delete, null, tint = Danger) },
                onClick = { onExpand(false); onDelete() }
            )
        }
    }
}

/** Last time's numbers for this set. Tap to copy them into the row. */
@Composable
private fun PreviousCell(previousSet: SetLog?, suggestion: String?, modifier: Modifier, onCopy: (SetLog) -> Unit) {
    val accent = LocalSaiyanAccent.current
    Column(
        modifier
            .clip(ChipShape)
            .then(if (previousSet != null) Modifier.clickable { onCopy(previousSet) } else Modifier)
            .padding(vertical = 2.dp)
    ) {
        Text(
            previousSet?.let { "${it.weightKg.fmtKg()} × ${it.reps}${if (it.isFailure) " F" else ""}" } ?: "—",
            style = SaiyanType.Small, color = TextMuted
        )
        suggestion?.let { Text(it, style = SaiyanType.Small, color = accent) }
    }
}

@Composable
private fun RpeChip(rpe: Float?, seed: String, onClick: () -> Unit) {
    val label = rpe?.let { if (it == it.toInt().toFloat()) "RPE ${it.toInt()}" else "RPE $it" } ?: "+ RPE"
    SetChip(label, isSet = rpe != null, seed = seed, onClick = onClick, modifier = Modifier.padding(start = 4.dp))
}

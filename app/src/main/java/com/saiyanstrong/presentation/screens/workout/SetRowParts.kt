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
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saiyanstrong.domain.model.SetLog
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.usecase.SuggestNextLoadUseCase
import com.saiyanstrong.presentation.components.FitText
import com.saiyanstrong.presentation.components.MangaMenu
import com.saiyanstrong.presentation.components.MenuEntry
import com.saiyanstrong.presentation.components.SetCell
import com.saiyanstrong.presentation.components.SetChip
import com.saiyanstrong.presentation.components.StepperRow
import com.saiyanstrong.presentation.components.cutBox
import com.saiyanstrong.presentation.components.isBigText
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
internal class SetFields(kgText: String, repsText: String) {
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

/**
 * The box both kinds of rows share: number, last time, kg, reps and tick; [chips] under it, with [end] on the right; − and + while
 * a cell has the cursor. With big text last time gets its own line.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SetRowBox(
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
internal fun SetNumberCell(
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
internal fun RpeChip(rpe: Float?, rowSeed: String, onClick: () -> Unit) =
    SetChip(rpe?.let { "RPE ${it.toDouble().fmtKg()}" } ?: "+ RPE", isSet = rpe != null, seed = "$rowSeed RPE", onClick = onClick)

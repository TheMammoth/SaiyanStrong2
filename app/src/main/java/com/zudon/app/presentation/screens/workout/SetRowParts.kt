package com.zudon.app.presentation.screens.workout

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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zudon.app.domain.model.SetLog
import com.zudon.app.domain.model.SetType
import com.zudon.app.domain.util.PadCellKind
import com.zudon.app.presentation.components.BoxInk
import com.zudon.app.presentation.components.FitText
import com.zudon.app.presentation.components.LocalNumberPad
import com.zudon.app.presentation.components.MangaMenu
import com.zudon.app.presentation.components.MenuEntry
import com.zudon.app.presentation.components.NumberCell
import com.zudon.app.presentation.components.PadSteps
import com.zudon.app.presentation.components.SetChip
import com.zudon.app.presentation.components.StepperRow
import com.zudon.app.presentation.components.cutBox
import com.zudon.app.presentation.components.isBigText
import com.zudon.app.presentation.components.isPadBeside
import com.zudon.app.presentation.components.keepInView
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.OnInk
import com.zudon.app.presentation.theme.ZudonType

private val SetNumberWidth = 34.dp
private val TickWidth = 48.dp
private const val PREVIOUS_WEIGHT = 1.15f
private const val KG_WEIGHT = 1f
private const val REPS_WEIGHT = 0.72f

/** The kg as a cell shows it: all of it with the app's own pad, one decimal with the phone's keyboard, as before. */
@Composable
@ReadOnlyComposable
internal fun cellText(): (Double) -> String = if (LocalNumberPad.current != null) Double::kgText else Double::fmtKg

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
        kg = TextFieldValue(weightKg.kgText())
        this.reps = TextFieldValue("$reps")
    }
}

/** Does a row show its chips? [onTap] opens and closes them; null = they always show. */
internal class RowChips(val isOpen: Boolean, val onTap: (() -> Unit)?)

/**
 * The box both kinds of rows share: number, last time, kg, reps and tick. Under it [chips], with [end] on the right, or only [summary]
 * while they are hidden; − and + while a cell has the cursor. With big text last time gets its own line.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SetRowBox(
    seed: String,
    fields: SetFields,
    isLogged: Boolean,
    previousSet: SetLog?,
    stepKg: Double,
    rowChips: RowChips,
    summary: String?,
    onKg: (TextFieldValue) -> Unit,
    onReps: (TextFieldValue) -> Unit,
    onRpe: () -> Unit,
    onCopy: (SetLog) -> Unit,
    /** "Set 3", for TalkBack. */
    name: String,
    /** Steps of kg and of reps, one of them 0. */
    onStep: (kg: Int, reps: Int) -> Unit,
    onDone: () -> Unit,
    onTick: () -> Unit,
    onFocus: (Boolean) -> Unit,
    number: @Composable () -> Unit,
    end: @Composable () -> Unit = {},
    chips: @Composable FlowRowScope.() -> Unit
) {
    val page = LocalManga.current
    val pad = LocalNumberPad.current
    // Next to the pad the row is narrow.
    val isBig = isBigText() || (pad != null && isPadBeside() && pad.isOpen)
    val showsChips = rowChips.isOpen || fields.focused != null
    // The first tap on last time's numbers opens a small row, the next one copies them.
    val onPrevious = if (showsChips) previousSet?.let { { onCopy(it) } } else rowChips.onTap
    val previousLabel = if (showsChips) "Copy" else "Show more"
    fun onCellFocus(cell: String, hasFocus: Boolean) {
        // A cell also says that it has no cursor when it appears.
        if (!hasFocus && fields.focused != cell) return
        fields.focused = if (hasFocus) cell else null
        onFocus(hasFocus)
    }
    val latestOnFocus by rememberUpdatedState(onFocus)
    // The row goes away while a number is typed in it, because its exercise closes.
    val latestFields by rememberUpdatedState(fields)
    DisposableEffect(Unit) { onDispose { if (latestFields.focused != null) latestOnFocus(false) } }
    fun steps(label: String, onStep: (Int) -> Unit) = PadSteps(label, onStep = {
        val before = fields.kg.text to fields.reps.text
        onStep(it)
        before != fields.kg.text to fields.reps.text
    })
    Column(
        Modifier.fillMaxWidth().cutBox(seed, if (isLogged) page.ink else page.panel, page.ink, ink = BoxInk.CLEAN)
            .then(
                if (rowChips.onTap == null) Modifier
                else Modifier.clickable(null, null, onClickLabel = if (rowChips.isOpen) "Show less" else "Show more", onClick = rowChips.onTap)
            )
            .padding(horizontal = 10.dp).padding(top = 7.dp, bottom = if (showsChips) 4.dp else 7.dp)
    ) {
        val content = @Composable {
            Row(
                Modifier.keepInView(pad, isTyping = fields.focused != null),
                horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically
            ) {
                number()
                if (!isBig) PreviousCell(previousSet, Modifier.weight(PREVIOUS_WEIGHT).tap(previousLabel, onPrevious))
                NumberCell(
                    PadCellKind.KG, seed = "$seed kg", value = fields.kg, onValueChange = onKg, hint = "kg", name = name, isOpenRow = !isLogged,
                    onLast = { fields.repsFocus.requestFocus() }, steps = steps(stepKg.fmtKg()) { onStep(it, 0) }, onRpe = onRpe,
                    focusRequester = fields.kgFocus, onFocusChanged = { onCellFocus("kg", it) }, modifier = Modifier.weight(KG_WEIGHT)
                )
                NumberCell(
                    PadCellKind.REPS, seed = "$seed reps", value = fields.reps, onValueChange = onReps, hint = "reps", name = name, isOpenRow = !isLogged,
                    onLast = onDone, steps = steps("1") { onStep(0, it) }, onRpe = onRpe,
                    focusRequester = fields.repsFocus, onFocusChanged = { onCellFocus("reps", it) }, modifier = Modifier.weight(REPS_WEIGHT)
                )
                Tick("$seed tick", isLogged, onTick)
            }
            if (isBig && previousSet != null) PreviousLine(previousSet, Modifier.tap(previousLabel, onPrevious))
            if (showsChips) Row(verticalAlignment = Alignment.CenterVertically) {
                FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp), content = chips)
                end()
            } else if (summary != null) {
                Text(summary, style = ZudonType.Small, color = LocalManga.current.ink, modifier = Modifier.padding(start = 4.dp, top = 2.dp))
            }
            if (pad == null) when (fields.focused) {
                "kg" -> StepperRow(stepKg.fmtKg()) { onStep(it, 0) }
                "reps" -> StepperRow("1") { onStep(0, it) }
            }
        }
        if (isLogged) OnInk(content) else content()
    }
}

/** Red once the set is logged. Then a tap makes it an open row again. */
@Composable
private fun Tick(seed: String, isLogged: Boolean, onClick: () -> Unit) {
    val colors = LocalManga.current
    Box(
        Modifier.size(TickWidth).cutBox(seed, if (isLogged) colors.red else colors.panel, colors.ink, ink = BoxInk.CLEAN)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Default.Check, contentDescription = if (isLogged) "Logged. Tap to undo" else "Log set",
            tint = if (isLogged) colors.onRed else colors.ink, modifier = Modifier.size(28.dp)
        )
    }
}

/** The set number, or a letter: W = warm-up, T = top set, D = drop set, F = to failure. Tap it for the set menu: set type, failure on or off, delete. */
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
    val label = if (isFailure) "F" else setTypeLetter(setType) ?: "$setNumber"
    Box {
        Box(
            Modifier.width(SetNumberWidth).heightIn(min = 48.dp).clickable(onClickLabel = "Set options", role = Role.Button) { onMenu(true) }
                .semantics { contentDescription = "Set $setNumber" },
            contentAlignment = Alignment.Center
        ) { FitText(label, ZudonType.Number.copy(fontSize = 18.sp), LocalManga.current.ink, centered = true) }
        MangaMenu("set menu", isMenuOpen, onDismiss = { onMenu(false) }) {
            SetType.entries.map { MenuEntry(it.label, isChecked = it == setType) { onSetType(it) } } +
                MenuEntry("To failure", isChecked = isFailure, onClick = onToggleFailure) +
                MenuEntry(if (isLogged) "Delete set" else "Remove set", isDelete = true, onClick = onDelete)
        }
    }
}

private fun SetLog.short() = "${weightKg.fmtKg()} × $reps${if (isFailure) " F" else ""}"

/** Last time's numbers for this set, with the RPE under them. */
@Composable
private fun PreviousCell(previousSet: SetLog?, modifier: Modifier) {
    val muted = LocalManga.current.muted
    Column(modifier.heightIn(min = 48.dp), verticalArrangement = Arrangement.Center) {
        FitText(previousSet?.short() ?: "—", ZudonType.Small, muted)
        previousSet?.rpe?.let { FitText(rpeText(it), ZudonType.Small, muted) }
    }
}

@Composable
private fun PreviousLine(previousSet: SetLog, modifier: Modifier) = Text(
    "Last: ${previousSet.short()}" + previousSet.rpe?.let { ", ${rpeText(it)}" }.orEmpty(),
    style = ZudonType.Small, color = LocalManga.current.ink, modifier = Modifier.fillMaxWidth().then(modifier).padding(vertical = 8.dp)
)

private fun Modifier.tap(label: String, onClick: (() -> Unit)?) =
    if (onClick == null) this else clickable(onClickLabel = label, role = Role.Button, onClick = onClick)

@Composable
internal fun RpeChip(rpe: Float?, rowSeed: String, onClick: () -> Unit) =
    SetChip(rpe?.let(::rpeText) ?: "+ RPE", isSet = rpe != null, seed = "$rowSeed RPE", onClick = onClick)

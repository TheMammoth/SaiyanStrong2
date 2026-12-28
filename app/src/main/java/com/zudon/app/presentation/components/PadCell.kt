package com.zudon.app.presentation.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.zudon.app.domain.util.PadCellKind
import com.zudon.app.domain.util.PadKey
import com.zudon.app.domain.util.PadNumber
import com.zudon.app.presentation.theme.LocalManga

/** − and + of the pad for a cell. */
class PadSteps(
    /** "2.5" */
    val label: String,
    /** false = it was at its limit already. */
    val onStep: (direction: Int) -> Boolean,
    /** The finger left the key. */
    val onDone: () -> Unit = {}
)

/** The kg or reps of a set: typed with the app's own pad ([LocalNumberPad]), or as before with the phone's keyboard ([SetCell]). */
@Composable
fun NumberCell(
    kind: PadCellKind,
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    /** Next on kg, Tick or Done on reps. */
    onLast: () -> Unit,
    focusRequester: FocusRequester,
    seed: String,
    steps: PadSteps,
    /** "Set 3", for TalkBack. */
    name: String,
    modifier: Modifier = Modifier,
    onFocusChanged: (Boolean) -> Unit = {},
    /** The row isn't ticked yet. */
    isOpenRow: Boolean = false,
    /** null = these rows have no RPE. */
    onRpe: (() -> Unit)? = null,
    hint: String = ""
) {
    val pad = LocalNumberPad.current
    if (pad == null) SetCell(
        value = value, onValueChange = onValueChange,
        keyboardType = if (kind == PadCellKind.KG) KeyboardType.Decimal else KeyboardType.Number,
        imeAction = if (kind == PadCellKind.KG) ImeAction.Next else ImeAction.Done, onImeAction = onLast,
        focusRequester = focusRequester, seed = seed, onFocusChanged = onFocusChanged, modifier = modifier, hint = hint
    ) else PadCell(
        pad, PadLabels(kind, steps.label, lastKeyOf(kind, isOpenRow), hasRpe = onRpe != null), value, onValueChange, onLast, focusRequester, seed, steps,
        name, onFocusChanged, onRpe ?: {}, hint, modifier
    )
}

/** Selected as a whole: the next digit starts a new number. So is every number that came from somewhere else than the pad. */
internal val TextFieldValue.isWholeSelected: Boolean
    get() = text.isNotEmpty() && !(selection.collapsed && selection.end == text.length)

private fun TextFieldValue.selected() = copy(selection = TextRange(0, text.length))

internal fun PadNumber.toField() = TextFieldValue(text, if (isSelected) TextRange(0, text.length) else TextRange(text.length))

/** Not a text field, so the phone's keyboard never comes. A tap selects the number, a second one goes on at its end. */
@Composable
private fun PadCell(
    pad: PadState, labels: PadLabels, value: TextFieldValue, onValueChange: (TextFieldValue) -> Unit, onLast: () -> Unit,
    focusRequester: FocusRequester, seed: String, steps: PadSteps, name: String, onFocusChanged: (Boolean) -> Unit, onRpe: () -> Unit,
    hint: String, modifier: Modifier
) {
    val colors = LocalManga.current
    val focusManager = LocalFocusManager.current
    var isFocused by remember { mutableStateOf(false) }
    val latestLabels by rememberUpdatedState(labels)
    // Two keys can come before the next frame: the second one has to see what the first one did.
    val current = remember { mutableStateOf(value) }
    SideEffect { current.value = value }
    val latestOnValue by rememberUpdatedState(onValueChange)
    fun change(new: TextFieldValue) {
        current.value = new
        latestOnValue(new)
    }
    val latestOnLast by rememberUpdatedState(onLast)
    val latestSteps by rememberUpdatedState(steps)
    val latestOnFocus by rememberUpdatedState(onFocusChanged)
    val latestOnRpe by rememberUpdatedState(onRpe)
    val cell = remember {
        object : PadTarget {
            override val labels get() = latestLabels
            override var number: PadNumber
                get() = PadNumber(current.value.text, current.value.isWholeSelected)
                set(new) = change(new.toField())
            override fun onStep(direction: Int) = latestSteps.onStep(direction)
            override fun onStepsDone() = latestSteps.onDone()
            override fun onLast() = latestOnLast()
            override fun onRpe() = latestOnRpe()
        }
    }
    DisposableEffect(pad) { onDispose { pad.close(cell) } }

    fun onFocus(hasFocus: Boolean) {
        if (hasFocus == isFocused) return
        isFocused = hasFocus
        if (hasFocus) {
            pad.open(cell)
            change(current.value.selected())
        } else pad.close(cell)
        latestOnFocus(hasFocus)
    }
    fun onTap() {
        if (isFocused) change(current.value.copy(selection = TextRange(current.value.text.length))) else focusRequester.requestFocus()
    }

    val isSelected = isFocused && value.isWholeSelected
    val measurer = rememberTextMeasurer()
    var widthPx by remember { mutableIntStateOf(0) }
    val shown = value.text.ifEmpty { hint }
    val style = remember(shown, widthPx, measurer) { fittingStyle(shown, widthPx, measurer) }
    Box(
        modifier
            .focusRequester(focusRequester)
            .onFocusChanged { onFocus(it.isFocused) }
            .onKeyEvent { pad.onRealKey(it, hide = { focusManager.clearFocus() }) }
            .focusable()
            .pointerInput(Unit) { detectTapGestures { onTap() } }
            .semantics {
                contentDescription = "$name, ${if (labels.kind == PadCellKind.KG) "kg" else "reps"}, ${value.text.ifEmpty { "empty" }}"
                role = Role.Button
                if (isFocused) liveRegion = LiveRegionMode.Polite
                onClick("change") { onTap(); true }
            }
            .cutBox(seed, if (isSelected) colors.ink else colors.panel, if (isFocused) colors.redText else colors.ink, if (isFocused) 3.dp else 2.dp, ink = BoxInk.CLEAN)
            .heightIn(min = 48.dp)
            .padding(horizontal = 7.dp, vertical = 8.dp)
            .onSizeChanged { widthPx = it.width }
            .clipToBounds(),
        contentAlignment = Alignment.Center
    ) {
        // A number that doesn't fit at 14 sp shows its end while it's typed.
        Row(
            Modifier.wrapContentWidth(if (isFocused) Alignment.End else Alignment.Start, unbounded = true).clearAndSetSemantics { },
            verticalAlignment = Alignment.CenterVertically
        ) {
            val color = if (value.text.isEmpty()) colors.muted else if (isSelected) colors.onInk else colors.ink
            Text(shown, style = style, color = color, maxLines = 1, softWrap = false)
            if (isFocused && !isSelected) Box(Modifier.width(2.dp).height(20.dp).background(colors.redText))
        }
    }
}

/** Room under the cells that scrolls into view with them: the Undo bar can stand there. */
private val RoomBelow = 72.dp

/** For the line with the cells: while one of them [isTyping], it scrolls into view when the pad opens, and again with every key. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.keepInView(pad: PadState?, isTyping: Boolean): Modifier {
    val cells = remember { BringIntoViewRequester() }
    if (pad != null && isTyping) KeepInView(pad, cells)
    return bringIntoViewRequester(cells)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun KeepInView(pad: PadState, cells: BringIntoViewRequester) {
    val area = with(LocalDensity.current) { Rect(0f, 0f, 1.dp.toPx(), (48.dp + RoomBelow).toPx()) }
    LaunchedEffect(Unit) {
        // The list gets its new height first.
        repeat(2) { withFrameNanos { } }
        cells.bringIntoView(area)
    }
    LaunchedEffect(pad.presses) { cells.bringIntoView(area) }
}

/** A keyboard that is connected to the phone. Tab goes on by itself. */
private fun PadState.onRealKey(event: KeyEvent, hide: () -> Unit): Boolean {
    if (event.type != KeyEventType.KeyDown) return false
    val isRepeat = event.nativeKeyEvent.repeatCount > 0
    val letter = event.nativeKeyEvent.unicodeChar.toChar()
    when {
        event.key == Key.Enter || event.key == Key.NumPadEnter -> if (!isRepeat) last()
        event.key == Key.Backspace -> press(PadKey.Delete)
        event.key == Key.Delete -> press(PadKey.Empty)
        event.key == Key.Escape -> hide()
        letter in '0'..'9' -> press(PadKey.Digit(letter - '0'))
        letter == '.' || letter == ',' -> press(PadKey.Point)
        letter == '+' || letter == '-' -> {
            step(if (letter == '+') 1 else -1)
            stepsDone()
        }
        else -> return false
    }
    return true
}

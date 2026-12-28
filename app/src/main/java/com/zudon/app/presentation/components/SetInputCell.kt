package com.zudon.app.presentation.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonType

/** The kg or reps of a set: everything is selected on a tap, and the line is red while typing. A long number gets smaller. */
@Composable
fun SetCell(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    keyboardType: KeyboardType,
    imeAction: ImeAction,
    onImeAction: () -> Unit,
    focusRequester: FocusRequester,
    /** Decides the shape of the box, see [cutBox]: the row and "kg" or "reps". */
    seed: String,
    onFocusChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
    /** Shown in grey while the cell is empty. */
    hint: String = ""
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val latestValue by rememberUpdatedState(value)
    val latestOnChange by rememberUpdatedState(onValueChange)
    val latestOnFocusChanged by rememberUpdatedState(onFocusChanged)
    val colors = LocalManga.current
    val measurer = rememberTextMeasurer()
    var widthPx by remember { mutableIntStateOf(0) }
    val shown = value.text.ifEmpty { hint }
    val style = remember(shown, widthPx, measurer) { fittingStyle(shown, widthPx, measurer) }

    // Select all text the moment the field gains focus so first keystroke replaces it
    LaunchedEffect(focused) {
        latestOnFocusChanged(focused)
        if (focused) {
            val v = latestValue
            latestOnChange(v.copy(selection = TextRange(0, v.text.length)))
        }
    }

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .focusRequester(focusRequester)
            .cutBox(seed, colors.panel, if (focused) colors.redText else colors.ink, if (focused) 3.dp else 2.dp, ink = BoxInk.CLEAN)
            .heightIn(min = 48.dp)
            .padding(horizontal = 7.dp, vertical = 8.dp)
            .onSizeChanged { widthPx = it.width },
        textStyle = style.copy(color = colors.ink),
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
        keyboardActions = KeyboardActions(
            onNext = { onImeAction() },
            onDone = { onImeAction() },
            onGo = { onImeAction() }
        ),
        interactionSource = source,
        cursorBrush = SolidColor(colors.redText),
        decorationBox = { field ->
            Box(contentAlignment = Alignment.Center) {
                if (value.text.isEmpty()) Text(hint, style = style, color = colors.muted, maxLines = 1, softWrap = false)
                field()
            }
        }
    )
}

/** 17 sp, or as much smaller as [text] needs to fit in [widthPx], but not under 14 sp. */
internal fun fittingStyle(text: String, widthPx: Int, measurer: TextMeasurer): TextStyle {
    fun styleOf(sizeSp: Int) = ZudonType.MovingNumber.copy(fontSize = sizeSp.sp, lineHeight = 22.sp, textAlign = TextAlign.Center)
    if (widthPx == 0) return styleOf(17)
    return styleOf((17 downTo 15).firstOrNull { measurer.measure(text, styleOf(it), softWrap = false).size.width <= widthPx } ?: 14)
}

/** − and + under a cell while it has the cursor. */
@Composable
fun StepperRow(stepLabel: String, onStep: (Int) -> Unit) {
    val colors = LocalManga.current
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(-1 to "−$stepLabel", 1 to "+$stepLabel").forEach { (direction, label) ->
            Box(
                Modifier.weight(1f).heightIn(min = 48.dp).cutBox("step $direction", colors.panel, colors.ink, 2.dp, ink = BoxInk.CLEAN)
                    .clickable(role = Role.Button) { onStep(direction) },
                contentAlignment = Alignment.Center
            ) { Text(label, style = ZudonType.Number.copy(fontSize = 17.sp), color = colors.ink) }
        }
    }
}

package com.saiyanstrong.presentation.components

import android.os.SystemClock
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.KeyboardHide
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import com.saiyanstrong.domain.util.PadCellKind
import com.saiyanstrong.domain.util.PadKey
import com.saiyanstrong.domain.util.PadNumber
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.presentation.theme.SaiyanType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The app's own number pad on this screen; null = the cells use the phone's keyboard. Only the kg and reps cells of a set read it. */
val LocalNumberPad = staticCompositionLocalOf<PadState?> { null }

private val KeyHeight = 56.dp
private val KeyGap = 5.dp
private val PadPadding = 6.dp
/** Next to the list with the phone on its side: every key is still 56 dp wide. */
private val PadBesideWidth = 316.dp

private const val DOUBLE_TAP_MS = 500L
private const val HOLD_STARTS_MS = 400L
private const val HOLD_REPEATS_MS = 100L

/** What the last key does. */
enum class PadLast(val label: String, val spoken: String) {
    /** From kg to reps. */
    NEXT("Next", "Next, to reps"),
    TICK("Tick", "Tick set"),
    DONE("Done", "Done")
}

fun lastKeyOf(kind: PadCellKind, isOpenRow: Boolean): PadLast = when {
    kind == PadCellKind.KG -> PadLast.NEXT
    isOpenRow -> PadLast.TICK
    else -> PadLast.DONE
}

/** The words on the keys. They only change with the cell, so a digit redraws no key. */
data class PadLabels(val kind: PadCellKind, val step: String, val last: PadLast, val hasRpe: Boolean)

/** The cell the pad types in, see [PadCell]. */
interface PadTarget {
    val labels: PadLabels
    var number: PadNumber
    /** false = it was at its limit already. */
    fun onStep(direction: Int): Boolean
    /** The finger left − or +. */
    fun onStepsDone()
    fun onLast()
    fun onRpe()
}

/** Which cell the pad types in. It's open while a cell has the cursor. */
@Stable
class PadState(private val now: () -> Long = SystemClock::uptimeMillis) {
    var target by mutableStateOf<PadTarget?>(null)
        private set
    val isOpen by derivedStateOf { target != null }

    /** Goes up with every key: the row scrolls back into view. */
    var presses by mutableIntStateOf(0)
        private set
    private var nextMs = Long.MIN_VALUE / 2

    fun open(cell: PadTarget) {
        target = cell
    }

    /** Another cell may have the cursor already. */
    fun close(cell: PadTarget) {
        if (target === cell) target = null
    }

    /** false = the key does nothing here. */
    fun press(key: PadKey): Boolean {
        val cell = target ?: return false
        presses++
        val before = cell.number
        val after = before.press(key, cell.labels.kind)
        if (after == before) return false
        cell.number = after
        return true
    }

    fun step(direction: Int): Boolean {
        presses++
        return target?.onStep(direction) == true
    }

    fun stepsDone() {
        target?.onStepsDone()
    }

    /** Next and Tick are the same key: the second tap of a double tap on Next must not tick the set. */
    fun last(): Boolean {
        val cell = target ?: return false
        if (now() - nextMs < DOUBLE_TAP_MS) return false
        if (cell.labels.last == PadLast.NEXT) nextMs = now()
        cell.onLast()
        return true
    }
}

/** After the first step of a key that is held: a pause, then one step after the other until it's cancelled. */
internal suspend fun repeatWhileHeld(wait: suspend (Long) -> Unit = { delay(it) }, onStep: () -> Unit) {
    wait(HOLD_STARTS_MS)
    while (true) {
        onStep()
        wait(HOLD_REPEATS_MS)
    }
}

/** The phone is on its side: the pad stands next to the list instead of under it. */
@Composable
fun isPadBeside(): Boolean = LocalConfiguration.current.let { it.screenWidthDp > it.screenHeightDp && it.screenWidthDp >= 560 }

/**
 * A screen with kg and reps cells: [content] with the number pad under it, or next to it. While the pad is open it takes the place of
 * what stands at the bottom, so [content] leaves that out. Without a [pad] there is only the content.
 */
@Composable
fun NumberPadLayout(pad: PadState?, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) = CompositionLocalProvider(LocalNumberPad provides pad) {
    val isBeside = isPadBeside()
    Box(modifier.fillMaxSize()) {
        // The content always has the same place here: moved to another one it would lose its cells and the pad would close.
        Row(Modifier.fillMaxSize()) {
            Column(Modifier.weight(1f).fillMaxHeight()) {
                content()
                if (pad != null && pad.isOpen && !isBeside) NumberPad(pad, isBeside = false)
            }
            if (pad != null && pad.isOpen && isBeside) NumberPad(pad, isBeside = true)
        }
        if (pad != null) DoubleTapGuard(pad, isBeside, Modifier.align(if (isBeside) Alignment.CenterEnd else Alignment.BottomCenter))
    }
}

/** For a moment after the pad closed: other buttons stand in its place now, and the second tap of a double tap must not reach them. */
@Composable
private fun DoubleTapGuard(pad: PadState, isBeside: Boolean, modifier: Modifier) {
    var wasOpen by remember { mutableStateOf(false) }
    LaunchedEffect(pad.isOpen) {
        if (pad.isOpen) wasOpen = true
        else if (wasOpen) {
            delay(DOUBLE_TAP_MS)
            wasOpen = false
        }
    }
    if (wasOpen && !pad.isOpen) Box(
        modifier.then(if (isBeside) Modifier.width(PadBesideWidth).fillMaxHeight() else Modifier.fillMaxWidth().height(padHeight()))
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } }
    )
}

private fun padHeight() = KeyHeight * 4 + KeyGap * 3 + PadPadding * 2 + 3.dp

/** 1 to 9, point, 0 and delete; on the right hide, − and +, RPE and Next. */
@Composable
private fun NumberPad(pad: PadState, isBeside: Boolean) {
    val focusManager = LocalFocusManager.current
    val view = LocalView.current
    val colors = LocalManga.current
    val hide = { focusManager.clearFocus() }
    BackHandler(onBack = hide)
    // Follows the phone's own switch for touch vibration.
    fun buzz() = view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    fun press(key: PadKey) {
        if (pad.press(key)) buzz()
    }
    val labels by remember(pad) { derivedStateOf { pad.target?.labels } }
    val shown = labels ?: return
    val isReps = shown.kind == PadCellKind.REPS

    val keys = @Composable { modifier: Modifier ->
        Row(modifier.padding(PadPadding), horizontalArrangement = Arrangement.spacedBy(KeyGap)) {
            Column(Modifier.weight(3f), verticalArrangement = Arrangement.spacedBy(KeyGap)) {
                listOf(1..3, 4..6, 7..9).forEach { digits ->
                    KeyRow { digits.forEach { digit -> TextKey("$digit", Modifier.weight(1f), isNumber = true) { press(PadKey.Digit(digit)) } } }
                }
                KeyRow {
                    TextKey(".", Modifier.weight(1f), isNumber = true, spoken = "Point", enabled = !isReps) { press(PadKey.Point) }
                    TextKey("0", Modifier.weight(1f), isNumber = true) { press(PadKey.Digit(0)) }
                    HoldKey(
                        "Delete last digit", Modifier.weight(1f), onPress = { press(PadKey.Delete) }, onHold = { press(PadKey.Empty) },
                        emptyAction = { press(PadKey.Empty) }
                    ) { KeyIcon(Icons.AutoMirrored.Filled.Backspace) }
                }
            }
            Column(Modifier.weight(2f), verticalArrangement = Arrangement.spacedBy(KeyGap)) {
                IconKey(Icons.Default.KeyboardHide, "Hide the number pad", Modifier.fillMaxWidth(), hide)
                KeyRow {
                    listOf(-1 to "−", 1 to "+").forEach { (direction, sign) ->
                        val unit = if (isReps) "rep" else "kg"
                        val step = { if (pad.step(direction)) buzz() }
                        HoldKey(
                            "${if (direction < 0) "Minus" else "Plus"} ${shown.step} $unit", Modifier.weight(1f),
                            onPress = step, onHold = step, onRelease = pad::stepsDone
                        ) { KeyText("$sign${shown.step}", colors.ink) }
                    }
                }
                if (shown.hasRpe) TextKey("RPE", Modifier.fillMaxWidth()) { pad.target?.onRpe() }
                val isTick = shown.last == PadLast.TICK
                TextKey(
                    // Without RPE it's as high as two keys.
                    shown.last.label, Modifier.fillMaxWidth(), height = if (shown.hasRpe) KeyHeight else KeyHeight * 2 + KeyGap,
                    spoken = shown.last.spoken, fill = if (isTick) colors.red else colors.ink, onFill = if (isTick) colors.onRed else colors.onInk, seed = "pad last"
                ) { if (pad.last()) buzz() }
            }
        }
    }
    if (isBeside) Row(Modifier.width(PadBesideWidth).fillMaxHeight().background(colors.paper)) {
        Box(Modifier.width(3.dp).fillMaxHeight().background(colors.ink))
        Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
            Box(Modifier.verticalScroll(rememberScrollState())) { keys(Modifier.fillMaxWidth()) }
        }
    } else Column(Modifier.fillMaxWidth().background(colors.paper)) {
        Box(Modifier.fillMaxWidth().height(3.dp).background(colors.ink))
        keys(Modifier.fillMaxWidth())
    }
}

@Composable
private fun KeyRow(content: @Composable RowScope.() -> Unit) =
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(KeyGap), content = content)

/** The box of a key. A real keyboard can't get into the pad: then the cell would lose the cursor and the pad would close. */
@Composable
private fun keyBox(seed: String, fill: Color, line: Color) = Modifier.focusProperties { canFocus = false }.cutBox(seed, fill, line)

@Composable
private fun TextKey(
    text: String, modifier: Modifier, isNumber: Boolean = false, spoken: String = text, enabled: Boolean = true,
    height: androidx.compose.ui.unit.Dp = KeyHeight, fill: Color = LocalManga.current.panel, onFill: Color = LocalManga.current.ink,
    seed: String = "pad $text", onClick: () -> Unit
) {
    val colors = LocalManga.current
    val latestOnClick by rememberUpdatedState(onClick)
    Box(
        modifier.height(height).then(keyBox(seed, if (enabled) fill else Color.Transparent, if (enabled) colors.ink else colors.muted))
            .clickable(enabled = enabled) { latestOnClick() }
            .clearAndSetSemantics {
                contentDescription = spoken
                role = Role.Button
                if (enabled) onClick { latestOnClick(); true } else disabled()
            },
        contentAlignment = Alignment.Center
    ) { KeyText(text, if (enabled) onFill else colors.muted, isNumber) }
}

@Composable
private fun IconKey(icon: ImageVector, spoken: String, modifier: Modifier, onClick: () -> Unit) = Box(
    modifier.height(KeyHeight).then(keyBox("pad $spoken", LocalManga.current.panel, LocalManga.current.ink))
        .clickable(role = Role.Button, onClick = onClick).clearAndSetSemantics {
            contentDescription = spoken
            role = Role.Button
            onClick { onClick(); true }
        },
    contentAlignment = Alignment.Center
) { KeyIcon(icon) }

/** Works at once when it's touched, and again and again while it's held. */
@Composable
private fun HoldKey(
    spoken: String, modifier: Modifier, onPress: () -> Unit, onHold: () -> Unit, onRelease: () -> Unit = {},
    /** Holding is hard with TalkBack. */
    emptyAction: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val scope = rememberCoroutineScope()
    val press by rememberUpdatedState(onPress)
    val hold by rememberUpdatedState(onHold)
    val release by rememberUpdatedState(onRelease)
    val empty by rememberUpdatedState(emptyAction)
    var isPressed by remember { mutableStateOf(false) }
    val colors = LocalManga.current
    Box(
        modifier.height(KeyHeight).then(keyBox("pad ${spoken.substringBefore(' ')}", if (isPressed) colors.muted else colors.panel, colors.ink))
            .pointerInput(Unit) {
                detectTapGestures(onPress = {
                    isPressed = true
                    press()
                    val repeating = scope.launch { repeatWhileHeld { hold() } }
                    try {
                        tryAwaitRelease()
                    } finally {
                        repeating.cancel()
                        isPressed = false
                        release()
                    }
                })
            }
            .clearAndSetSemantics {
                contentDescription = spoken
                role = Role.Button
                onClick { press(); release(); true }
                empty?.let { action -> customActions = listOf(CustomAccessibilityAction("Empty") { action(); true }) }
            },
        contentAlignment = Alignment.Center
    ) { content() }
}

@Composable
private fun KeyIcon(icon: ImageVector) = Icon(icon, contentDescription = null, tint = LocalManga.current.ink, modifier = Modifier.size(28.dp))

/** The keys don't grow with the phone's text size, so their text doesn't either: it's already big. */
@Composable
private fun KeyText(text: String, color: Color, isNumber: Boolean = false) {
    val density = LocalDensity.current
    val style = with(density) {
        if (isNumber) SaiyanType.Number.copy(fontSize = 26.dp.toSp(), lineHeight = 34.dp.toSp())
        else SaiyanType.Heading.copy(fontSize = 19.dp.toSp(), lineHeight = 26.dp.toSp())
    }
    FitText(text, style, color, centered = true)
}

/** For previews: a cell that isn't on the screen. */
private class PreviewCell(override val labels: PadLabels) : PadTarget {
    override var number = PadNumber("102.5")
    override fun onStep(direction: Int) = false
    override fun onStepsDone() = Unit
    override fun onLast() = Unit
    override fun onRpe() = Unit
}

@Composable
private fun PadPreviewOf(labels: PadLabels) = SaiyanTheme {
    val pad = remember { PadState().apply { open(PreviewCell(labels)) } }
    NumberPadLayout(pad, Modifier.background(LocalManga.current.paper)) { Box(Modifier.weight(1f)) }
}

@ScreenPreviews
@Composable
private fun PadKgPreview() = PadPreviewOf(PadLabels(PadCellKind.KG, "2.5", PadLast.NEXT, hasRpe = true))

@ScreenPreviews
@Composable
private fun PadTickPreview() = PadPreviewOf(PadLabels(PadCellKind.REPS, "1", PadLast.TICK, hasRpe = true))

@androidx.compose.ui.tooling.preview.Preview(name = "On its side", widthDp = 740, heightDp = 340)
@Composable
private fun PadDonePreview() = PadPreviewOf(PadLabels(PadCellKind.REPS, "1", PadLast.DONE, hasRpe = false))

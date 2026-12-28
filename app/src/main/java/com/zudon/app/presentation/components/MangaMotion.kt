package com.zudon.app.presentation.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import androidx.compose.ui.unit.sp
import com.zudon.app.presentation.theme.LocalAppearance
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonType
import kotlinx.coroutines.delay

private const val ENTER_TOTAL_MS = 250
private const val ENTER_STEP_MS = 40
private const val SOUND_WORD_MS = 500L

/**
 * A panel slides in when its screen opens for the first time, not when coming back. [index] = its place on the
 * screen. Off with "Moving panels"; Compose skips it when the phone's animation scale is 0.
 */
@Composable
fun Modifier.panelEnter(index: Int): Modifier {
    val moving = LocalAppearance.current.movingPanels
    var entered by rememberSaveable { mutableStateOf(!moving) }
    val progress = remember { Animatable(if (entered) 1f else 0f) }
    LaunchedEffect(moving) {
        if (!moving) progress.snapTo(1f)
        if (!entered) {
            entered = true
            val wait = ENTER_STEP_MS * index.coerceIn(0, 4)
            progress.animateTo(1f, tween(ENTER_TOTAL_MS - wait, delayMillis = wait, easing = FastOutSlowInEasing))
        }
    }
    return inkInside().graphicsLayer {
        translationX = 24.dp.toPx() * (1f - progress.value)
        alpha = progress.value
    }.padding(InkRoom.Spilled.horizontal)
}

/** While it fades in, a panel is cut off at its layer, so the layer is bigger than the panel by the room of its ink. */
private fun Modifier.inkInside() = layout { measurable, constraints ->
    val room = InkRoom.Spilled.horizontal.roundToPx()
    val panel = measurable.measure(constraints.offset(2 * room, 2 * room))
    layout(panel.width - 2 * room, panel.height - 2 * room) { panel.place(-room, -room) }
}

/** A Japanese sound word, decoration only: red with an outline, a little crooked. One sign per line = from top to bottom. */
@Composable
fun SoundWord(
    word: String,
    big: Boolean,
    modifier: Modifier = Modifier,
    color: Color = LocalManga.current.redText,
    outlineColor: Color = LocalManga.current.panel,
) {
    val lines = word.lines().size
    val style = ZudonType.BigNumber.copy(fontSize = if (big) 56.sp else 38.sp, lineHeight = if (big) 62.sp else 44.sp)
    val outline = with(LocalDensity.current) { Stroke(8.dp.toPx(), join = StrokeJoin.Round) }
    // Not graphicsLayer: that stays empty in a share card.
    Box(modifier.drawWithContent { rotate(-8f) { this@drawWithContent.drawContent() } }.clearAndSetSemantics {}) {
        Text(word, style = style.copy(drawStyle = outline), color = outlineColor, maxLines = lines, softWrap = false)
        Text(word, style = style, color = color, maxLines = lines, softWrap = false)
    }
}

/**
 * Shows [word] for half a second over its parent when [show] is true, then calls [onDone]. Put it in a
 * `Modifier.matchParentSize()` box: it takes no taps and never moves the layout.
 */
@Composable
fun SoundWordFlash(word: String, show: Boolean, big: Boolean, onDone: () -> Unit, modifier: Modifier = Modifier) {
    if (!show) return
    LaunchedEffect(Unit) {
        delay(SOUND_WORD_MS)
        onDone()
    }
    if (!LocalAppearance.current.soundWords) return
    val scale = remember { Animatable(0.6f) }
    LaunchedEffect(Unit) { scale.animateTo(1f, tween(120)) }
    Box(modifier, contentAlignment = Alignment.Center) {
        // Its own size, so a big word isn't cut off by a small row.
        SoundWord(
            word, big,
            Modifier.wrapContentSize(unbounded = true).graphicsLayer { scaleX = scale.value; scaleY = scale.value }
        )
    }
}

package com.zudon.app.presentation.screens.barpath

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.zudon.app.presentation.theme.VideoColors
import com.zudon.app.presentation.theme.ZudonType
import kotlin.math.roundToInt

/** The numbers can be touched in an area at least this wide and high. */
private val SMALLEST_TOUCH = 48.dp

/** How long "Drag to move" stays. */
internal const val MOVE_HINT_MS = 5_000L

/** The numbers under the finger. Only the drawing reads it, so a drag doesn't build the screen again for every step. */
@Stable
internal class NumbersDrag {
    /** Null = where the painter's scene has them. */
    var place by mutableStateOf<NumbersPlace?>(null)
    var isDragging by mutableStateOf(false)
}

/** A drag that starts on the numbers moves them, a double tap on them gives null = the automatic place. Any other touch is left alone. */
internal suspend fun PointerInputScope.moveNumbers(
    moved: NumbersDrag, layout: () -> NumbersLayout?, place: () -> NumbersPlace, onStart: () -> Unit, onMove: (NumbersPlace?) -> Unit
) {
    var lastTapMs: Long? = null
    awaitEachGesture {
        val down = awaitFirstDown()
        val now = layout() ?: return@awaitEachGesture
        val from = now.boxAt(place())
        if (!from.grownTo(SMALLEST_TOUCH.toPx()).contains(down.position.x, down.position.y)) return@awaitEachGesture
        down.consume()
        val first = awaitTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
        if (first == null) {
            val isSecondTap = lastTapMs?.let { down.uptimeMillis - it <= viewConfiguration.doubleTapTimeoutMillis } == true
            lastTapMs = if (isSecondTap) null else currentEvent.changes.firstOrNull()?.uptimeMillis ?: down.uptimeMillis
            if (isSecondTap) {
                moved.place = null
                onMove(null)
            }
            return@awaitEachGesture
        }
        lastTapMs = null
        // The box keeps its distance from the finger, also after the finger was outside the picture.
        fun follow(finger: Offset) {
            moved.place = now.placeAt(from.left + finger.x - down.position.x, from.top + finger.y - down.position.y)
        }
        var isDone = false
        moved.isDragging = true
        onStart()
        try {
            follow(first.position)
            drag(first.id) { change ->
                change.consume()
                follow(change.position)
            }
            isDone = true
        } finally {
            moved.isDragging = false
            if (!isDone) moved.place = null
        }
        val dropped = now.dropped(moved.place ?: place())
        moved.place = dropped
        onMove(dropped)
    }
}

/** The numbers for TalkBack, and no Back gesture where a drag of the box starts at the edge of the screen. It takes no touches itself. */
@Composable
internal fun NumbersHandle(layout: NumbersLayout, place: () -> NumbersPlace, onMove: (NumbersPlace?) -> Unit) {
    val size = with(LocalDensity.current) {
        val touch = layout.boxAt(NumbersPlace.TOP_LEFT).grownTo(SMALLEST_TOUCH.toPx())
        Modifier.size(touch.width.toDp(), touch.height.toDp())
    }
    Box(
        Modifier
            .offset {
                val touch = layout.boxAt(place()).grownTo(SMALLEST_TOUCH.toPx())
                IntOffset(touch.left.roundToInt(), touch.top.roundToInt())
            }
            .then(size)
            .then(if (layout.isStrip) Modifier else Modifier.systemGestureExclusion())
            .semantics {
                contentDescription = "Numbers on the video"
                customActions = numbersActions(layout.isStrip).map { (name, target) ->
                    CustomAccessibilityAction(name) { onMove(target); true }
                }
            }
    )
}

/** Once, under the numbers (above them when there is no room). Never in a saved video. */
@Composable
internal fun MoveHint(numbers: NumbersLayout, place: () -> NumbersPlace, surface: IntSize) {
    Text(
        "Drag to move", style = ZudonType.Small, color = VideoColors.Light,
        modifier = Modifier
            .layout { measurable, constraints ->
                val hint = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                val box = numbers.boxAt(place())
                val gap = 8.dp.toPx()
                val x = (box.left + (box.width - hint.width) / 2).roundToInt()
                val below = (box.top + box.height + gap).roundToInt()
                val y = if (below + hint.height <= surface.height) below else (box.top - gap - hint.height).roundToInt()
                layout(hint.width, hint.height) {
                    hint.place(x.coerceIn(0, (surface.width - hint.width).coerceAtLeast(0)), y.coerceAtLeast(0))
                }
            }
            .background(VideoColors.Dark.copy(alpha = 0.75f))
            .padding(horizontal = 10.dp, vertical = 6.dp)
    )
}

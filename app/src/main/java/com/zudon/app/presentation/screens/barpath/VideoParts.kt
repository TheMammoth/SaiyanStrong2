package com.zudon.app.presentation.screens.barpath

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.zudon.app.presentation.components.InkRoom
import com.zudon.app.presentation.components.MangaButton
import com.zudon.app.presentation.components.SmallButton
import com.zudon.app.presentation.components.cutBox
import com.zudon.app.presentation.components.isBigText
import com.zudon.app.presentation.theme.AlwaysNight
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.OnInk
import com.zudon.app.presentation.theme.ZudonType

/** Width of everything next to the picture when the phone is on its side. */
private val SIDE_WIDTH = 300.dp

/**
 * A step with a picture: [top], the [picture], [middle] and the [main] button. [main] is always on the screen, the
 * picture gets the space that is left, and long text scrolls. With the phone on its side everything stands next to the
 * picture. No picture = only [top].
 */
@Composable
internal fun VideoStepLayout(
    top: @Composable ColumnScope.() -> Unit,
    picture: (@Composable (Modifier) -> Unit)?,
    middle: @Composable ColumnScope.() -> Unit = {},
    main: @Composable ColumnScope.() -> Unit = {},
) {
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 16.dp).padding(bottom = 12.dp)) {
        val textMaxHeight = maxHeight * 0.4f
        when {
            picture == null -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = GAP, content = top)
            maxWidth > maxHeight -> Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                picture(Modifier.weight(1f).fillMaxHeight())
                Column(Modifier.width(SIDE_WIDTH).fillMaxHeight(), verticalArrangement = GAP) {
                    Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = GAP) {
                        top()
                        middle()
                    }
                    Column(Modifier.fillMaxWidth(), content = main)
                }
            }
            else -> Column(Modifier.fillMaxSize(), verticalArrangement = GAP) {
                Column(Modifier.fillMaxWidth().heightIn(max = textMaxHeight).verticalScroll(rememberScrollState()), verticalArrangement = GAP, content = top)
                picture(Modifier.fillMaxWidth().weight(1f))
                Column(Modifier.fillMaxWidth().heightIn(max = textMaxHeight).verticalScroll(rememberScrollState()), verticalArrangement = GAP, content = middle)
                Column(Modifier.fillMaxWidth(), content = main)
            }
        }
    }
}

private val GAP = Arrangement.spacedBy(10.dp)

/** The straight ink line around a video or the camera picture (those aren't hand-cut). What comes after it is inside the line. */
@Composable
internal fun Modifier.pictureFrame(): Modifier = border(3.dp, LocalManga.current.ink).padding(3.dp)

/** Something the user has to know: an ink box with "!". [action] = a button in it. */
@Composable
internal fun WarningBox(text: String, seed: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    val colors = LocalManga.current
    val buttonBelow = isBigText()
    val button: @Composable () -> Unit = { if (action != null) OnInk { SmallButton(action, onAction) } }
    Row(
        modifier.fillMaxWidth().cutBox(seed, colors.ink, colors.ink).padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        Text("!", style = ZudonType.Display, color = colors.onInk)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text, style = ZudonType.Body, color = colors.onInk)
            if (buttonBelow) button()
        }
        if (!buttonBelow) button()
    }
}

/** Something that went well or is going on: a panel, with a button in it if there's an [action]. */
@Composable
internal fun NoticeBox(text: String, seed: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    val colors = LocalManga.current
    Row(
        modifier.fillMaxWidth().cutBox(seed, colors.panel, colors.ink, inkRoom = InkRoom.InList).heightIn(min = 56.dp).padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text, style = ZudonType.Body, color = colors.ink, modifier = Modifier.weight(1f))
        if (action != null) SmallButton(action, onAction)
    }
}

/** The position in a video, 0 to 1. Tap or drag to move it. [fraction] is read while drawing, so only this line is drawn again. */
@Composable
internal fun ScrubLine(
    fraction: () -> Float,
    onScrub: (Float) -> Unit,
    modifier: Modifier = Modifier,
    /** Parts of the line that are filled: the reps. Read while drawing too. */
    marks: () -> List<ClosedFloatingPointRange<Float>> = { emptyList() },
) {
    val colors = LocalManga.current
    val latestFraction by rememberUpdatedState(fraction)
    val latestMarks by rememberUpdatedState(marks)
    val scrub by rememberUpdatedState { to: Float -> onScrub(to.coerceIn(0f, 1f)) }
    Canvas(
        modifier.height(48.dp)
            .semantics {
                contentDescription = "Position in the video"
                progressBarRangeInfo = ProgressBarRangeInfo(latestFraction().coerceIn(0f, 1f), 0f..1f)
                setProgress { scrub(it); true }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    scrub(down.position.x / size.width)
                    horizontalDrag(down.id) { change ->
                        change.consume()
                        scrub(change.position.x / size.width)
                    }
                }
            }
    ) {
        val line = 2.dp.toPx()
        val barHeight = 12.dp.toPx()
        drawRect(
            colors.ink, Offset(line / 2, (size.height - barHeight) / 2), Size(size.width - line, barHeight), style = Stroke(line)
        )
        latestMarks().forEach { mark ->
            val width = ((mark.endInclusive - mark.start) * size.width).coerceAtLeast(line)
            drawRect(colors.ink, Offset(mark.start * size.width, (size.height - barHeight) / 2), Size(width, barHeight))
        }
        val handle = Size(8.dp.toPx(), 28.dp.toPx())
        drawRect(colors.red, Offset(latestFraction().coerceIn(0f, 1f) * (size.width - handle.width), (size.height - handle.height) / 2), handle)
    }
}

@Preview(name = "Small phone", widthDp = 320, heightDp = 568)
@Preview(name = "Big text", widthDp = 360, heightDp = 640, fontScale = 1.5f)
@Preview(name = "On its side", widthDp = 640, heightDp = 320, fontScale = 1.5f)
@Composable
private fun VideoStepLayoutPreview() = AlwaysNight {
    VideoStepLayout(
        top = { Text("Pause near the start, then tap the plate, anywhere on it", style = ZudonType.Body, color = LocalManga.current.ink) },
        picture = { modifier -> Canvas(modifier.pictureFrame()) {} },
        middle = {
            ScrubLine({ 0.4f }, {}, Modifier.fillMaxWidth())
            WarningBox("No clear movement found — set the range by hand.", "warning")
        },
        main = { MangaButton("Next", {}, Modifier.fillMaxWidth()) }
    )
}

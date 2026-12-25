package com.saiyanstrong.presentation.screens.barpath

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.VideoColors
import kotlin.math.abs
import kotlin.math.roundToInt

internal enum class TrimHandle { START, END }

/** The kept part (start to end) after [handle] was dragged to [toMs]. It never pushes the other handle: [minMs] always stays between them. */
internal fun movedTrim(handle: TrimHandle, toMs: Long, startMs: Long, endMs: Long, durationMs: Long, minMs: Long = MIN_TRIM_MS): Pair<Long, Long> =
    when (handle) {
        TrimHandle.START -> toMs.coerceIn(0L, (endMs - minMs).coerceAtLeast(0L)) to endMs
        TrimHandle.END -> startMs to toMs.coerceIn((startMs + minMs).coerceAtMost(durationMs), durationMs)
    }

/** The handle a finger at [x] takes: the nearest one within [reach] of its middle; null = none. */
internal fun trimHandleAt(x: Float, startMiddle: Float, endMiddle: Float, reach: Float): TrimHandle? {
    val toStart = abs(x - startMiddle)
    val toEnd = abs(x - endMiddle)
    return if (minOf(toStart, toEnd) > reach) null else if (toStart <= toEnd) TrimHandle.START else TrimHandle.END
}

/** The whole video as small pictures. The part between the two red handles is kept, the rest is dark. */
@Composable
internal fun TrimStrip(
    thumbnails: List<Bitmap?>,
    startMs: Long,
    endMs: Long,
    durationMs: Long,
    onMove: (TrimHandle, toMs: Long) -> Unit,
    onMoveEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalManga.current
    val duration = durationMs.coerceAtLeast(1L)
    val latestStart by rememberUpdatedState(startMs)
    val latestEnd by rememberUpdatedState(endMs)
    val move by rememberUpdatedState(onMove)
    val moveEnd by rememberUpdatedState(onMoveEnd)
    // On the first and last pixels of the screen a drag would be Android's Back.
    BoxWithConstraints(modifier.height(64.dp).systemGestureExclusion()) {
        // The handles stand outside the kept part, so they never cover it. The pictures leave room for them at both ends.
        val handlePx = with(LocalDensity.current) { HANDLE_WIDTH.toPx() }
        val stripPx = (constraints.maxWidth - 2 * handlePx).coerceAtLeast(1f)
        fun edgeOf(ms: Long) = handlePx + stripPx * ms / duration
        Box(
            Modifier.fillMaxSize().pointerInput(duration, stripPx) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val startEdge = edgeOf(latestStart)
                    val endEdge = edgeOf(latestEnd)
                    val handle = trimHandleAt(down.position.x, startEdge - handlePx / 2, endEdge + handlePx / 2, HANDLE_REACH.toPx())
                        ?: return@awaitEachGesture
                    down.consume()
                    // The handle doesn't jump to the finger.
                    val fromEdge = down.position.x - if (handle == TrimHandle.START) startEdge else endEdge
                    horizontalDrag(down.id) { change ->
                        change.consume()
                        move(handle, ((change.position.x - fromEdge - handlePx) / stripPx * duration).toLong())
                    }
                    moveEnd()
                }
            }
        ) {
            Row(Modifier.fillMaxSize().padding(horizontal = HANDLE_WIDTH, vertical = 4.dp).background(colors.panel)) {
                thumbnails.forEach { bitmap ->
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        if (bitmap != null) Image(
                            bitmap.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
            Canvas(Modifier.fillMaxSize()) {
                val line = 3.dp.toPx()
                val left = edgeOf(startMs)
                val right = edgeOf(endMs)
                val shade = VideoColors.Dark.copy(alpha = 0.7f)
                drawRect(shade, Offset(handlePx, 0f), Size((left - handlePx).coerceAtLeast(0f), size.height))
                drawRect(shade, Offset(right, 0f), Size((size.width - handlePx - right).coerceAtLeast(0f), size.height))
                listOf(line / 3, size.height - line - line / 3).forEach { y ->
                    drawRect(colors.ink, Offset(handlePx, y), Size(stripPx, line))
                    drawRect(colors.red, Offset(left, y), Size((right - left).coerceAtLeast(0f), line))
                }
            }
            Handle("Start of the part you keep", startMs, duration, leftPx = edgeOf(startMs) - handlePx) { move(TrimHandle.START, it); moveEnd() }
            Handle("End of the part you keep", endMs, duration, leftPx = edgeOf(endMs)) { move(TrimHandle.END, it); moveEnd() }
        }
    }
}

/** Drawn here, dragged in the strip. A screen reader can move it too. */
@Composable
private fun Handle(description: String, atMs: Long, durationMs: Long, leftPx: Float, onSet: (Long) -> Unit) {
    val colors = LocalManga.current
    Canvas(
        Modifier.offset { IntOffset(leftPx.roundToInt(), 0) }.width(HANDLE_WIDTH).fillMaxHeight().semantics {
            contentDescription = description
            progressBarRangeInfo = ProgressBarRangeInfo(atMs.toFloat(), 0f..durationMs.toFloat())
            setProgress { onSet(it.toLong()); true }
        }
    ) {
        drawRect(colors.red)
        val grip = Size(3.dp.toPx(), size.height / 3)
        drawRect(colors.onRed, Offset((size.width - grip.width) / 2, (size.height - grip.height) / 2), grip)
    }
}

/** Shortest part that can be kept (ms). */
internal const val MIN_TRIM_MS = 500L
private val HANDLE_WIDTH = 20.dp

/** To both sides of a handle's middle. */
private val HANDLE_REACH = 28.dp

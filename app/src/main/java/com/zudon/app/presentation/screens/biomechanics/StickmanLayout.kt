package com.zudon.app.presentation.screens.biomechanics

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.zudon.app.presentation.components.SLIDER_HANDLE
import com.zudon.app.presentation.components.ZudonSpacing
import com.zudon.app.presentation.components.ScreenHeader
import com.zudon.app.presentation.components.SliderLine
import com.zudon.app.presentation.components.isBigText
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonType
import kotlin.math.roundToInt

/** Under these heights a page with sliders scrolls as a whole; its picture is then this share of the width high. */
private val LOW = 620.dp
private val LOW_WITH_BIG_TEXT = 860.dp
private const val LOW_PICTURE_SHARE = 0.86f

/**
 * A page with men: the title, maybe [choices], the [picture], the [slider], and the text [below], which scrolls.
 * With the phone on its side the picture is on the left and the rest on the right.
 * [scrollsWhenLow] = when the screen is too low to keep the picture in sight above a few lines of [below], everything scrolls.
 */
@Composable
internal fun StickmanLayout(
    title: String,
    onBack: () -> Unit,
    /** Fills its space. True = the phone is on its side. */
    picture: @Composable BoxScope.(sideways: Boolean) -> Unit,
    slider: @Composable () -> Unit,
    choices: (@Composable () -> Unit)? = null,
    /** The picture's part of the height when the phone is upright. */
    pictureShare: Float = 0.6f,
    scrollsWhenLow: Boolean = false,
    below: (@Composable ColumnScope.() -> Unit)? = null,
) {
    BoxWithConstraints(Modifier.fillMaxSize().background(LocalManga.current.paper)) {
        val paddedSlider = @Composable { Box(Modifier.padding(horizontal = ZudonSpacing.Screen)) { slider() } }
        val paddedText = @Composable {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = ZudonSpacing.Screen).padding(top = 8.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(ZudonSpacing.Gap)
            ) { below?.invoke(this) }
        }
        val text: @Composable (Modifier) -> Unit = { modifier ->
            Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState())) { paddedText() }
        }
        if (maxWidth > maxHeight) {
            Row(Modifier.fillMaxSize()) {
                Column(Modifier.weight(if (below == null) 1.6f else 1f).fillMaxHeight()) {
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) { picture(true) }
                    if (below != null) paddedSlider()
                }
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    ScreenHeader(title = title, onBack = onBack)
                    if (scrollsWhenLow) {
                        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
                            choices?.invoke()
                            paddedText()
                        }
                    } else {
                        choices?.invoke()
                        if (below != null) text(Modifier.weight(1f)) else paddedSlider()
                    }
                }
            }
        } else if (scrollsWhenLow && maxHeight < if (isBigText()) LOW_WITH_BIG_TEXT else LOW) {
            val pictureHeight = maxWidth * LOW_PICTURE_SHARE
            Column(Modifier.fillMaxSize()) {
                ScreenHeader(title = title, onBack = onBack)
                Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
                    choices?.invoke()
                    Box(Modifier.fillMaxWidth().height(pictureHeight), contentAlignment = Alignment.Center) { picture(false) }
                    paddedSlider()
                    paddedText()
                }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                ScreenHeader(title = title, onBack = onBack)
                choices?.invoke()
                Box(Modifier.fillMaxWidth().weight(if (below == null) 1f else pictureShare), contentAlignment = Alignment.Center) { picture(false) }
                paddedSlider()
                if (below != null) text(Modifier.weight(1f - pictureShare))
            }
        }
    }
}

/** The slider through the rep with its [ticks] under it. */
@Composable
internal fun RepSlider(
    progress: Float, onChange: (Float) -> Unit, ticks: List<BiomechanicsVisualizerViewModel.PhaseTick>,
    valueText: String = "${(progress * 100).roundToInt()}%"
) {
    Column(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
        SliderLine(progress, onChange, 0f..1f, "Position in the rep", valueText)
        PhaseTicks(ticks)
    }
}

/** A small line and a name for every point of the rep. Names that don't fit next to each other go to the next line. */
@Composable
private fun PhaseTicks(ticks: List<BiomechanicsVisualizerViewModel.PhaseTick>) {
    val ink = LocalManga.current.ink
    val handle = SLIDER_HANDLE
    Layout(
        content = {
            ticks.forEach { Text(it.label.asTickName(), style = ZudonType.Small, color = ink, maxLines = 1, softWrap = false) }
        },
        modifier = Modifier.fillMaxWidth().drawBehind {
            ticks.forEach { tick ->
                val x = tickX(tick.fraction, size.width, handle.toPx())
                drawLine(ink, Offset(x, 0f), Offset(x, 6.dp.toPx()), strokeWidth = 2.dp.toPx())
            }
        }
    ) { measurables, constraints ->
        val names = measurables.map { it.measure(Constraints()) }
        val width = constraints.maxWidth
        val places = placeTickNames(
            ticks.map { tickX(it.fraction, width.toFloat(), handle.toPx()) }, names.map { it.width }, width, gap = 8.dp.roundToPx()
        )
        val top = 8.dp.roundToPx()
        val rowHeight = names.maxOfOrNull { it.height } ?: 0
        layout(width, top + rowHeight * ((places.maxOfOrNull { it.row } ?: -1) + 1)) {
            names.forEachIndexed { index, name -> name.place(places[index].left, top + rowHeight * places[index].row) }
        }
    }
}

/** Where the middle of the slider's handle is at [fraction]. */
private fun tickX(fraction: Float, width: Float, handleWidth: Float) = handleWidth / 2 + fraction.coerceIn(0f, 1f) * (width - handleWidth)

/** "PARALLEL" → "Parallel". */
private fun String.asTickName() = lowercase().replaceFirstChar { it.uppercase() }

internal data class TickPlace(val left: Int, val row: Int)

/**
 * Every name stands under its point ([centers], from left to right), but inside [totalWidth]. It gets the first line
 * where it doesn't touch the name before it.
 */
internal fun placeTickNames(centers: List<Float>, widths: List<Int>, totalWidth: Int, gap: Int): List<TickPlace> {
    val rowEnds = mutableListOf<Int>()
    return centers.zip(widths) { center, width ->
        val left = (center - width / 2f).roundToInt().coerceIn(0, (totalWidth - width).coerceAtLeast(0))
        val free = rowEnds.indexOfFirst { left >= it + gap }
        val row = if (free >= 0) free else rowEnds.size.also { rowEnds += 0 }
        rowEnds[row] = left + width
        TickPlace(left, row)
    }
}

/** What these pages have to survive: day, night, big text, a small phone and a phone on its side. */
@Preview(name = "Day", widthDp = 360, heightDp = 740)
@Preview(name = "Night", widthDp = 360, heightDp = 740, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Big text", widthDp = 360, heightDp = 740, fontScale = 1.5f)
@Preview(name = "Small phone", widthDp = 320, heightDp = 568)
@Preview(name = "On its side", widthDp = 740, heightDp = 340)
@Preview(name = "On its side, big text", widthDp = 740, heightDp = 340, fontScale = 1.5f)
internal annotation class StickmanPreviews

internal val previewTicks get() = listOf(0f to "STAND", 0.33f to "PARALLEL", 0.5f to "BOTTOM", 0.67f to "GRIND", 1f to "STAND")
    .map { (fraction, label) -> BiomechanicsVisualizerViewModel.PhaseTick(fraction, label) }

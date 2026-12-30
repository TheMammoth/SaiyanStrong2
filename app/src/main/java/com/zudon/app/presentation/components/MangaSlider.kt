package com.zudon.app.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType
import kotlin.math.roundToInt

/** Pick one of many by dragging. The name and the value stand above the line, never under the handle. */
@Composable
fun <T> MangaSlider(
    label: String,
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    text: (T) -> String = { "$it" },
) {
    val place = options.indexOf(selected).coerceAtLeast(0)
    val last = options.lastIndex.coerceAtLeast(1)
    val canMove = options.size > 1
    Column(modifier.fillMaxWidth()) {
        SliderHead(label, text(selected))
        SliderLine(
            value = place.toFloat(),
            // Also called while the finger moves within one place.
            onChange = { value -> value.roundToInt().let { if (it != place) options.getOrNull(it)?.let(onSelect) } },
            range = 0f..last.toFloat(), description = label, valueText = text(selected), enabled = canMove, steps = last - 1
        )
    }
}

/** Any value in [range]. [text] = the value as words, above the line. [note] = what it does, under the name. */
@Composable
fun MangaSlider(
    label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit, text: String, modifier: Modifier = Modifier,
    note: String? = null
) {
    Column(modifier.fillMaxWidth()) {
        SliderHead(label, text)
        note?.let { Text(it, style = ZudonType.Small, color = LocalManga.current.muted, modifier = Modifier.clearAndSetSemantics {}) }
        SliderLine(value, onChange, range, if (note == null) label else "$label. $note", text)
    }
}

/** TalkBack reads both on the slider. */
@Composable
private fun SliderHead(label: String, value: String) {
    val colors = LocalManga.current
    Row(
        Modifier.fillMaxWidth().clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = ZudonType.Body, color = colors.ink)
        Text(
            value, style = ZudonType.Number.copy(fontSize = 16.sp, lineHeight = 22.sp), color = colors.ink,
            textAlign = TextAlign.End, modifier = Modifier.weight(1f)
        )
    }
}

/** Width of the handle: its middle runs from half of this to the same distance from the other end. */
internal val SLIDER_HANDLE = 18.dp

/** Only the line and its handle, without a name. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SliderLine(
    value: Float,
    onChange: (Float) -> Unit,
    range: ClosedFloatingPointRange<Float>,
    description: String,
    valueText: String? = null,
    enabled: Boolean = true,
    steps: Int = 0,
) {
    val colors = LocalManga.current
    val fraction = ((value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
    Slider(
        value = value, onValueChange = onChange,
        modifier = Modifier.fillMaxWidth().semantics {
            contentDescription = description
            valueText?.let { stateDescription = it }
        },
        enabled = enabled, steps = steps, valueRange = range,
        thumb = {
            Box(Modifier.size(SLIDER_HANDLE, 30.dp).background(colors.ink).padding(3.dp).background(if (enabled) colors.red else colors.muted))
        },
        track = {
            Box(
                Modifier.fillMaxWidth().height(10.dp).drawBehind {
                    drawRect(colors.muted)
                    drawRect(colors.ink, size = size.copy(width = size.width * fraction))
                }
            )
        }
    )
}

@PreviewLightDark
@Preview(name = "Big text", fontScale = 1.5f)
@Composable
private fun MangaSliderPreview() = ZudonTheme {
    Column(Modifier.background(LocalManga.current.panel).padding(16.dp)) {
        MangaSlider("Sets", (1..10).toList(), 7, {})
        MangaSlider("Jumps", listOf("Even", "A little smaller at the top"), "A little smaller at the top", {})
        MangaSlider("Start", listOf("Empty bar"), "Empty bar", {})
        MangaSlider("Shoulder width", 0.09f, 0.06f..0.14f, {}, "33 cm", note = "Wider: a wider grip (up to 81 cm)")
    }
}

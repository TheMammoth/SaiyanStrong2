package com.saiyanstrong.presentation.components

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
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.presentation.theme.SaiyanType
import kotlin.math.roundToInt

/** Pick one of many by dragging. The name and the value stand above the line, never under the handle. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> MangaSlider(
    label: String,
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    text: (T) -> String = { "$it" },
) {
    val colors = LocalManga.current
    val place = options.indexOf(selected).coerceAtLeast(0)
    val last = options.lastIndex.coerceAtLeast(1)
    val canMove = options.size > 1
    Column(modifier.fillMaxWidth()) {
        // TalkBack reads both on the slider.
        Row(
            Modifier.fillMaxWidth().clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = SaiyanType.Body, color = colors.ink)
            Text(
                text(selected), style = SaiyanType.Number.copy(fontSize = 16.sp, lineHeight = 22.sp), color = colors.ink,
                textAlign = TextAlign.End, modifier = Modifier.weight(1f)
            )
        }
        Slider(
            value = place.toFloat(),
            // Also called while the finger moves within one place.
            onValueChange = { value -> value.roundToInt().let { if (it != place) options.getOrNull(it)?.let(onSelect) } },
            modifier = Modifier.fillMaxWidth().semantics {
                contentDescription = label
                stateDescription = text(selected)
            },
            enabled = canMove, steps = last - 1, valueRange = 0f..last.toFloat(),
            thumb = {
                Box(Modifier.size(18.dp, 30.dp).background(colors.ink).padding(3.dp).background(if (canMove) colors.red else colors.muted))
            },
            track = {
                Box(
                    Modifier.fillMaxWidth().height(10.dp).drawBehind {
                        drawRect(colors.muted)
                        drawRect(colors.ink, size = size.copy(width = size.width * place / last))
                    }
                )
            }
        )
    }
}

@PreviewLightDark
@Preview(name = "Big text", fontScale = 1.5f)
@Composable
private fun MangaSliderPreview() = SaiyanTheme {
    Column(Modifier.background(LocalManga.current.panel).padding(16.dp)) {
        MangaSlider("Sets", (1..10).toList(), 7, {})
        MangaSlider("Jumps", listOf("Even", "A little smaller at the top"), "A little smaller at the top", {})
        MangaSlider("Start", listOf("Empty bar"), "Empty bar", {})
    }
}

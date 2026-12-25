package com.saiyanstrong.presentation.screens.workout

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saiyanstrong.domain.model.EMPTY_BAR_KG
import com.saiyanstrong.domain.model.WarmupGoal
import com.saiyanstrong.domain.model.WarmupSet
import com.saiyanstrong.domain.model.WarmupStart
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.util.WeightFormatter

private val BarText = SaiyanType.Number.copy(fontSize = 14.sp, lineHeight = 20.sp)
private val Gap = 6.dp
private val WidestBar = 72.dp
/** From 0 kg to the work set. */
private val BarRange = 110.dp

/** The kg are those of an empty bar, not of a dumbbell or a machine. */
internal fun WarmupGoal.isEmptyBar(kg: Double): Boolean = start != WarmupStart.SHARE && kg == EMPTY_BAR_KG

/**
 * One bar for each warm-up set and a red one for the work set. As wide as fits; when the numbers need more, they scroll sideways.
 * [message] = shown in their place, as high as they are.
 */
@Composable
internal fun WarmupBars(
    sets: List<WarmupSet>, goal: WarmupGoal, selected: WarmupSet?, onTap: (WarmupSet) -> Unit, message: String?, modifier: Modifier = Modifier
) = Column(modifier.fillMaxWidth()) {
    val colors = LocalManga.current
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val textHeight = with(density) { BarText.lineHeight.toDp() }
    val lowestBar = textHeight + 10.dp
    BoxWithConstraints(Modifier.fillMaxWidth().height(textHeight + lowestBar + BarRange), contentAlignment = Alignment.Center) {
        if (message != null) {
            Text(message, style = SaiyanType.Heading, color = colors.ink, textAlign = TextAlign.Center)
            return@BoxWithConstraints
        }
        val labels = sets.map { if (goal.isEmptyBar(it.weightKg)) "Bar" else it.weightKg.fmtKg() } + goal.weightKg.fmtKg()
        val widestLabel = with(density) { labels.maxOf { measurer.measure(it, BarText, softWrap = false, maxLines = 1).size.width }.toDp() }
        val width = ((maxWidth - Gap * sets.size) / labels.size).coerceAtMost(WidestBar).coerceAtLeast(widestLabel + 2.dp)

        @Composable
        fun Bar(place: Int, kg: Double, reps: Int, isSelected: Boolean, fill: Color, onFill: Color, label: Color, modifier: Modifier) = Column(
            modifier.width(width).fillMaxHeight(), verticalArrangement = Arrangement.Bottom, horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(labels[place], style = BarText, color = label, softWrap = false, maxLines = 1)
            Box(
                Modifier.fillMaxWidth().height(lowestBar + barHeight(kg, goal.weightKg)).background(fill)
                    .then(if (isSelected) Modifier.padding(3.dp).background(colors.panel) else Modifier),
                contentAlignment = Alignment.BottomCenter
            ) {
                Text(
                    "×$reps", style = BarText, color = if (isSelected) fill else onFill, softWrap = false, maxLines = 1,
                    modifier = Modifier.padding(bottom = if (isSelected) 2.dp else 5.dp)
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().fillMaxHeight().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Gap)
        ) {
            sets.forEachIndexed { place, set ->
                val isSelected = set.place == selected?.place
                Bar(
                    place, set.weightKg, set.reps, isSelected, colors.ink, colors.onInk, colors.ink,
                    Modifier.clickable(onClickLabel = "Change this set", role = Role.Button) { onTap(set) }.semantics {
                        contentDescription = "Warm-up set ${place + 1}, ${WeightFormatter.format(set.weightKg)}, ${set.reps} reps"
                        this.selected = isSelected
                    }
                )
            }
            Bar(
                sets.size, goal.weightKg, goal.reps, false, colors.red, colors.onRed, colors.redText,
                Modifier.semantics(mergeDescendants = true) {
                    contentDescription = "Work set, ${WeightFormatter.format(goal.weightKg)}, ${goal.reps} reps"
                }
            )
        }
    }
    Box(Modifier.fillMaxWidth().height(3.dp).background(colors.ink))
}

private fun barHeight(kg: Double, workKg: Double): Dp = BarRange * (kg / workKg).toFloat()

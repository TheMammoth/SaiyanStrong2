package com.zudon.app.presentation.screens.biomechanics

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.zudon.app.domain.model.DeadliftStance
import com.zudon.app.domain.model.LiftStyle
import com.zudon.app.domain.model.LiftType
import com.zudon.app.domain.usecase.MyStickman
import com.zudon.app.domain.util.JointDemand
import com.zudon.app.domain.util.JointDemandCalculator
import com.zudon.app.presentation.components.MangaPanel
import com.zudon.app.presentation.components.NumberWithUnit
import com.zudon.app.presentation.components.RepClock
import com.zudon.app.presentation.components.ZudonChip
import com.zudon.app.presentation.components.SmallButton
import com.zudon.app.presentation.components.ValueRow
import com.zudon.app.presentation.components.halftonePath
import com.zudon.app.presentation.components.isBigText
import com.zudon.app.presentation.components.rememberRepClock
import com.zudon.app.presentation.components.splitUnit
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType
import com.zudon.app.util.WeightFormatter
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/** How hips and knees share the hardest point, in percent on the hips. [low] < [high] when the shin angle is a guess. */
data class DemandShare(val name: String, val low: Int, val high: Int) {
    val text: String
        get() = if (low == high) "Hips $low%, knees ${100 - low}%" else "Hips $low–$high%, knees ${100 - high}–${100 - low}%"
}

data class DemandUi(
    val loadKg: Double,
    /** Null = no bodyweight logged, so nothing can be calculated. */
    val shares: List<DemandShare>?,
    /** At a place on the slider. */
    val at: ((Float) -> JointDemand)? = null,
    val notes: List<String> = emptyList(),
    /** Squat styles to put next to this one ([LiftStyle.NONE_ID] = the normal squat), and the chosen one. */
    val compareOptions: List<Pair<Long, String>> = emptyList(),
    val compareId: Long? = null
)

internal fun MyStickman.styleName(): String = style?.name ?: "No style"

private const val PLAYING_STEPS = 20f

/** Joint demand can be drawn from the side: squat and conventional deadlift. */
internal fun MyStickman.hasDemand(): Boolean = motion.sideAt != null && style?.stance != DeadliftStance.SUMO

internal fun demandShare(me: MyStickman, loadKg: Double, bodyweightKg: Double): DemandShare {
    val percents = (listOf(me.motion) + me.alternatives).mapNotNull { motion ->
        JointDemandCalculator.hardest(motion, loadKg, bodyweightKg)?.let { (100 * it.hipShare).roundToInt() }
    }
    return DemandShare(me.styleName(), percents.minOrNull() ?: 0, percents.maxOrNull() ?: 0)
}

/** What the split is based on, and how [other] compares. */
internal fun demandNotes(me: MyStickman, other: MyStickman?, shares: List<DemandShare>, lift: LiftType): List<String> = buildList {
    if (lift == LiftType.SQUAT) {
        if (me.adjustedKneeTravelCm != null) {
            add("Your knee travel doesn't fit your other measurements, so this split is less certain. See below.")
        } else if (me.body.kneeTravelCm == null) {
            add("The split depends mostly on how far your knees go forward. Add your knee travel in Body measurements to get one number.")
        } else if (!me.hasOwnKneeTravel) {
            add("This uses your normal knee travel. Add one to ${me.styleName()} (Exercises, Squat, About) for a truer split.")
        }
    }
    if (other != null && shares.size == 2) {
        val (a, b) = shares
        val difference = a.low - b.low
        add(
            when {
                me.adjustedKneeTravelCm != null || other.adjustedKneeTravelCm != null ->
                    "They can't be ranked, because a knee travel doesn't fit your other measurements."
                !me.hasOwnKneeTravel || !other.hasOwnKneeTravel ->
                    "To say which one uses the hips more, both need their own knee travel."
                abs(difference) < 4 -> "${a.name} and ${b.name} are about the same."
                else -> "${if (difference > 0) a.name else b.name} puts ${abs(difference)} points more on the hips."
            }
        )
    }
}

@Composable
internal fun JointDemandPanel(demand: DemandUi, clock: RepClock, onLoadStep: (Double) -> Unit, onCompare: (Long?) -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalManga.current
    MangaPanel("joint demand", modifier) {
        Text("Joint demand, estimate", style = ZudonType.Heading, color = colors.ink)
        val shares = demand.shares
        if (shares == null) {
            Text("Log your bodyweight on Home to see this.", style = ZudonType.Body, color = colors.muted)
            return@MangaPanel
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 8.dp)) {
            demand.at?.let { DemandNow(it, clock) }
            Text("At the hardest point", style = ZudonType.Small, color = colors.muted)
            shares.forEach { ShareBar(it, showName = shares.size > 1) }
            demand.notes.forEach { Text(it, style = ZudonType.Small, color = colors.ink) }

            Text(
                WeightFormatter.format(demand.loadKg), style = ZudonType.Number, color = colors.ink,
                modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center
            )
            LoadSteps(onLoadStep)

            if (demand.compareOptions.isNotEmpty()) {
                Text("Compare with", style = ZudonType.Small, color = colors.muted)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    demand.compareOptions.forEach { (id, name) ->
                        val selected = id == demand.compareId
                        ZudonChip(name, selected, { onCompare(if (selected) null else id) }, Modifier.minimumInteractiveComponentSize())
                    }
                }
            }
            Text(
                "Turning force on both legs together, for a slow lift seen from the side. The lower back overlaps with the hips, " +
                    "so it isn't in the split. 0 means the weight helps to straighten that joint.",
                style = ZudonType.Small, color = colors.muted
            )
        }
    }
}

/** The three joints at the slider's position: next to each other, or as lines with big text. */
@Composable
private fun DemandNow(at: (Float) -> JointDemand, clock: RepClock) {
    // In steps while he moves, or the numbers would be too fast to read; exact when he stands.
    val now by remember(at, clock) {
        derivedStateOf { at(if (clock.isPlaying) (clock.progress * PLAYING_STEPS).roundToInt() / PLAYING_STEPS else clock.progress) }
    }
    val colors = LocalManga.current
    val joints = listOf("Hips" to now.hipNm, "Knees" to now.kneeNm, "Lower back" to now.backNm)
    if (isBigText()) {
        Column { joints.forEach { (name, value) -> ValueRow(name, nm(value), valueStyle = ZudonType.Number) } }
    } else {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            joints.forEach { (name, value) ->
                val (number, unit) = splitUnit(nm(value))
                Column(Modifier.weight(1f)) {
                    NumberWithUnit(number, unit, colors.ink)
                    Text(name, style = ZudonType.Small, color = colors.muted)
                }
            }
        }
    }
}

private fun nm(value: Double) = "${max(value, 0.0).roundToInt()} Nm"

@Composable
private fun LoadSteps(onLoadStep: (Double) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(-10.0, -2.5, 2.5, 10.0).chunked(if (isBigText()) 2 else 4).forEach { steps ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                steps.forEach { stepKg ->
                    val number = WeightFormatter.format(abs(stepKg)).removeSuffix(" kg")
                    SmallButton((if (stepKg < 0) "−" else "+") + number, { onLoadStep(stepKg) }, Modifier.weight(1f))
                }
            }
        }
    }
}

/** Hips fill from the left; the part with dots is the uncertain range. */
@Composable
private fun ShareBar(share: DemandShare, showName: Boolean) {
    val colors = LocalManga.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (showName) Text(share.name, style = ZudonType.Small, color = colors.muted)
        Text(share.text, style = ZudonType.Body, color = colors.ink)
        Spacer(
            Modifier.fillMaxWidth().height(18.dp).background(colors.panel).border(2.dp, colors.ink).padding(2.dp).drawWithCache {
                val low = size.width * share.low / 100f
                val high = size.width * share.high / 100f
                val dots = halftonePath(Size(high - low, size.height), 6.dp.toPx(), 1.2.dp.toPx())
                onDrawBehind {
                    drawRect(colors.ink, size = Size(low, size.height))
                    if (high > low) {
                        clipRect(left = low, right = high) { translate(left = low) { drawPath(dots, colors.ink) } }
                        drawRect(colors.ink, Offset(high - 2.dp.toPx(), 0f), Size(2.dp.toPx(), size.height))
                    }
                }
            }
        )
    }
}

@PreviewLightDark
@Preview(name = "Big text", fontScale = 1.5f)
@Preview(name = "Small phone", widthDp = 320)
@Composable
private fun JointDemandPreview() = ZudonTheme {
    Column(Modifier.background(LocalManga.current.paper).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val clock = rememberRepClock(stillProgress = 0.5f)
        JointDemandPanel(previewDemand, clock, {}, {})
        JointDemandPanel(DemandUi(100.0, shares = null), clock, {}, {})
    }
}

package com.saiyanstrong.presentation.screens.biomechanics

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.saiyanstrong.domain.model.DeadliftStance
import com.saiyanstrong.domain.model.LiftStyle
import com.saiyanstrong.domain.model.LiftType
import com.saiyanstrong.domain.usecase.MyStickman
import com.saiyanstrong.domain.util.JointDemand
import com.saiyanstrong.domain.util.JointDemandCalculator
import com.saiyanstrong.presentation.components.ArmorCard
import com.saiyanstrong.presentation.components.SaiyanChip
import com.saiyanstrong.presentation.components.StatRow
import com.saiyanstrong.presentation.components.StatTile
import com.saiyanstrong.presentation.theme.ArmorRaised
import com.saiyanstrong.presentation.theme.ChipShape
import com.saiyanstrong.presentation.theme.LocalSaiyanAccent
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.TextHigh
import com.saiyanstrong.presentation.theme.TextMuted
import com.saiyanstrong.util.WeightFormatter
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
    /** At the slider's position. */
    val now: JointDemand? = null,
    val notes: List<String> = emptyList(),
    /** Squat styles to put next to this one ([LiftStyle.NONE_ID] = the normal squat), and the chosen one. */
    val compareOptions: List<Pair<Long, String>> = emptyList(),
    val compareId: Long? = null
)

internal fun MyStickman.styleName(): String = style?.name ?: "No style"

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
internal fun JointDemandPanel(demand: DemandUi, onLoadStep: (Double) -> Unit, onCompare: (Long?) -> Unit, modifier: Modifier = Modifier) {
    ArmorCard("joint demand", modifier) {
        Text("Joint demand, estimate", style = SaiyanType.Heading, color = TextHigh)
        val shares = demand.shares
        if (shares == null) {
            Text("Log your bodyweight on Home to see this.", style = SaiyanType.Body, color = TextMuted)
            return@ArmorCard
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 8.dp)) {
            demand.now?.let { now ->
                StatRow {
                    StatTile("Hips", nm(now.hipNm), Modifier.weight(1f))
                    StatTile("Knees", nm(now.kneeNm), Modifier.weight(1f))
                    StatTile("Lower back", nm(now.backNm), Modifier.weight(1f))
                }
            }
            Text("At the hardest point", style = SaiyanType.Small, color = TextMuted)
            shares.forEach { ShareBar(it, showName = shares.size > 1) }
            demand.notes.forEach { Text(it, style = SaiyanType.Small, color = TextHigh) }

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                listOf(-10.0, -2.5).forEach { LoadStep(it, onLoadStep) }
                Text(
                    WeightFormatter.format(demand.loadKg), style = SaiyanType.Number, color = TextHigh,
                    modifier = Modifier.weight(1f).padding(horizontal = 4.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                listOf(2.5, 10.0).forEach { LoadStep(it, onLoadStep) }
            }

            if (demand.compareOptions.isNotEmpty()) {
                Text("Compare with", style = SaiyanType.Small, color = TextMuted)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    demand.compareOptions.forEach { (id, name) ->
                        val selected = id == demand.compareId
                        SaiyanChip(name, selected = selected, onClick = { onCompare(if (selected) null else id) })
                    }
                }
            }
            Text(
                "Turning force on both legs together, for a slow lift seen from the side. The lower back overlaps with the hips, " +
                    "so it isn't in the split. 0 means the weight helps to straighten that joint.",
                style = SaiyanType.Small, color = TextMuted
            )
        }
    }
}

private fun nm(value: Double) = "${max(value, 0.0).roundToInt()} Nm"

@Composable
private fun LoadStep(stepKg: Double, onLoadStep: (Double) -> Unit) {
    val number = WeightFormatter.format(abs(stepKg)).removeSuffix(" kg")
    TextButton(onClick = { onLoadStep(stepKg) }) {
        Text((if (stepKg < 0) "−" else "+") + number, style = SaiyanType.Body, color = LocalSaiyanAccent.current)
    }
}

/** Hips fill from the left; the faint part is the uncertain range. */
@Composable
private fun ShareBar(share: DemandShare, showName: Boolean) {
    val accent = LocalSaiyanAccent.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (showName) Text(share.name, style = SaiyanType.Small, color = TextMuted)
        Text(share.text, style = SaiyanType.Body, color = TextHigh)
        Box(Modifier.fillMaxWidth().height(10.dp).clip(ChipShape).background(ArmorRaised)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(share.high / 100f).background(accent.copy(alpha = 0.35f)))
            Box(Modifier.fillMaxHeight().fillMaxWidth(share.low / 100f).background(accent))
        }
    }
}

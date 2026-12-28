package com.zudon.app.presentation.screens.recaps

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.zudon.app.domain.model.Exercise
import com.zudon.app.domain.model.ExerciseCategory
import com.zudon.app.domain.model.LiftBest
import com.zudon.app.domain.model.MilestoneHit
import com.zudon.app.domain.model.MuscleGroup
import com.zudon.app.domain.model.Recap
import com.zudon.app.domain.model.RecapKind
import com.zudon.app.domain.model.RecapPeriod
import com.zudon.app.domain.util.HeroPose
import com.zudon.app.domain.util.LiftArt
import com.zudon.app.domain.util.RecapCalculator
import com.zudon.app.domain.util.artFor
import com.zudon.app.domain.util.powerText
import com.zudon.app.presentation.components.FitText
import com.zudon.app.presentation.components.InkRoom
import com.zudon.app.presentation.components.LiftScene
import com.zudon.app.presentation.components.ProgressBar
import com.zudon.app.presentation.components.ShareCardPage
import com.zudon.app.presentation.components.SpeedLines
import com.zudon.app.presentation.components.cutBox
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType
import com.zudon.app.util.WeightFormatter
import java.util.Locale

/** The picture of a recap to share: always the day edition, see [ShareCardPage]. */
@Composable
internal fun RecapShareCard(recap: Recap) = ShareCardPage {
    val colors = LocalManga.current
    Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("ZUDON", style = ZudonType.Heading, color = colors.ink)
            Text(periodLabel(recap.period), style = ZudonType.Small, color = colors.muted)
        }
        // The picture takes the height that the numbers leave.
        TotalsPanel(recap, Modifier.fillMaxWidth().weight(1f))
        Column(Modifier.fillMaxWidth().cutBox("recap power", colors.panel, colors.ink, 2.dp, inkRoom = InkRoom.InList).padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text("Power +${powerText(recap.power.earned)}", style = ZudonType.Heading, color = colors.ink)
            Text(powerProgressLabel(recap.power), style = ZudonType.Small, color = colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            ProgressBar(recap.power.progress, Modifier.fillMaxWidth().padding(top = 4.dp))
        }
        if (recap.liftBests.isNotEmpty()) Column(Modifier.fillMaxWidth()) {
            Text("Best estimated 1RM", style = ZudonType.Small, color = colors.muted)
            recap.liftBests.take(3).forEach { best ->
                Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        best.exerciseName, style = ZudonType.Body, color = colors.ink,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
                    )
                    Text(WeightFormatter.formatOneRm(best.e1rmKg), style = ZudonType.Heading, color = colors.ink)
                }
            }
        }
        recap.avgSpeedLoss?.let {
            Text("Average speed loss %.0f%%".format(Locale.US, it * 100), style = ZudonType.Body, color = colors.ink)
        }
        if (recap.milestones.isNotEmpty()) Column(Modifier.fillMaxWidth()) {
            recap.milestones.take(2).forEach {
                Text("★ ${it.title}", style = ZudonType.Body, color = colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** The drawing of a recap. A lift that got better goes before one that is only the heaviest. */
internal fun Recap.art(): LiftArt {
    val lift = liftBests.firstOrNull { (it.changeKg ?: 0.0) > 0.0 } ?: liftBests.firstOrNull()
    return lift?.let { artFor(it.exercise) } ?: LiftArt(null, HeroPose.PLATE)
}

/** The totals next to the best lift; red when the period has a PR. */
@Composable
private fun TotalsPanel(recap: Recap, modifier: Modifier) {
    val colors = LocalManga.current
    val isPr = recap.prCount > 0
    val kind = when (recap.period.kind) {
        RecapKind.WEEK -> "My week"
        RecapKind.MONTH -> "My month"
    }
    Row(modifier.cutBox("recap totals", if (isPr) colors.red else colors.panel, colors.ink, clip = true, inkRoom = InkRoom.InList)) {
        Box(Modifier.weight(1.4f).fillMaxHeight()) {
            SpeedLines(Modifier.matchParentSize(), colors.ink)
            Column(Modifier.fillMaxHeight().padding(12.dp), verticalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.cutBox("recap volume", colors.ink, colors.ink).padding(horizontal = 10.dp, vertical = 6.dp)) {
                    Text(kind, style = ZudonType.Small, color = colors.onInk)
                    FitText(WeightFormatter.formatVolume(recap.volumeKg), ZudonType.Display, colors.onInk)
                }
                Column(Modifier.cutBox("recap counts", colors.panel, colors.ink, 2.dp, inkRoom = InkRoom.Tight).padding(horizontal = 12.dp, vertical = 8.dp)) {
                    FitText("${count(recap.sessions, "workout")}, ${count(recap.sets, "set")}", ZudonType.Body, colors.ink)
                    FitText(count(recap.prCount, "PR"), ZudonType.Heading, colors.ink)
                }
            }
        }
        LiftScene(recap.art(), isPr, Modifier.weight(1f).fillMaxHeight())
    }
}

internal fun count(number: Int, name: String) = if (number == 1) "1 $name" else "$number ${name}s"

@Preview(name = "Card", widthDp = 360, heightDp = 450)
@Composable
private fun RecapShareCardPreview() = ZudonTheme {
    fun exercise(id: Int, name: String) = Exercise(id, name, ExerciseCategory.HINGE, listOf(MuscleGroup.GLUTEUS_MAXIMUS), emptyList(), "", "")
    RecapShareCard(
        Recap(
            RecapPeriod(RecapKind.MONTH, 1_764_547_200_000, 1_767_225_600_000), sessions = 14, sets = 212, volumeKg = 86_400.0, prCount = 3,
            liftBests = listOf(
                LiftBest(exercise(1, "Deadlift (Barbell)"), 268.0, 5.0), LiftBest(exercise(2, "Squat (Barbell)"), 203.0, null),
                LiftBest(exercise(3, "Bench Press (Barbell)"), 126.0, 3.0)
            ),
            avgSpeedLoss = 0.18, speedLossSets = 9, fastestReps = emptyList(),
            power = RecapCalculator.powerProgress(34_890, 39_200),
            milestones = listOf(MilestoneHit("a", "First analysed video", 0), MilestoneHit("b", "250 kg deadlift", 0))
        )
    )
}

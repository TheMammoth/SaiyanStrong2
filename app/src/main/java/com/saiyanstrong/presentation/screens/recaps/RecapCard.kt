package com.saiyanstrong.presentation.screens.recaps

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
import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.ExerciseCategory
import com.saiyanstrong.domain.model.LiftBest
import com.saiyanstrong.domain.model.MilestoneHit
import com.saiyanstrong.domain.model.MuscleGroup
import com.saiyanstrong.domain.model.PowerProgress
import com.saiyanstrong.domain.model.Recap
import com.saiyanstrong.domain.model.RecapKind
import com.saiyanstrong.domain.model.RecapPeriod
import com.saiyanstrong.domain.model.SaiyanStage
import com.saiyanstrong.domain.util.HeroPose
import com.saiyanstrong.domain.util.LiftArt
import com.saiyanstrong.domain.util.artFor
import com.saiyanstrong.presentation.components.FitText
import com.saiyanstrong.presentation.components.LiftScene
import com.saiyanstrong.presentation.components.ProgressBar
import com.saiyanstrong.presentation.components.ShareCardPage
import com.saiyanstrong.presentation.components.SpeedLines
import com.saiyanstrong.presentation.components.cutBox
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.util.WeightFormatter
import java.util.Locale

/** The picture of a recap to share: always the day edition, see [ShareCardPage]. */
@Composable
internal fun RecapShareCard(recap: Recap) = ShareCardPage {
    val colors = LocalManga.current
    Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("SaiyanStrong", style = SaiyanType.Heading, color = colors.ink)
            Text(periodLabel(recap.period), style = SaiyanType.Small, color = colors.muted)
        }
        // The picture takes the height that the numbers leave.
        TotalsPanel(recap, Modifier.fillMaxWidth().weight(1f))
        Column(Modifier.fillMaxWidth().cutBox("recap power", colors.panel, colors.ink, 2.dp).padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text("Power level +${"%,d".format(recap.power.earned)}", style = SaiyanType.Heading, color = colors.ink)
            Text(powerProgressLabel(recap.power), style = SaiyanType.Small, color = colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            ProgressBar(recap.power.progress, Modifier.fillMaxWidth().padding(top = 4.dp))
        }
        if (recap.liftBests.isNotEmpty()) Column(Modifier.fillMaxWidth()) {
            Text("Best estimated 1RM", style = SaiyanType.Small, color = colors.muted)
            recap.liftBests.take(3).forEach { best ->
                Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        best.exerciseName, style = SaiyanType.Body, color = colors.ink,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
                    )
                    Text(WeightFormatter.formatOneRm(best.e1rmKg), style = SaiyanType.Heading, color = colors.ink)
                }
            }
        }
        recap.avgSpeedLoss?.let {
            Text("Average speed loss %.0f%%".format(Locale.US, it * 100), style = SaiyanType.Body, color = colors.ink)
        }
        if (recap.milestones.isNotEmpty()) Column(Modifier.fillMaxWidth()) {
            recap.milestones.take(2).forEach {
                Text("★ ${it.title}", style = SaiyanType.Body, color = colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
    Row(modifier.cutBox("recap totals", if (isPr) colors.red else colors.panel, colors.ink, clip = true)) {
        Box(Modifier.weight(1.4f).fillMaxHeight()) {
            SpeedLines(Modifier.matchParentSize(), colors.ink)
            Column(Modifier.fillMaxHeight().padding(10.dp), verticalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.cutBox("recap volume", colors.ink, colors.ink).padding(horizontal = 10.dp, vertical = 6.dp)) {
                    Text(kind, style = SaiyanType.Small, color = colors.onInk)
                    FitText(WeightFormatter.formatVolume(recap.volumeKg), SaiyanType.Display, colors.onInk)
                }
                Column(Modifier.cutBox("recap counts", colors.panel, colors.ink, 2.dp).padding(horizontal = 10.dp, vertical = 4.dp)) {
                    FitText("${count(recap.sessions, "workout")}, ${count(recap.sets, "set")}", SaiyanType.Body, colors.ink)
                    FitText(count(recap.prCount, "PR"), SaiyanType.Heading, colors.ink)
                }
            }
        }
        LiftScene(recap.art(), isPr, Modifier.weight(1f).fillMaxHeight())
    }
}

internal fun count(number: Int, name: String) = if (number == 1) "1 $name" else "$number ${name}s"

@Preview(name = "Card", widthDp = 360, heightDp = 450)
@Composable
private fun RecapShareCardPreview() = SaiyanTheme {
    fun exercise(id: Int, name: String) = Exercise(id, name, ExerciseCategory.HINGE, listOf(MuscleGroup.GLUTEUS_MAXIMUS), emptyList(), "", "")
    RecapShareCard(
        Recap(
            RecapPeriod(RecapKind.MONTH, 1_764_547_200_000, 1_767_225_600_000), sessions = 14, sets = 212, volumeKg = 86_400.0, prCount = 3,
            liftBests = listOf(
                LiftBest(exercise(1, "Deadlift (Barbell)"), 268.0, 5.0), LiftBest(exercise(2, "Squat (Barbell)"), 203.0, null),
                LiftBest(exercise(3, "Bench Press (Barbell)"), 126.0, 3.0)
            ),
            avgSpeedLoss = 0.18, speedLossSets = 9, fastestReps = emptyList(),
            power = PowerProgress(4_310, 39_200, SaiyanStage.SSJ1, SaiyanStage.SSJ1, SaiyanStage.SSJ2, 0.64f),
            milestones = listOf(MilestoneHit("a", "First analysed video", 0), MilestoneHit("b", "250 kg deadlift", 0))
        )
    )
}

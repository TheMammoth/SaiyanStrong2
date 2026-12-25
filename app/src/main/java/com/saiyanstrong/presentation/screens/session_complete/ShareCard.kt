package com.saiyanstrong.presentation.screens.session_complete

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.saiyanstrong.domain.model.ExerciseLog
import com.saiyanstrong.domain.model.PowerLevel
import com.saiyanstrong.domain.model.SaiyanStage
import com.saiyanstrong.domain.model.WorkoutSession
import com.saiyanstrong.domain.model.VideoAnalysisSummary
import com.saiyanstrong.domain.util.SetPower
import com.saiyanstrong.domain.util.powerOf
import com.saiyanstrong.domain.util.strongest
import com.saiyanstrong.util.PowerFormatter
import com.saiyanstrong.util.WeightFormatter
import java.text.DateFormat
import java.util.Date
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.tooling.preview.Preview
import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.util.HeroPose
import com.saiyanstrong.domain.util.LiftArt
import com.saiyanstrong.domain.util.PrKind
import com.saiyanstrong.domain.util.SetPr
import com.saiyanstrong.domain.util.artFor
import com.saiyanstrong.domain.util.automaticName
import com.saiyanstrong.presentation.components.FitText
import com.saiyanstrong.presentation.components.LiftScene
import com.saiyanstrong.presentation.components.ShareCardPage
import com.saiyanstrong.presentation.components.SpeedLines
import com.saiyanstrong.presentation.components.StatTile
import com.saiyanstrong.presentation.components.cutBox
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.presentation.theme.SaiyanType

private data class TopLift(val exercise: Exercise, val bestKg: Double, val bestReps: Int)

private fun topLiftsByVolume(exerciseLogs: List<ExerciseLog>): List<TopLift> =
    exerciseLogs
        .filter { it.sets.isNotEmpty() }
        .sortedByDescending { log -> log.sets.sumOf { it.volumeKg } }
        .take(3)
        .map { log ->
            val best = log.sets.maxBy { it.weightKg }
            TopLift(exercise = log.exercise, bestKg = best.weightKg, bestReps = best.reps)
        }

/** The lift with the most average power in one set, from its video. */
internal fun bestPowerLift(logs: List<ExerciseLog>, analysesBySetId: Map<Long, VideoAnalysisSummary>): Pair<String, SetPower>? =
    logs.flatMap { log -> log.sets.map { log.exercise.name to it } }
        .strongest { (_, set) -> powerOf(analysesBySetId[set.id], set.weightKg) }
        ?.let { (lift, power) -> lift.first to power }

/** The picture of a workout to share: always the day edition, see [ShareCardPage]. */
@Composable
internal fun ShareCardContent(
    session: WorkoutSession, powerLevel: PowerLevel?, prs: Map<Int, SetPr> = emptyMap(), analysesBySetId: Map<Long, VideoAnalysisSummary> = emptyMap()
) = ShareCardPage {
    val colors = LocalManga.current
    val topLifts = topLiftsByVolume(session.exerciseLogs)
    Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("SaiyanStrong", style = SaiyanType.Heading, color = colors.ink)
            Text(DateFormat.getDateInstance(DateFormat.LONG).format(Date(session.dateMs)), style = SaiyanType.Small, color = colors.muted)
        }
        // The picture takes the height that the numbers leave.
        CardTitle(session, prs, topLifts.firstOrNull(), Modifier.fillMaxWidth().weight(1f))
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile("Total volume", WeightFormatter.format(session.totalVolumeKg), Modifier.weight(1.2f))
            StatTile("Power earned", "+%,d".format(session.powerEarned), Modifier.weight(1f))
        }
        powerLevel?.let {
            Row(
                Modifier.fillMaxWidth().cutBox("card stage", colors.panel, colors.ink, 2.dp).padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
            ) {
                Text(it.stage.label, style = SaiyanType.Heading, color = colors.ink)
                Text("Power level ${"%,d".format(it.current)}", style = SaiyanType.Body, color = colors.ink)
            }
        }
        if (topLifts.isNotEmpty()) Column(Modifier.fillMaxWidth()) {
            Text("Top lifts", style = SaiyanType.Small, color = colors.muted)
            topLifts.forEach { lift ->
                Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        lift.exercise.name, style = SaiyanType.Body, color = colors.ink,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
                    )
                    Text("${WeightFormatter.format(lift.bestKg)} × ${lift.bestReps}", style = SaiyanType.Heading, color = colors.ink)
                }
            }
        }
        bestPowerLift(session.exerciseLogs, analysesBySetId)?.let { (lift, power) ->
            Text(
                "Best power ${PowerFormatter.format(power.watts, power.estimated)}, $lift",
                style = SaiyanType.Body, color = colors.ink, maxLines = 2, overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** The name of the workout next to its top lift, or next to its biggest PR on red. */
@Composable
private fun CardTitle(session: WorkoutSession, prs: Map<Int, SetPr>, topLift: TopLift?, modifier: Modifier) {
    val colors = LocalManga.current
    val record = prs.values.maxByOrNull { it.oneRmKg }
    val isPr = record != null
    val art = (record?.exercise ?: topLift?.exercise)?.let(::artFor) ?: LiftArt(null, HeroPose.PLATE)
    Row(modifier.cutBox("card title panel", if (isPr) colors.red else colors.panel, colors.ink, clip = true)) {
        Box(Modifier.weight(1.4f).fillMaxHeight()) {
            SpeedLines(Modifier.matchParentSize(), colors.ink)
            Column(Modifier.fillMaxHeight().padding(10.dp), verticalArrangement = Arrangement.SpaceBetween) {
                FitText(
                    session.title.ifBlank { automaticName(session.dateMs) }.uppercase(), SaiyanType.Title, colors.onInk, maxLines = 3,
                    modifier = Modifier.cutBox("card title", colors.ink, colors.ink).padding(horizontal = 10.dp, vertical = 6.dp)
                )
                record?.let {
                    Text(
                        "PR: ${WeightFormatter.format(it.set.weightKg)} × ${it.set.reps}", style = SaiyanType.Heading, color = colors.ink, maxLines = 1,
                        modifier = Modifier.cutBox("card pr", colors.panel, colors.ink, 2.dp).padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }
        LiftScene(art, isPr, Modifier.weight(1f).fillMaxHeight())
    }
}

@Preview(name = "Card", widthDp = 360, heightDp = 450)
@Composable
private fun ShareCardPreview() = SaiyanTheme {
    val deadlift = previewPr(1, "Deadlift (Barbell)", 250.0, 1, PrKind.HEAVIEST)
    val squat = previewPr(2, "Squat (Barbell)", 190.0, 2, PrKind.REPS)
    ShareCardContent(
        WorkoutSession(
            1, 1_700_000_000_000, 3_720_000, totalVolumeKg = 4250.0, powerEarned = 612, title = "Deadlift night",
            exerciseLogs = listOf(deadlift, squat).mapIndexed { i, pr -> ExerciseLog(exercise = pr.exercise, sets = listOf(pr.set), orderIndex = i) }
        ),
        PowerLevel(14_500, SaiyanStage.BASE, 20_000, 0.7f), mapOf(1 to deadlift)
    )
}

package com.zudon.app.presentation.screens.session_complete

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zudon.app.domain.model.ExerciseLog
import com.zudon.app.domain.model.PowerLevel
import com.zudon.app.domain.model.WorkoutSession
import com.zudon.app.domain.model.VideoAnalysisSummary
import com.zudon.app.domain.util.SetPower
import com.zudon.app.domain.util.powerOf
import com.zudon.app.domain.util.strongest
import com.zudon.app.presentation.components.InkRoom
import com.zudon.app.util.PowerFormatter
import com.zudon.app.util.WeightFormatter
import java.text.DateFormat
import java.util.Date
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.tooling.preview.Preview
import com.zudon.app.domain.model.Exercise
import com.zudon.app.domain.util.HeroPose
import com.zudon.app.domain.util.LiftArt
import com.zudon.app.domain.util.PrKind
import com.zudon.app.domain.util.SetPr
import com.zudon.app.domain.util.artFor
import com.zudon.app.domain.util.automaticName
import com.zudon.app.domain.util.powerText
import com.zudon.app.presentation.components.FitText
import com.zudon.app.presentation.components.LevelHero
import com.zudon.app.presentation.components.LiftScene
import com.zudon.app.presentation.components.ShareCardPage
import com.zudon.app.presentation.components.SpeedLines
import com.zudon.app.presentation.components.StatTile
import com.zudon.app.presentation.components.cutBox
import com.zudon.app.presentation.components.previewPower
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType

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
    session: WorkoutSession, powerLevel: PowerLevel?, prs: List<SetPr> = emptyList(), analysesBySetId: Map<Long, VideoAnalysisSummary> = emptyMap()
) = ShareCardPage {
    val colors = LocalManga.current
    val topLifts = topLiftsByVolume(session.exerciseLogs)
    Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("ZUDON", style = ZudonType.Heading, color = colors.ink)
            Text(DateFormat.getDateInstance(DateFormat.LONG).format(Date(session.dateMs)), style = ZudonType.Small, color = colors.muted)
        }
        // The picture takes the height that the numbers leave.
        CardTitle(session, prs, topLifts.firstOrNull(), Modifier.fillMaxWidth().weight(1f))
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile("Total volume", WeightFormatter.format(session.totalVolumeKg), Modifier.weight(1.2f))
            StatTile("Power earned", "+${powerText(session.powerEarned)}", Modifier.weight(1f))
        }
        powerLevel?.let {
            Row(
                Modifier.fillMaxWidth().cutBox("card stage", colors.panel, colors.ink, 2.dp, clip = true, inkRoom = InkRoom.InList).padding(end = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically
            ) {
                LevelHero(it.stage, Modifier.size(width = 68.dp, height = 56.dp))
                Text(it.stage.label, style = ZudonType.Heading, color = colors.ink, modifier = Modifier.weight(1f))
                Text("Power ${powerText(it.current)}", style = ZudonType.Body, color = colors.ink)
            }
        }
        if (topLifts.isNotEmpty()) Column(Modifier.fillMaxWidth()) {
            Text("Top lifts", style = ZudonType.Small, color = colors.muted)
            topLifts.forEach { lift ->
                Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        lift.exercise.name, style = ZudonType.Body, color = colors.ink,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
                    )
                    Text("${WeightFormatter.format(lift.bestKg)} × ${lift.bestReps}", style = ZudonType.Heading, color = colors.ink)
                }
            }
        }
        bestPowerLift(session.exerciseLogs, analysesBySetId)?.let { (lift, power) ->
            Text(
                "Best power ${PowerFormatter.format(power.watts, power.estimated)}, $lift",
                style = ZudonType.Body, color = colors.ink, maxLines = 2, overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** The name of the workout next to its top lift, or next to its first PR on red. */
@Composable
private fun CardTitle(session: WorkoutSession, prs: List<SetPr>, topLift: TopLift?, modifier: Modifier) {
    val colors = LocalManga.current
    val record = prs.firstOrNull()
    val isPr = record != null
    val art = (record?.exercise ?: topLift?.exercise)?.let(::artFor) ?: LiftArt(null, HeroPose.PLATE)
    Row(modifier.cutBox("card title panel", if (isPr) colors.red else colors.panel, colors.ink, clip = true, inkRoom = InkRoom.InList)) {
        Box(Modifier.weight(1.4f).fillMaxHeight()) {
            SpeedLines(Modifier.matchParentSize(), colors.ink)
            Column(Modifier.fillMaxHeight().padding(10.dp), verticalArrangement = Arrangement.SpaceBetween) {
                FitText(
                    session.title.ifBlank { automaticName(session.dateMs) }.uppercase(), ZudonType.Title, colors.onInk, maxLines = 3,
                    modifier = Modifier.cutBox("card title", colors.ink, colors.ink).padding(horizontal = 10.dp, vertical = 6.dp)
                )
                if (record != null) Column(Modifier.cutBox("card pr", colors.panel, colors.ink, 2.dp, inkRoom = InkRoom.Tight).padding(horizontal = 12.dp, vertical = 6.dp)) {
                    prs.filter { it.exercise.id == record.exercise.id }.forEach {
                        FitText("${it.pr.kind.label}: ${WeightFormatter.format(it.set.weightKg)} × ${it.set.reps}", ZudonType.Heading, colors.ink)
                    }
                }
            }
        }
        LiftScene(art, isPr, Modifier.weight(1f).fillMaxHeight())
    }
}

@Preview(name = "Card", widthDp = 360, heightDp = 450)
@Composable
private fun ShareCardPreview() = ZudonTheme {
    val deadlift = previewPr(1, "Deadlift (Barbell)", 250.0, 1, PrKind.ONE_RM)
    val squat = previewPr(2, "Squat (Barbell)", 190.0, 2, PrKind.REPS)
    ShareCardContent(
        WorkoutSession(
            1, 1_700_000_000_000, 3_720_000, totalVolumeKg = 4250.0, powerEarned = 612, title = "Deadlift night",
            exerciseLogs = listOf(deadlift, squat).mapIndexed { i, pr -> ExerciseLog(exercise = pr.exercise, sets = listOf(pr.set), orderIndex = i) }
        ),
        previewPower(14_500), listOf(deadlift)
    )
}
